package io.lolae.api.run;

import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.common.observability.RunTrace;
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

    /** Transcript-hash dedup scoped to the account (FR-1.6); the account-less webhook uses the null space. */
    public Optional<Run> findByTranscriptHashForAccount(UUID accountId, String transcriptHash) {
        return accountId == null
                ? runs.findByTranscriptHashAndAccountIdIsNull(transcriptHash)
                : runs.findByAccountIdAndTranscriptHash(accountId, transcriptHash);
    }

    public Optional<Run> findByMeetConferenceId(String meetConferenceId) {
        return runs.findByMeetConferenceId(meetConferenceId);
    }

    @Transactional
    public Run createPending(RunSource source, UUID accountId, UUID createdByUserId, String transcriptHash,
                             String transcriptUri, Instant occurredAt) {
        Run run = new Run()
                .setStatus(RunStatus.PENDING)
                .setSource(source)
                .setAccountId(accountId)
                .setCreatedByUserId(createdByUserId)
                .setTranscriptHash(transcriptHash)
                .setTranscriptUri(transcriptUri)
                .setOccurredAt(occurredAt);
        return runs.save(run);
    }

    /** A Meet run whose prospect was resolved by attendee domain — ready for the pipeline (FR-1.5). */
    @Transactional
    public Run createMeetPending(UUID accountId, UUID createdByUserId, UUID prospectId, String conferenceId,
                                 String transcriptHash, String transcriptUri, Instant occurredAt) {
        Run run = new Run()
                .setStatus(RunStatus.PENDING)
                .setSource(RunSource.MEET)
                .setAccountId(accountId)
                .setCreatedByUserId(createdByUserId)
                .setProspectId(prospectId)
                .setMeetConferenceId(conferenceId)
                .setTranscriptHash(transcriptHash)
                .setTranscriptUri(transcriptUri)
                .setOccurredAt(occurredAt);
        return runs.save(run);
    }

    /**
     * A Meet run whose prospect could not be resolved from the attendee domains — held in pending-mapping
     * (FR-1.7). {@code pendingContext} carries the attendee domains/emails the resolve UI shows. The
     * pipeline does not run until a user resolves the prospect.
     */
    @Transactional
    public Run createMeetPendingMapping(UUID accountId, UUID createdByUserId, String conferenceId,
                                        String transcriptHash, String transcriptUri, Instant occurredAt,
                                        JsonMap pendingContext) {
        Run run = new Run()
                .setStatus(RunStatus.PENDING_MAPPING)
                .setSource(RunSource.MEET)
                .setAccountId(accountId)
                .setCreatedByUserId(createdByUserId)
                .setMeetConferenceId(conferenceId)
                .setTranscriptHash(transcriptHash)
                .setTranscriptUri(transcriptUri)
                .setOccurredAt(occurredAt)
                .setPendingContext(pendingContext);
        return runs.save(run);
    }

    /** The account's runs awaiting prospect resolution, oldest first (the pending-mapping queue, FR-1.7). */
    @Transactional(readOnly = true)
    public List<Run> pendingMappings(UUID accountId) {
        return runs.findByStatusAndAccountIdOrderByCreatedAtAsc(RunStatus.PENDING_MAPPING, accountId);
    }

    /**
     * One of the account's runs awaiting resolution; throws when it is missing, belongs to another account,
     * or is no longer in pending-mapping (so a resolve is scoped to the caller's own queue).
     */
    @Transactional(readOnly = true)
    public Run getPendingMapping(UUID runId, UUID accountId) {
        Run run = runs.findById(runId)
                .filter(r -> accountId != null && accountId.equals(r.getAccountId()))
                .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + runId));
        if (run.getStatus() != RunStatus.PENDING_MAPPING) {
            throw new ResourceNotFoundException("Run is not awaiting mapping: " + runId);
        }
        return run;
    }

    /**
     * Binds a resolved prospect to a pending-mapping run and moves it back to PENDING so the pipeline can
     * resume (FR-1.7). Throws when the run is not actually in pending-mapping — a second resolve is rejected.
     */
    @Transactional
    public Run bindProspect(UUID runId, UUID prospectId) {
        Run run = runs.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + runId));
        if (run.getStatus() != RunStatus.PENDING_MAPPING) {
            throw new ResourceNotFoundException("Run is not awaiting mapping: " + runId);
        }
        run.setProspectId(prospectId).setStatus(RunStatus.PENDING).setPendingContext(null);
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

        try (RunTrace.Scope trace = RunTrace.run(runId,
                run.getAccountId() == null ? null : run.getAccountId().toString())) {
            run.setStatus(RunStatus.RUNNING);
            orchestrator.execute(run);
            run.setStatus(RunStatus.COMPLETED);
            log.info("run={} completed", runId);
        }
    }

    /** A run with its ledger, unscoped — for trusted internal callers that already hold the run id. */
    @Transactional(readOnly = true)
    public Run getWithActions(UUID id) {
        return runs.findWithActionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + id));
    }

    /** A run with its ledger within an account (US-7 detail); 404 across accounts so ids can't be probed. */
    @Transactional(readOnly = true)
    public Run getWithActions(UUID id, UUID accountId) {
        return runs.findWithActionsByIdAndAccountId(id, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + id));
    }

    /** The account's most recent runs (US-7 run log), optionally scoped to one prospect, newest first. */
    @Transactional(readOnly = true)
    public List<Run> recent(UUID accountId, UUID prospectId, int limit) {
        Limit cap = Limit.of(Math.clamp(limit, 1, 200));
        return prospectId == null
                ? runs.findByAccountIdOrderByCreatedAtDesc(accountId, cap)
                : runs.findByAccountIdAndProspectIdOrderByCreatedAtDesc(accountId, prospectId, cap);
    }
}
