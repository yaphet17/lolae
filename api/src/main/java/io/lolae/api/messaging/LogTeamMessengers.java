package io.lolae.api.messaging;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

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
