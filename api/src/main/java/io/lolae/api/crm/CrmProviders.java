package io.lolae.api.crm;

import java.util.Optional;
import java.util.UUID;

/**
 * Resolves the account's {@link CrmProvider} (a CRM is account-shared). Returns empty when the account
 * has no CRM connected — the CRM sync step then does nothing, so an unconnected account is never a failure.
 */
public interface CrmProviders {

    Optional<CrmProvider> forAccount(UUID accountId);
}
