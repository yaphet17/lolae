package io.lolae.api.backlog;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "lolae.tickets")
public record TicketProperties(@DefaultValue("log") String provider) {
}
