package io.lolae.api.messaging;

import io.lolae.api.common.config.DryRunProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Default {@code TeamMessenger}: records the intended post instead of calling Slack (DC-3, FR-5.3).
 * Reports {@link #simulated()} from the DRY_RUN flag so runs against it are marked simulated.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.messenger", name = "provider", havingValue = "log", matchIfMissing = true)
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
