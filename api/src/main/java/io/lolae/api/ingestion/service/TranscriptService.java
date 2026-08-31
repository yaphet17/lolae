package io.lolae.api.ingestion.service;

import io.lolae.api.ingestion.domain.TranscriptHashing;

import io.lolae.api.run.domain.Run;
import io.lolae.api.run.service.RunService;
import io.lolae.api.run.domain.RunSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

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

    public UUID ingest(RunSource source, UUID accountId, UUID createdByUserId, String content,
                       Instant occurredAt) {
        String hash = TranscriptHashing.sha256(content);

        Optional<Run> existing = runService.findByTranscriptHashForAccount(accountId, hash);
        if (existing.isPresent()) {
            UUID runId = existing.get().getId();
            log.info("Duplicate transcript hash={} — returning existing run={}", hash, runId);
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
