package io.lolae.api.identity;

import java.util.UUID;

public record CurrentPrincipal(UUID userId, UUID accountId, String authProviderId, AccountRole role) {
}
