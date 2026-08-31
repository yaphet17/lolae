package io.lolae.api.ingestion;

import io.lolae.api.run.Run;
import io.lolae.api.run.RunService;
import io.lolae.api.run.RunSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Turns a posted transcript into a run: hash for dedup (FR-1.6), store the raw text in GCS (D10),
 * create the run row, and publish the pipeline trigger. Re-posting an identical transcript returns
 * the existing run id without creating a second run or re-publishing.
 */
@Service
public class TranscriptService {

    private static final Logger log = LoggerFactory.getLogger(TranscriptService.class);

    private final RunService runService;
    private final TranscriptStore transcriptStore;
    private final TranscriptEventPublisher publisher;
    private final Clock clock;

    public TranscriptService(RunService runService, TranscriptStore transcriptStore,
                             TranscriptEventPublisher publisher, Clock clock) {
        this.runService = runService;
        this.transcriptStore = transcriptStore;
        this.publisher = publisher;
        this.clock = clock;
    }

    /**
     * Ingests a transcript for {@code accountId} (the uploading user's account, so the run is visible to
     * that account's members and its actions route to their connected Jira/Slack; both null for the
     * machine webhook, which carries no user). {@code createdByUserId} stamps the run's owner. Idempotent
     * on the transcript hash within the account (FR-1.6).
     */
    public UUID ingest(RunSource source, UUID accountId, UUID createdByUserId, String content,
                       Instant occurredAt) {
        String hash = TranscriptHashing.sha256(content);

        Optional<Run> existing = runService.findByTranscriptHashForAccount(accountId, hash);
        if (existing.isPresent()) {
            UUID runId = existing.get().getId();
            log.info("Duplicate transcript hash={} — returning existing run={} (FR-1.6)", hash, runId);
            return runId;
        }

        String uri = transcriptStore.store(hash, content);
        Instant occurred = occurredAt != null ? occurredAt : Instant.now(clock);
        Run run = runService.createPending(source, accountId, createdByUserId, hash, uri, occurred);
        publisher.publish(run.getId());
        log.info("Accepted transcript hash={} run={} source={}", hash, run.getId(), source);
        return run.getId();
    }
}
