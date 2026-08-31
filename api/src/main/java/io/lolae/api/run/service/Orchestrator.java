package io.lolae.api.run.service;

import io.lolae.api.analysis.Analyst;
import io.lolae.api.analysis.CallAnalysis;
import io.lolae.api.backlog.Backlog;
import io.lolae.api.backlog.BacklogInput;
import io.lolae.api.backlog.BacklogResult;
import io.lolae.api.backlog.TicketTrackers;
import io.lolae.api.briefing.Briefing;
import io.lolae.api.briefing.BriefingInput;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.crm.CrmContext;
import io.lolae.api.crm.CrmSyncService;
import io.lolae.api.crm.CrmTarget;
import io.lolae.api.crm.domain.CrmProposal;
import io.lolae.api.ingestion.service.TranscriptStore;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.messaging.TeamMessengers;
import io.lolae.api.prep.service.SignalService;
import io.lolae.api.prospect.domain.Deltas;
import io.lolae.api.prospect.domain.MemoryInput;
import io.lolae.api.prospect.domain.MemoryResult;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.service.MemoryAgent;
import io.lolae.api.prospect.service.ProspectService;
import io.lolae.api.research.ResearchInput;
import io.lolae.api.research.ResearchResult;
import io.lolae.api.research.Researcher;
import io.lolae.api.run.domain.ActionStatus;
import io.lolae.api.run.domain.ActionType;
import io.lolae.api.run.domain.PipelineAgent;
import io.lolae.api.run.domain.Run;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class Orchestrator {

    private static final Logger log = LoggerFactory.getLogger(Orchestrator.class);

    private final ActionLedger ledger;
    private final TranscriptStore transcriptStore;
    private final Analyst analyst;
    private final MemoryAgent memoryAgent;
    private final ProspectService prospectService;
    private final Researcher researcher;
    private final Backlog backlog;
    private final Briefing briefing;
    private final SignalService signalService;
    private final TicketTrackers trackers;
    private final TeamMessengers messengers;
    private final CrmSyncService crmSyncService;
    private final ObjectMapper objectMapper;

    public Orchestrator(ActionLedger ledger, TranscriptStore transcriptStore, Analyst analyst,
                        MemoryAgent memoryAgent, ProspectService prospectService, Researcher researcher,
                        Backlog backlog, Briefing briefing, SignalService signalService,
                        TicketTrackers trackers, TeamMessengers messengers, CrmSyncService crmSyncService,
                        ObjectMapper objectMapper) {
        this.ledger = ledger;
        this.transcriptStore = transcriptStore;
        this.analyst = analyst;
        this.memoryAgent = memoryAgent;
        this.prospectService = prospectService;
        this.researcher = researcher;
        this.backlog = backlog;
        this.briefing = briefing;
        this.signalService = signalService;
        this.trackers = trackers;
        this.messengers = messengers;
        this.crmSyncService = crmSyncService;
        this.objectMapper = objectMapper;
    }

    public void execute(Run run) {
        List<String> skipped = new ArrayList<>();
        CallAnalysis analysis = analyze(run, skipped);
        MemoryResult memory = remember(run, analysis, skipped);
        Prospect prospect = memory == null ? null
                : prospectService.find(memory.prospectId()).orElse(null);
        ResearchResult research = research(run, analysis, prospect, skipped);
        // Resolve the CRM record once (guarded): it enriches the ticket + briefing and, after the run,
        // seeds the change proposal the user approves before anything is written back to the CRM.
        CrmTarget crmTarget = resolveCrmTarget(run, prospect);
        CrmContext crmContext = crmTarget == null ? null : crmSyncService.toContext(crmTarget, prospect);
        BacklogResult backlogResult = groom(run, analysis, prospect, crmContext, skipped);
        recordSignals(run, prospect, backlogResult);
        brief(run, analysis, memory, prospect, backlogResult, research, crmContext, skipped);
        syncCrm(run, analysis, memory, prospect, crmTarget, skipped);
    }

    private CrmTarget resolveCrmTarget(Run run, Prospect prospect) {
        try {
            return crmSyncService.resolveTarget(run, prospect).orElse(null);
        } catch (Throwable t) {
            log.warn("run={} agent=crm resolve failed reason={}", run.getId(), t.toString());
            return null;
        }
    }

    private void syncCrm(Run run, CallAnalysis analysis, MemoryResult memory, Prospect prospect,
                         CrmTarget crmTarget, List<String> skipped) {
        // No CRM connected for this account ⇒ the step is dormant; don't clutter the ledger.
        if (!crmSyncService.isConnected(run.getAccountId())) {
            return;
        }
        try {
            Deltas deltas = memory == null ? null : memory.deltas();
            Optional<CrmProposal> proposal = crmSyncService.propose(run, analysis, deltas, prospect, crmTarget);
            int changes = proposal.map(p -> p.getChanges().size()).orElse(0);
            JsonMap detail = JsonMap.of("matched", crmTarget != null).and("changes", changes);
            if (crmTarget != null) {
                detail.and("object", crmTarget.object().type().name()).and("label", crmTarget.object().label());
            }
            ledger.record(run, PipelineAgent.CRM, ActionType.CRM_SYNC, ActionStatus.SUCCEEDED,
                    proposal.map(p -> p.getId().toString()).orElse(null), detail, false);
            log.info("run={} agent=crm step=succeeded matched={} changesProposed={}",
                    run.getId(), crmTarget != null, changes);
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.CRM, ActionType.CRM_SYNC, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=crm step=skipped reason={}", run.getId(), t.toString());
            skipped.add("CRM");
        }
    }

    private CallAnalysis analyze(Run run, List<String> skipped) {
        try {
            String transcript = transcriptStore.fetch(run.getTranscriptUri());
            CallAnalysis analysis = analyst.invoke(transcript);
            run.setCallAnalysis(toJsonMap(analysis));
            ledger.record(run, PipelineAgent.ANALYST, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED,
                    null, JsonMap.of("callType", String.valueOf(analysis.callType())), false);
            log.info("run={} agent=analyst step=succeeded prospect={}", run.getId(), analysis.prospectName());
            return analysis;
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.ANALYST, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=analyst step=skipped reason={}", run.getId(), t.toString());
            skipped.add("Analyst");
            return null;
        }
    }

    private MemoryResult remember(Run run, CallAnalysis analysis, List<String> skipped) {
        if (analysis == null) {
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SKIPPED,
                    null, JsonMap.of("reason", "no analysis"), false);
            skipped.add("Memory");
            return null;
        }
        try {
            // A Meet run (or resolved pending-mapping) already carries the prospect resolved by attendee
            // domain; bind to it rather than re-deriving one from the transcript name.
            MemoryResult result = memoryAgent.invoke(new MemoryInput(analysis, run.getId(),
                    run.getOccurredAtOrCreated(), run.getProspectId(),
                    run.getAccountId(), run.getCreatedByUserId()));
            run.setProspectId(result.prospectId());
            run.setDeltas(toJsonMap(result.deltas()));
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SUCCEEDED,
                    result.prospectId().toString(), JsonMap.of("firstRun", result.deltas().firstRun()), false);
            log.info("run={} agent=memory step=succeeded prospect={} firstRun={}",
                    run.getId(), result.prospectId(), result.deltas().firstRun());
            return result;
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.MEMORY, ActionType.PROFILE_WRITE, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=memory step=skipped reason={}", run.getId(), t.toString());
            skipped.add("Memory");
            return null;
        }
    }

    private ResearchResult research(Run run, CallAnalysis analysis, Prospect prospect, List<String> skipped) {
        if (analysis == null || prospect == null) {
            ledger.record(run, PipelineAgent.RESEARCHER, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("reason", analysis == null ? "no analysis" : "no prospect"), false);
            return null;
        }
        try {
            ResearchResult result = researcher.invoke(new ResearchInput(prospect.getName(), analysis.topics()));
            // An unidentifiable company is a normal SUCCEEDED step with nothing written, not a failure.
            if (!result.identified()) {
                ledger.record(run, PipelineAgent.RESEARCHER, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED,
                        null, JsonMap.of("identified", false), false);
                log.info("run={} agent=researcher step=succeeded identified=false", run.getId());
                return result;
            }
            prospectService.attachResearch(prospect.getId(), result.highlights(), result.sources());
            ledger.record(run, PipelineAgent.RESEARCHER, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED,
                    null, JsonMap.of("identified", true).and("sources", result.sources().size()), false);
            log.info("run={} agent=researcher step=succeeded sources={}", run.getId(), result.sources().size());
            return result;
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.RESEARCHER, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=researcher step=skipped reason={}", run.getId(), t.toString());
            skipped.add("Researcher");
            return null;
        }
    }

    private void recordSignals(Run run, Prospect prospect, BacklogResult backlogResult) {
        if (prospect == null || backlogResult == null) {
            return;
        }
        for (BacklogResult.TicketOutcome outcome : backlogResult.outcomes()) {
            if (outcome.action() == BacklogResult.Action.SKIPPED || outcome.key() == null) {
                continue;
            }
            try {
                signalService.recordDemand(run.getAccountId(), outcome.key(), outcome.url(),
                        outcome.feature(), prospect.getId());
            } catch (Throwable t) {
                log.warn("run={} agent=backlog signal recordDemand failed key={}: {}",
                        run.getId(), outcome.key(), t.toString());
            }
        }
    }

    private BacklogResult groom(Run run, CallAnalysis analysis, Prospect prospect, CrmContext crmContext,
                                List<String> skipped) {
        if (analysis == null || prospect == null) {
            ledger.record(run, PipelineAgent.BACKLOG, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("reason", analysis == null ? "no analysis" : "no prospect"), false);
            skipped.add("Backlog");
            return null;
        }
        try {
            BacklogResult result = backlog.invoke(new BacklogInput(run.getAccountId(), run.getCreatedByUserId(),
                    analysis, prospect, run.getOccurredAtOrCreated(), ledger.actionedFeatures(run), crmContext));
            boolean simulated = trackers.forOwner(run.getAccountId(), run.getCreatedByUserId()).simulated();
            int created = 0;
            int commented = 0;
            for (BacklogResult.TicketOutcome outcome : result.outcomes()) {
                switch (outcome.action()) {
                    case CREATED -> {
                        ledger.record(run, PipelineAgent.BACKLOG, ActionType.JIRA_CREATE,
                                ActionStatus.SUCCEEDED, outcome.key(),
                                JsonMap.of("feature", outcome.feature()).and("url", outcome.url()), simulated);
                        created++;
                    }
                    case COMMENTED -> {
                        ledger.record(run, PipelineAgent.BACKLOG, ActionType.JIRA_UPDATE,
                                ActionStatus.SUCCEEDED, outcome.key(),
                                JsonMap.of("feature", outcome.feature()).and("url", outcome.url()), simulated);
                        commented++;
                    }
                    case SKIPPED -> { /* already actioned in this run — no second side effect */ }
                }
            }
            // Always leave a step marker so the pipeline shape is visible even when nothing was filed.
            ledger.record(run, PipelineAgent.BACKLOG, ActionType.AGENT_STEP, ActionStatus.SUCCEEDED, null,
                    JsonMap.of("created", created).and("commented", commented), simulated);
            log.info("run={} agent=backlog step=succeeded created={} commented={}", run.getId(), created, commented);
            return result;
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.BACKLOG, ActionType.AGENT_STEP, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=backlog step=skipped reason={}", run.getId(), t.toString());
            skipped.add("Backlog");
            return null;
        }
    }

    private void brief(Run run, CallAnalysis analysis, MemoryResult memory, Prospect prospect,
                       BacklogResult backlogResult, ResearchResult research, CrmContext crmContext,
                       List<String> skipped) {
        if (ledger.hasSucceeded(run, ActionType.SLACK_POST)) {
            log.info("run={} agent=briefing already posted — skipping redelivered briefing", run.getId());
            return;
        }
        try {
            Deltas deltas = memory == null ? null : memory.deltas();
            String researchHighlights = research != null && research.identified() ? research.highlights() : null;
            MessageRef ref = briefing.invoke(new BriefingInput(run.getAccountId(), prospect, analysis, deltas,
                    backlogResult, researchHighlights, skipped, crmContext));
            ledger.record(run, PipelineAgent.BRIEFING, ActionType.SLACK_POST, ActionStatus.SUCCEEDED,
                    ref.ref(), JsonMap.of("channel", ref.channel()).and("url", ref.url()),
                    messengers.forAccount(run.getAccountId()).simulated());
            log.info("run={} agent=briefing step=succeeded channel={}", run.getId(), ref.channel());
        } catch (Throwable t) {
            ledger.record(run, PipelineAgent.BRIEFING, ActionType.SLACK_POST, ActionStatus.SKIPPED,
                    null, JsonMap.of("error", t.getClass().getSimpleName()), false);
            log.warn("run={} agent=briefing step=skipped reason={}", run.getId(), t.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private JsonMap toJsonMap(Object value) {
        return new JsonMap(objectMapper.convertValue(value, Map.class));
    }
}
