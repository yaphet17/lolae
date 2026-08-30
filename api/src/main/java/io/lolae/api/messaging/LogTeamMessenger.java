package io.lolae.api.messaging;

import io.lolae.api.common.config.DryRunProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Default {@code TeamMessenger}: records the intended post instead of calling Slack (DC-3, FR-5.3).
 * Reports {@link #simulated()} from the DRY_RUN flag so runs against it are marked simulated. Always
 * present — {@link TeamMessengers} resolves to it for any tenant that has not connected Slack.
 */
@Component
public class LogTeamMessenger implements TeamMessenger {

    private static final Logger log = LoggerFactory.getLogger(LogTeamMessenger.class);

    private final DryRunProperties dryRun;

    public LogTeamMessenger(DryRunProperties dryRun) {
        this.dryRun = dryRun;
    }

    @Override
    public MessageRef post(String channel, TeamMessage message) {
        String ref = UUID.randomUUID().toString();
        log.info("Team message (log provider) channel={} blocks={} chars={}",
                channel, message.blocks().size(), message.fallbackText().length());
        return new MessageRef(channel, ref, "log://messages/" + ref);
    }

    @Override
    public boolean simulated() {
        return dryRun.dryRun();
    }
}
