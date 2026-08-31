package io.lolae.api.mapping.service;

import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.ingestion.service.TranscriptEventPublisher;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.service.ProspectService;
import io.lolae.api.run.domain.Run;
import io.lolae.api.run.service.RunService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class PendingMappingService {

    private static final Logger log = LoggerFactory.getLogger(PendingMappingService.class);

    private final RunService runService;
    private final ProspectService prospectService;
    private final TranscriptEventPublisher publisher;

    public PendingMappingService(RunService runService, ProspectService prospectService,
                                 TranscriptEventPublisher publisher) {
        this.runService = runService;
        this.prospectService = prospectService;
        this.publisher = publisher;
    }

    @Transactional(readOnly = true)
    public List<Run> list(UUID accountId) {
        return runService.pendingMappings(accountId);
    }

    @Transactional
    public Run resolve(UUID runId, UUID prospectId, String newProspectName, UUID accountId,
                       UUID resolvedByUserId) {
        Run run = runService.getPendingMapping(runId, accountId);
        List<String> domains = run.getPendingContext() == null
                ? List.of()
                : run.getPendingContext().stringList("attendeeDomains");
        UUID resolved = resolveProspect(prospectId, newProspectName, domains, accountId, resolvedByUserId);

        Run bound = runService.bindProspect(runId, resolved);
        publisher.publish(runId);
        log.info("pending-mapping run={} account={} resolved to prospect={} — pipeline resumed",
                runId, accountId, resolved);
        return bound;
    }

    private UUID resolveProspect(UUID prospectId, String newProspectName, List<String> domains,
                                 UUID accountId, UUID resolvedByUserId) {
        boolean hasExisting = prospectId != null;
        boolean hasNew = newProspectName != null && !newProspectName.isBlank();
        if (hasExisting == hasNew) {
            throw new BadRequestException("Provide exactly one of prospectId or newProspectName");
        }
        if (hasExisting) {
            Prospect prospect = prospectService.find(prospectId)
                    .filter(p -> Objects.equals(accountId, p.getAccountId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Prospect not found: " + prospectId));
            prospectService.addDomains(prospect.getId(), domains);
            return prospect.getId();
        }
        return prospectService.createForMapping(accountId, resolvedByUserId, newProspectName, domains).getId();
    }
}
