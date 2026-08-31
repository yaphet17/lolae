package io.lolae.api.crm;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae.crm")
public record CrmProperties(
        @DefaultValue("log") String provider,
        @DefaultValue("lolae_summary") String summaryPropertyName,
        @DefaultValue("https://api.hubapi.com") String hubspotBaseUrl
) {
}
