package io.lolae.api.ingestion.service;

import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.ingestion.domain.MeetingSource.FetchedTranscript;
import io.lolae.api.ingestion.domain.MeetingSource;
import io.lolae.api.ingestion.domain.TranscriptHashing;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.service.ProspectService;
import io.lolae.api.run.domain.Run;
import io.lolae.api.run.service.RunService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class MeetIngestionService {

    private static final Logger log = LoggerFactory.getLogger(MeetIngestionService.class);

    private final MeetingSource meetingSource;
    private final ProspectService prospectService;
    private final RunService runService;
    private final TranscriptStore transcriptStore;
    private final TranscriptEventPublisher publisher;
    private final Clock clock;

    public MeetIngestionService(MeetingSource meetingSource, ProspectService prospectService,
                                RunService runService, TranscriptStore transcriptStore,
                                TranscriptEventPublisher publisher, Clock clock) {
        this.meetingSource = meetingSource;
        this.prospectService = prospectService;
        this.runService = runService;
        this.transcriptStore = transcriptStore;
        this.publisher = publisher;
        this.clock = clock;
    }

    public Optional<UUID> onTranscriptGenerated(String subscriptionName, String eventRef) {
        Optional<FetchedTranscript> fetched = meetingSource.fetch(subscriptionName, eventRef);
        if (fetched.isEmpty()) {
            log.info("meet event ref={} produced no transcript — nothing to ingest", eventRef);
            return Optional.empty();
        }
        FetchedTranscript transcript = fetched.get();

        Optional<Run> byConference = runService.findByMeetConferenceId(transcript.conferenceId());
        if (byConference.isPresent()) {
            log.info("meet conference={} already ingested run={}",
                    transcript.conferenceId(), byConference.get().getId());
            return Optional.of(byConference.get().getId());
        }

        UUID accountId = transcript.accountId();
        UUID ownerUserId = transcript.createdByUserId();

        String hash = TranscriptHashing.sha256(transcript.content());
        Optional<Run> byHash = runService.findByTranscriptHashForAccount(accountId, hash);
        if (byHash.isPresent()) {
            log.info("meet transcript hash={} already ingested run={}", hash, byHash.get().getId());
            return Optional.of(byHash.get().getId());
        }

        String uri = transcriptStore.store(hash, transcript.content());
        Instant occurred = transcript.occurredAt() != null ? transcript.occurredAt() : Instant.now(clock);

        Optional<Prospect> prospect = prospectService.resolveByDomain(accountId, transcript.attendeeDomains());
        if (prospect.isPresent()) {
            Run run = runService.createMeetPending(accountId, ownerUserId, prospect.get().getId(),
                    transcript.conferenceId(), hash, uri, occurred, transcript.attendeeEmails());
            publisher.publish(run.getId());
            log.info("meet conference={} account={} resolved to prospect={} run={} — pipeline queued",
                    transcript.conferenceId(), accountId, prospect.get().getId(), run.getId());
            return Optional.of(run.getId());
        }

        JsonMap pendingContext = JsonMap.of("attendeeDomains", new ArrayList<>(transcript.attendeeDomains()))
                .and("attendeeEmails", List.copyOf(transcript.attendeeEmails()));
        Run run = runService.createMeetPendingMapping(accountId, ownerUserId,
                transcript.conferenceId(), hash, uri, occurred, pendingContext, transcript.attendeeEmails());
        log.info("meet conference={} account={} unresolved domains={} run={} — held in pending-mapping",
                transcript.conferenceId(), accountId, transcript.attendeeDomains(), run.getId());
        return Optional.of(run.getId());
    }
}
