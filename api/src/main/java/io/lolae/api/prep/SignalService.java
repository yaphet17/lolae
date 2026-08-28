package io.lolae.api.prep;

import io.lolae.api.messaging.Markdown;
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
        Signal signal = signals.findByJiraKey(jiraKey).orElse(null);
        boolean isNew = signal == null;
        if (isNew) {
            signal = new Signal().setJiraKey(jiraKey).setCanonicalFeature(feature)
                    .setProspectIds(new ArrayList<>());
        }
        boolean changed = isNew;
        if (signal.getJiraUrl() == null && jiraUrl != null) {
            signal.setJiraUrl(jiraUrl);
            changed = true;
        }
        // A prospect already counted must not inflate the count, but a URL backfill above still persists.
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

    /**
     * Posts each signal that has reached the threshold and was never announced, marking it posted so it
     * is never re-announced (idempotent across prep ticks). Deliberately not one big transaction: each
     * {@code save} commits on its own, so a failure on a later signal never rolls back a marker for a
     * signal whose message already went out — which would re-announce it next tick (NFR-2). Returns what
     * was posted, for reporting/tests.
     */
    public List<PostedSignal> postNewSignals() {
        List<PostedSignal> posted = new ArrayList<>();
        for (Signal signal : signals.findByCountGreaterThanEqualAndPostedAtIsNull(properties.signalThreshold())) {
            List<String> names = prospects.namesOf(signal.getProspectIds());
            MessageRef ref = messenger.post(properties.channel(), compose(signal, names));
            signal.setPostedAt(Instant.now(clock));
            signals.save(signal); // own transaction — durable before the next signal is attempted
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
            blocks.add(new Context("Tracking: " + Markdown.link(signal.getJiraKey(), signal.getJiraUrl())));
        }
        String fallback = "Cross-prospect signal: %s requested by %d prospects"
                .formatted(signal.getCanonicalFeature(), signal.getCount());
        return new TeamMessage(fallback, blocks);
    }

    /** What a signal post announced: the feature, prospect count/names, the ticket, and the message ref. */
    public record PostedSignal(String feature, int count, List<String> prospectNames, String jiraKey,
                               MessageRef ref) {
    }
}
