package io.lolae.api.messaging;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Default {@link TeamMessengers}: every account resolves to the {@code log} adapter (DC-3, FR-5.3). Active
 * unless a live messenger provider is selected ({@code lolae.messenger.provider=slack}); keeps local/
 * dry-run runs and tests off the network.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.messenger", name = "provider", havingValue = "log", matchIfMissing = true)
public class LogTeamMessengers implements TeamMessengers {

    private final TeamMessenger log;

    public LogTeamMessengers(LogTeamMessenger log) {
        this.log = log;
    }

    @Override
    public TeamMessenger forAccount(UUID accountId) {
        return log;
    }
}
