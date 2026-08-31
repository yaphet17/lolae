package io.lolae.api.prep.service;

import io.lolae.api.prep.PrepProperties;
import io.lolae.api.prep.domain.Signal;
import io.lolae.api.prep.domain.SignalRepository;

import io.lolae.api.messaging.Markdown;
import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessage.Block;
import io.lolae.api.messaging.TeamMessage.Context;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.messaging.TeamMessengers;
import io.lolae.api.prospect.service.ProspectService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SignalService {

    private static final Logger log = LoggerFactory.getLogger(SignalService.class);

    private final SignalRepository signals;
    private final ProspectService prospects;
    private final TeamMessengers messengers;
    private final PrepProperties properties;
    private final Clock clock;

    public SignalService(SignalRepository signals, ProspectService prospects, TeamMessengers messengers,
                         PrepProperties properties, Clock clock) {
        this.signals = signals;
        this.prospects = prospects;
        this.messengers = messengers;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public void recordDemand(UUID accountId, String jiraKey, String jiraUrl, String feature, UUID prospectId) {
        if (jiraKey == null || jiraKey.isBlank() || prospectId == null) {
            return;
        }
        Signal signal = findSignal(accountId, jiraKey).orElse(null);
        boolean isNew = signal == null;
        if (isNew) {
            signal = new Signal().setAccountId(accountId).setJiraKey(jiraKey).setCanonicalFeature(feature)
                    .setProspectIds(new ArrayList<>());
        }
        boolean changed = isNew;
        if (signal.getJiraUrl() == null && jiraUrl != null) {
            signal.setJiraUrl(jiraUrl);
            changed = true;
        }
        if (!signal.getProspectIds().contains(prospectId)) {
            List<UUID> ids = new ArrayList<>(signal.getProspectIds());
            ids.add(prospectId);
            signal.setProspectIds(ids).setCount(ids.size());
            changed = true;
        }
        if (changed) {
            signals.save(signal);
        }
    }

    public List<PostedSignal> postNewSignals() {
        return post(signals.findByCountGreaterThanEqualAndPostedAtIsNull(properties.signalThreshold()));
    }

    public List<PostedSignal> postNewSignals(UUID accountId) {
        return post(signals.findByAccountIdAndCountGreaterThanEqualAndPostedAtIsNull(
                accountId, properties.signalThreshold()));
    }

    // Deliberately not one transaction: each save commits on its own, so a failure on a later signal
    // never rolls back the posted-marker of one whose message already went out (which would re-announce it).
    private List<PostedSignal> post(List<Signal> due) {
        List<PostedSignal> posted = new ArrayList<>();
        for (Signal signal : due) {
            List<String> names = prospects.namesOf(signal.getProspectIds());
            MessageRef ref = messengers.forAccount(signal.getAccountId())
                    .post(properties.channel(), compose(signal, names));
            signal.setPostedAt(Instant.now(clock));
            signals.save(signal); // own transaction — durable before the next signal is attempted
            log.info("agent=prep signal posted account={} feature=\"{}\" count={} key={}",
                    signal.getAccountId(), signal.getCanonicalFeature(), signal.getCount(), signal.getJiraKey());
            posted.add(new PostedSignal(signal.getCanonicalFeature(), signal.getCount(), names,
                    signal.getJiraKey(), ref));
        }
        return posted;
    }

    private Optional<Signal> findSignal(UUID accountId, String jiraKey) {
        return accountId == null
                ? signals.findByAccountIdIsNullAndJiraKey(jiraKey)
                : signals.findByAccountIdAndJiraKey(accountId, jiraKey);
    }

    private TeamMessage compose(Signal signal, List<String> names) {
        List<Block> blocks = new ArrayList<>();
        blocks.add(new Header("Cross-prospect signal"));
        blocks.add(new Section("*%s* — requested by %d prospects: %s".formatted(
                signal.getCanonicalFeature(), signal.getCount(), String.join(", ", names))));
        if (signal.getJiraKey() != null) {
            blocks.add(new Context("Tracking: " + Markdown.link(signal.getJiraKey(), signal.getJiraUrl())));
        }
        String fallback = "Cross-prospect signal: %s requested by %d prospects"
                .formatted(signal.getCanonicalFeature(), signal.getCount());
        return new TeamMessage(fallback, blocks);
    }

    public record PostedSignal(String feature, int count, List<String> prospectNames, String jiraKey,
                               MessageRef ref) {
    }
}
