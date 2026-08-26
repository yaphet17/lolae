package io.lolae.api.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Default {@code TeamMessenger}: records the intended post instead of calling Slack (DC-3, FR-5.3). */
@Component
@ConditionalOnProperty(prefix = "lolae.messenger", name = "provider", havingValue = "log", matchIfMissing = true)
public class LogTeamMessenger implements TeamMessenger {

    private static final Logger log = LoggerFactory.getLogger(LogTeamMessenger.class);

    @Override
    public MessageRef post(String channel, String text) {
        String ref = UUID.randomUUID().toString();
        log.info("Team message (log provider) channel={} chars={}", channel, text.length());
        return new MessageRef(channel, ref, "log://messages/" + ref);
    }
}
