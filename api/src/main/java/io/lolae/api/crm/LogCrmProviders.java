package io.lolae.api.crm;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/** Default resolver: no CRM is wired, so nothing ever resolves and the CRM step stays dormant. */
@Component
@ConditionalOnProperty(prefix = "lolae.crm", name = "provider", havingValue = "log", matchIfMissing = true)
public class LogCrmProviders implements CrmProviders {

    @Override
    public Optional<CrmProvider> forAccount(UUID accountId) {
        return Optional.empty();
    }
}
