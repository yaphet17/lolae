package io.lolae.api.crm;

import io.lolae.api.integration.hubspot.HubSpotConnectionService;
import io.lolae.api.integration.hubspot.TenantCrmProviders;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** The CRM resolver bean is provider-gated: {@code log} (default) is dormant, {@code hubspot} is live. */
class CrmProvidersWiringTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(HubSpotConnectionService.class, () -> mock(HubSpotConnectionService.class))
            .withUserConfiguration(LogCrmProviders.class, TenantCrmProviders.class);

    @Test
    void defaultProviderWiresTheDormantLogResolver() {
        runner.run(context -> assertThat(context)
                .hasSingleBean(CrmProviders.class)
                .getBean(CrmProviders.class).isInstanceOf(LogCrmProviders.class));
    }

    @Test
    void hubspotProviderWiresTheTenantResolver() {
        runner.withPropertyValues("lolae.crm.provider=hubspot")
                .run(context -> assertThat(context)
                        .hasSingleBean(CrmProviders.class)
                        .getBean(CrmProviders.class).isInstanceOf(TenantCrmProviders.class));
    }
}
