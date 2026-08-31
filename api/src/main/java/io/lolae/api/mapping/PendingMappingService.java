package io.lolae.api.mapping;

import io.lolae.api.common.exception.BadRequestException;
import io.lolae.api.common.exception.ResourceNotFoundException;
import io.lolae.api.common.jpa.JsonMap;
import io.lolae.api.ingestion.TranscriptEventPublisher;
import io.lolae.api.prospect.Prospect;
import io.lolae.api.prospect.ProspectService;
import io.lolae.api.run.Run;
import io.lolae.api.run.RunService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The US-3 human touchpoint: resolve a Meet run whose prospect could not be determined from the attendee
 * domains (FR-1.7). Matching an existing prospect or creating a new one binds the run and republishes it,
 * resuming the same pipeline the resolved-by-domain path takes. The attendee domains are learned onto the
 * prospect so the next call from that domain resolves automatically (US-2).
 */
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
    public List<PendingMappingResponse> list(UUID accountId) {
        return runService.pendingMappings(accountId).stream().map(PendingMappingResponse::from).toList();
    }

    @Transactional
    public ResolveMappingResponse resolve(UUID runId, ResolveMappingRequest request, UUID accountId,
                                          UUID resolvedByUserId) {
        Run run = runService.getPendingMapping(runId, accountId);
        List<String> domains = domainsOf(run.getPendingContext());
        UUID prospectId = resolveProspect(request, domains, accountId, resolvedByUserId);

        Run bound = runService.bindProspect(runId, prospectId);
        publisher.publish(runId);
        log.info("pending-mapping run={} account={} resolved to prospect={} — pipeline resumed",
                runId, accountId, prospectId);
        return new ResolveMappingResponse(bound.getId(), prospectId, bound.getStatus());
    }

    private UUID resolveProspect(ResolveMappingRequest request, List<String> domains, UUID accountId,
                                 UUID resolvedByUserId) {
        boolean hasExisting = request.getProspectId() != null;
        boolean hasNew = request.getNewProspectName() != null && !request.getNewProspectName().isBlank();
        if (hasExisting == hasNew) {
            throw new BadRequestException("Provide exactly one of prospectId or newProspectName");
        }
        if (hasExisting) {
            Prospect prospect = prospectService.find(request.getProspectId())
                    .filter(p -> Objects.equals(accountId, p.getAccountId()))
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Prospect not found: " + request.getProspectId()));
            prospectService.addDomains(prospect.getId(), domains);
            return prospect.getId();
        }
        return prospectService.createForMapping(accountId, resolvedByUserId,
                request.getNewProspectName(), domains).getId();
    }

    @SuppressWarnings("unchecked")
    private List<String> domainsOf(JsonMap context) {
        if (context == null || !(context.get("attendeeDomains") instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().map(String::valueOf).toList();
    }
}
