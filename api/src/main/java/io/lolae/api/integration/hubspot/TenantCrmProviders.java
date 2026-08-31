package io.lolae.api.integration.hubspot;

import io.lolae.api.crm.CrmProvider;
import io.lolae.api.crm.CrmProviders;
import io.lolae.api.integration.connection.AdapterCache;
import io.lolae.api.integration.connection.Connection;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/** Resolves the account's HubSpot adapter from its stored connection; empty when the account has none. */
@Component
@ConditionalOnProperty(prefix = "lolae.crm", name = "provider", havingValue = "hubspot")
public class TenantCrmProviders implements CrmProviders {

    private final HubSpotConnectionService connections;
    private final AdapterCache<UUID, CrmProvider> cache = new AdapterCache<>(1024);

    public TenantCrmProviders(HubSpotConnectionService connections) {
        this.connections = connections;
    }

    @Override
    public Optional<CrmProvider> forAccount(UUID accountId) {
        if (accountId == null) {
            return Optional.empty();
        }
        Optional<Connection> connection = connections.find(accountId);
        if (connection.isEmpty()) {
            cache.evict(accountId);
            return Optional.empty();
        }
        return Optional.of(cache.resolve(accountId, connection.get(),
                c -> new HubSpotCrmProvider(connections.toConfig(c))));
    }
}
