package io.lolae.api.messaging;

import java.util.UUID;

/** Resolves the account's {@link TeamMessenger} (Slack is account-shared); the log adapter when unconnected. */
public interface TeamMessengers {

    TeamMessenger forAccount(UUID accountId);
}
