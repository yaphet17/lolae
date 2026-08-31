package io.lolae.api.ingestion;

import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.identity.CurrentPrincipal;
import io.lolae.api.identity.IdentityService;
import io.lolae.api.ingestion.MeetingSource.FetchedTranscript;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectService;
import io.lolae.api.run.Run;
import io.lolae.api.run.RunService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The zero-touch Meet ingestion flow (US-2): a {@code fileGenerated} event resolves to a finished
 * transcript, which converges onto the same run pipeline as the upload/webhook paths (FR-1.5). The run is
 * deduped on the Meet conference-record id and the transcript hash (FR-1.6). The prospect is resolved from
 * the external attendee domains; when no domain matches, the run is held in pending-mapping rather than
 * guessed (FR-1.7, US-3) and no pipeline side effect runs until a user resolves it.
 */
@Service
public class MeetIngestionService {

    private static final Logger log = LoggerFactory.getLogger(MeetIngestionService.class);

    private final MeetingSource meetingSource;
    private final ProspectService prospectService;
    private final RunService runService;
    private final TranscriptStore transcriptStore;
    private final TranscriptEventPublisher publisher;
    private final IdentityService identityService;
    private final Clock clock;

    public MeetIngestionService(MeetingSource meetingSource, ProspectService prospectService,
                                RunService runService, TranscriptStore transcriptStore,
                                TranscriptEventPublisher publisher, IdentityService identityService,
                                Clock clock) {
        this.meetingSource = meetingSource;
        this.prospectService = prospectService;
        this.runService = runService;
        this.transcriptStore = transcriptStore;
        this.publisher = publisher;
        this.identityService = identityService;
        this.clock = clock;
    }

    /**
     * Handles one {@code fileGenerated} event. {@code subscriptionName} routes to the owning connection
     * (tenant). Returns the resolved run id (existing or new), or empty when the source could not fetch a
     * transcript (nothing is created — the event is acknowledged).
     */
    public Optional<UUID> onTranscriptGenerated(String subscriptionName, String eventRef) {
        Optional<FetchedTranscript> fetched = meetingSource.fetch(subscriptionName, eventRef);
        if (fetched.isEmpty()) {
            log.info("meet event ref={} produced no transcript — nothing to ingest", eventRef);
            return Optional.empty();
        }
        FetchedTranscript transcript = fetched.get();

        Optional<Run> byConference = runService.findByMeetConferenceId(transcript.conferenceId());
        if (byConference.isPresent()) {
            log.info("meet conference={} already ingested run={} (FR-1.6)",
                    transcript.conferenceId(), byConference.get().getId());
            return Optional.of(byConference.get().getId());
        }

        // The connection owner's Identity Platform uid identifies which account this Meet call belongs to.
        // Resolving it (idempotently) maps the OAuth connection back to its internal user + account, so the
        // run is scoped to that account and visible to its members.
        UUID accountId = null;
        UUID ownerUserId = null;
        if (transcript.tenantId() != null) {
            CurrentPrincipal owner = identityService.resolve(transcript.tenantId(), null, null);
            accountId = owner.accountId();
            ownerUserId = owner.userId();
        }

        String hash = TranscriptHashing.sha256(transcript.content());
        Optional<Run> byHash = runService.findByTranscriptHashForAccount(accountId, hash);
        if (byHash.isPresent()) {
            log.info("meet transcript hash={} already ingested run={} (FR-1.6)", hash, byHash.get().getId());
            return Optional.of(byHash.get().getId());
        }

        String uri = transcriptStore.store(hash, transcript.content());
        Instant occurred = transcript.occurredAt() != null ? transcript.occurredAt() : Instant.now(clock);

        Optional<Prospect> prospect = prospectService.resolveByDomain(accountId, transcript.attendeeDomains());
        if (prospect.isPresent()) {
            Run run = runService.createMeetPending(accountId, ownerUserId, prospect.get().getId(),
                    transcript.conferenceId(), hash, uri, occurred);
            publisher.publish(run.getId());
            log.info("meet conference={} account={} resolved to prospect={} run={} — pipeline queued",
                    transcript.conferenceId(), accountId, prospect.get().getId(), run.getId());
            return Optional.of(run.getId());
        }

        JsonMap pendingContext = JsonMap.of("attendeeDomains", new ArrayList<>(transcript.attendeeDomains()))
                .and("attendeeEmails", List.copyOf(transcript.attendeeEmails()));
        Run run = runService.createMeetPendingMapping(accountId, ownerUserId,
                transcript.conferenceId(), hash, uri, occurred, pendingContext);
        log.info("meet conference={} account={} unresolved domains={} run={} — held in pending-mapping (FR-1.7)",
                transcript.conferenceId(), accountId, transcript.attendeeDomains(), run.getId());
        return Optional.of(run.getId());
    }
}
