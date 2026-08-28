package io.lolae.api.run;

import io.lolae.api.common.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class RunService {

    private static final Logger log = LoggerFactory.getLogger(RunService.class);

    private final RunRepository runs;
    private final Orchestrator orchestrator;

    public RunService(RunRepository runs, Orchestrator orchestrator) {
        this.runs = runs;
        this.orchestrator = orchestrator;
    }

    public Optional<Run> findByTranscriptHash(String transcriptHash) {
        return runs.findByTranscriptHash(transcriptHash);
    }

    @Transactional
    public Run createPending(RunSource source, String transcriptHash, String transcriptUri, Instant occurredAt) {
        Run run = new Run()
                .setStatus(RunStatus.PENDING)
                .setSource(source)
                .setTranscriptHash(transcriptHash)
                .setTranscriptUri(transcriptUri)
                .setOccurredAt(occurredAt);
        return runs.save(run);
    }

    /**
     * Executes the pipeline for a run. Idempotent under Pub/Sub redelivery (NFR-2): a run already in a
     * terminal state is left untouched.
     */
    @Transactional
    public void execute(UUID runId) {
        Run run = runs.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + runId));

        if (run.getStatus() == RunStatus.COMPLETED || run.getStatus() == RunStatus.FAILED) {
            log.info("run={} already {} — skipping redelivered execution", runId, run.getStatus());
            return;
        }

        run.setStatus(RunStatus.RUNNING);
        orchestrator.execute(run);
        run.setStatus(RunStatus.COMPLETED);
        log.info("run={} completed", runId);
    }

    @Transactional(readOnly = true)
    public Run getWithActions(UUID id) {
        return runs.findWithActionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + id));
    }

    /** Most recent runs (US-7 run log), optionally scoped to one prospect, newest first. */
    @Transactional(readOnly = true)
    public List<Run> recent(UUID prospectId, int limit) {
        Limit cap = Limit.of(Math.clamp(limit, 1, 200));
        return prospectId == null
                ? runs.findByOrderByCreatedAtDesc(cap)
                : runs.findByProspectIdOrderByCreatedAtDesc(prospectId, cap);
    }
}
