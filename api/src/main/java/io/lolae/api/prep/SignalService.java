package io.lolae.api.prep;

import io.lolae.api.messaging.TeamMessage;
import io.lolae.api.messaging.TeamMessage.Block;
import io.lolae.api.messaging.TeamMessage.Context;
import io.lolae.api.messaging.TeamMessage.Header;
import io.lolae.api.messaging.TeamMessage.Section;
import io.lolae.api.messaging.TeamMessenger;
import io.lolae.api.messaging.TeamMessenger.MessageRef;
import io.lolae.api.prospect.ProspectService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Owns cross-prospect signals (FR-6.3). The pipeline calls {@link #recordDemand} for every ticket A4
 * files or comments on, accumulating the distinct prospects behind each ticket — the A4 embedding dedup
 * has already converged recurring asks onto one ticket, so the ticket is the signal key and the same
 * embedding space powers the grouping. When a ticket reaches the configured threshold, the Prep agent
 * (A6) announces it once via {@link #postNewSignals}, linking the prospects and the Jira ticket.
 */
@Service
public class SignalService {

    private static final Logger log = LoggerFactory.getLogger(SignalService.class);

    private final SignalRepository signals;
    private final ProspectService prospects;
    private final TeamMessenger messenger;
    private final PrepProperties properties;
    private final Clock clock;

    public SignalService(SignalRepository signals, ProspectService prospects, TeamMessenger messenger,
                         PrepProperties properties, Clock clock) {
        this.signals = signals;
        this.prospects = prospects;
        this.messenger = messenger;
        this.properties = properties;
        this.clock = clock;
    }

    /** Records that {@code prospectId} asked for the feature tracked by {@code jiraKey}, upserting the signal. */
    @Transactional
    public void recordDemand(String jiraKey, String jiraUrl, String feature, UUID prospectId) {
        if (jiraKey == null || jiraKey.isBlank() || prospectId == null) {
            return;
        }
        Signal signal = signals.findByJiraKey(jiraKey).orElseGet(() -> new Signal()
                .setJiraKey(jiraKey)
                .setCanonicalFeature(feature)
                .setProspectIds(new ArrayList<>()));
        if (signal.getJiraUrl() == null && jiraUrl != null) {
            signal.setJiraUrl(jiraUrl);
        }
        if (signal.getProspectIds().contains(prospectId)) {
            return; // already counted for this prospect — announcing stays idempotent
        }
        List<UUID> ids = new ArrayList<>(signal.getProspectIds());
        ids.add(prospectId);
        signal.setProspectIds(ids).setCount(ids.size());
        signals.save(signal);
    }

    /**
     * Posts each signal that has reached the threshold and was never announced, marking it posted so it
     * is never re-announced (idempotent across prep ticks). Returns what was posted, for reporting/tests.
     */
    @Transactional
    public List<PostedSignal> postNewSignals() {
        List<PostedSignal> posted = new ArrayList<>();
        for (Signal signal : signals.findByCountGreaterThanEqualAndPostedAtIsNull(properties.signalThreshold())) {
            List<String> names = prospects.namesOf(signal.getProspectIds());
            MessageRef ref = messenger.post(properties.channel(), compose(signal, names));
            signal.setPostedAt(Instant.now(clock));
            signals.save(signal);
            log.info("agent=prep signal posted feature=\"{}\" count={} key={}",
                    signal.getCanonicalFeature(), signal.getCount(), signal.getJiraKey());
            posted.add(new PostedSignal(signal.getCanonicalFeature(), signal.getCount(), names,
                    signal.getJiraKey(), ref));
        }
        return posted;
    }

    private TeamMessage compose(Signal signal, List<String> names) {
        List<Block> blocks = new ArrayList<>();
        blocks.add(new Header("Cross-prospect signal"));
        blocks.add(new Section("*%s* — requested by %d prospects: %s".formatted(
                signal.getCanonicalFeature(), signal.getCount(), String.join(", ", names))));
        if (signal.getJiraKey() != null) {
            blocks.add(new Context("Tracking: " + link(signal.getJiraKey(), signal.getJiraUrl())));
        }
        String fallback = "Cross-prospect signal: %s requested by %d prospects"
                .formatted(signal.getCanonicalFeature(), signal.getCount());
        return new TeamMessage(fallback, blocks);
    }

    private String link(String text, String url) {
        return url == null || url.isBlank() ? text : "[" + text + "](" + url + ")";
    }

    /** What a signal post announced: the feature, prospect count/names, the ticket, and the message ref. */
    public record PostedSignal(String feature, int count, List<String> prospectNames, String jiraKey,
                               MessageRef ref) {
    }
}
