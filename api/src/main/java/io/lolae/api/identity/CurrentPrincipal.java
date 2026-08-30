package io.lolae.api.identity;

import java.util.UUID;

/**
 * The resolved caller for one request: which internal {@link User} they are and which {@link Account}
 * their reads and writes are scoped to. Controllers take this (injected by
 * {@code CurrentPrincipalArgumentResolver}) instead of the raw Identity Platform token, so no request
 * handler ever sees the external uid, and every query can be scoped to {@link #accountId()}.
 *
 * @param userId         internal user id (owner stamp on account-scoped rows)
 * @param accountId      the account the request operates within (the access boundary)
 * @param authProviderId the external Identity Platform uid (kept for logging/trace only)
 * @param role           the caller's role in {@link #accountId()}
 */
public record CurrentPrincipal(UUID userId, UUID accountId, String authProviderId, AccountRole role) {
}
