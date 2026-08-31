package io.lolae.api.run.service;

import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.common.observability.RunTrace;
import io.lolae.api.run.domain.ProvidedContact;
import io.lolae.api.run.domain.Run;
import io.lolae.api.run.domain.RunRepository;
import io.lolae.api.run.domain.RunSource;
import io.lolae.api.run.domain.RunStatus;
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
        return createPending(source, accountId, createdByUserId, null, transcriptHash, transcriptUri, occurredAt,
                List.of(), List.of());
    }

    @Transactional
    public Run createPending(RunSource source, UUID accountId, UUID createdByUserId, UUID prospectId,
                             String transcriptHash, String transcriptUri, Instant occurredAt,
                             List<String> contactEmails, List<ProvidedContact> providedContacts) {
        Run run = new Run()
                .setStatus(RunStatus.PENDING)
                .setSource(source)
                .setAccountId(accountId)
                .setCreatedByUserId(createdByUserId)
                .setProspectId(prospectId)
                .setTranscriptHash(transcriptHash)
                .setTranscriptUri(transcriptUri)
                .setOccurredAt(occurredAt)
                .setContactEmails(contactEmails)
                .setProvidedContacts(providedContacts);
        return runs.save(run);
    }

    @Transactional
    public Run createMeetPending(UUID accountId, UUID createdByUserId, UUID prospectId, String conferenceId,
                                 String transcriptHash, String transcriptUri, Instant occurredAt,
                                 List<String> contactEmails) {
        Run run = new Run()
                .setStatus(RunStatus.PENDING)
                .setSource(RunSource.MEET)
                .setAccountId(accountId)
                .setCreatedByUserId(createdByUserId)
                .setProspectId(prospectId)
                .setMeetConferenceId(conferenceId)
                .setTranscriptHash(transcriptHash)
                .setTranscriptUri(transcriptUri)
                .setOccurredAt(occurredAt)
                .setContactEmails(contactEmails);
        return runs.save(run);
    }

    @Transactional
    public Run createMeetPendingMapping(UUID accountId, UUID createdByUserId, String conferenceId,
                                        String transcriptHash, String transcriptUri, Instant occurredAt,
                                        JsonMap pendingContext, List<String> contactEmails) {
        Run run = new Run()
                .setStatus(RunStatus.PENDING_MAPPING)
                .setSource(RunSource.MEET)
                .setAccountId(accountId)
                .setCreatedByUserId(createdByUserId)
                .setMeetConferenceId(conferenceId)
                .setTranscriptHash(transcriptHash)
                .setTranscriptUri(transcriptUri)
                .setOccurredAt(occurredAt)
                .setPendingContext(pendingContext)
                .setContactEmails(contactEmails);
        return runs.save(run);
    }

    @Transactional(readOnly = true)
    public List<Run> pendingMappings(UUID accountId) {
        return runs.findByStatusAndAccountIdOrderByCreatedAtAsc(RunStatus.PENDING_MAPPING, accountId);
    }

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

    @Transactional(readOnly = true)
    public Run getWithActions(UUID id) {
        return runs.findWithActionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + id));
    }

    @Transactional(readOnly = true)
    public Run getWithActions(UUID id, UUID accountId) {
        return runs.findWithActionsByIdAndAccountId(id, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<Run> recent(UUID accountId, UUID prospectId, int limit) {
        Limit cap = Limit.of(Math.clamp(limit, 1, 200));
        return prospectId == null
                ? runs.findByAccountIdOrderByCreatedAtDesc(accountId, cap)
                : runs.findByAccountIdAndProspectIdOrderByCreatedAtDesc(accountId, prospectId, cap);
    }
}
