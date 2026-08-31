package io.lolae.api.ingestion.service;

import io.lolae.api.ingestion.domain.TranscriptHashing;
import io.lolae.api.prospect.domain.Prospect;
import io.lolae.api.prospect.service.ProspectService;
import io.lolae.api.run.domain.ProvidedContact;
import io.lolae.api.run.domain.Run;
import io.lolae.api.run.domain.RunSource;
import io.lolae.api.run.service.RunService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class TranscriptService {

    private static final Logger log = LoggerFactory.getLogger(TranscriptService.class);

    private final RunService runService;
    private final ProspectService prospectService;
    private final TranscriptStore transcriptStore;
    private final TranscriptEventPublisher publisher;
    private final Clock clock;

    public TranscriptService(RunService runService, ProspectService prospectService,
                             TranscriptStore transcriptStore, TranscriptEventPublisher publisher, Clock clock) {
        this.runService = runService;
        this.prospectService = prospectService;
        this.transcriptStore = transcriptStore;
        this.publisher = publisher;
        this.clock = clock;
    }

    public UUID ingest(RunSource source, UUID accountId, UUID createdByUserId, String content,
                       Instant occurredAt) {
        return ingest(source, accountId, createdByUserId, content, occurredAt, List.of());
    }

    public UUID ingest(RunSource source, UUID accountId, UUID createdByUserId, String content,
                       Instant occurredAt, List<ProvidedContact> providedContacts) {
        String hash = TranscriptHashing.sha256(content);

        Optional<Run> existing = runService.findByTranscriptHashForAccount(accountId, hash);
        if (existing.isPresent()) {
            UUID runId = existing.get().getId();
            log.info("Duplicate transcript hash={} — returning existing run={}", hash, runId);
            return runId;
        }

        List<ProvidedContact> contacts = sanitize(providedContacts);
        List<String> emails = emailsOf(contacts);

        // Like a Meet call, an upload whose attendee domains already match a prospect binds to it up front —
        // the domain match is trusted over the transcript name. An unknown domain simply falls through to the
        // pipeline's name-based resolution (uploads never stall in pending-mapping).
        UUID prospectId = accountId == null ? null
                : prospectService.resolveByDomain(accountId, domainsOf(emails))
                        .map(Prospect::getId).orElse(null);

        String uri = transcriptStore.store(hash, content);
        Instant occurred = occurredAt != null ? occurredAt : Instant.now(clock);
        Run run = runService.createPending(source, accountId, createdByUserId, prospectId, hash, uri, occurred,
                emails, contacts);
        publisher.publish(run.getId());
        log.info("Accepted transcript hash={} run={} source={} prospectPreBound={}",
                hash, run.getId(), source, prospectId != null);
        return run.getId();
    }

    private List<ProvidedContact> sanitize(List<ProvidedContact> providedContacts) {
        if (providedContacts == null || providedContacts.isEmpty()) {
            return List.of();
        }
        List<ProvidedContact> cleaned = new ArrayList<>();
        for (ProvidedContact contact : providedContacts) {
            String name = trimToNull(contact.name());
            String email = trimToNull(contact.email());
            if (email != null) {
                email = email.toLowerCase(Locale.ROOT);
            }
            if (name != null || email != null) {
                cleaned.add(new ProvidedContact(name, email));
            }
        }
        return cleaned;
    }

    private List<String> emailsOf(List<ProvidedContact> contacts) {
        List<String> emails = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (ProvidedContact contact : contacts) {
            if (contact.email() != null && seen.add(contact.email())) {
                emails.add(contact.email());
            }
        }
        return emails;
    }

    private Set<String> domainsOf(List<String> emails) {
        Set<String> domains = new LinkedHashSet<>();
        for (String email : emails) {
            int at = email.indexOf('@');
            if (at >= 0 && at < email.length() - 1) {
                domains.add(email.substring(at + 1));
            }
        }
        return domains;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
