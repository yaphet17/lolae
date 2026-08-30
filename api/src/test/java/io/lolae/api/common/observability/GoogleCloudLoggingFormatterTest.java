package io.lolae.api.common.observability;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NFR-4: the Cloud Logging formatter emits one JSON line carrying the Cloud Logging {@code severity}
 * + {@code message} fields and the per-run MDC correlation ({@code run}/{@code agent}), so the agent
 * reasoning chain for one run is filterable. WARN maps to Cloud Logging's WARNING severity.
 */
class GoogleCloudLoggingFormatterTest {

    private final GoogleCloudLoggingFormatter formatter = new GoogleCloudLoggingFormatter();
    private final LoggerContext context = new LoggerContext();

    @Test
    void emitsSeverityMessageAndRunCorrelationAsJson() {
        LoggingEvent event = new LoggingEvent("fqcn", context.getLogger("io.lolae.api.run.Orchestrator"),
                Level.INFO, "agent=analyst step=succeeded", null, null);
        event.setMDCPropertyMap(Map.of("run", "run-123", "agent", "analyst", "tenant", "uid-9"));

        String json = formatter.format(event);

        assertThat(json).contains("\"severity\":\"INFO\"");
        assertThat(json).contains("\"message\":\"agent=analyst step=succeeded\"");
        assertThat(json).contains("\"run\":\"run-123\"");
        assertThat(json).contains("\"agent\":\"analyst\"");
        assertThat(json).contains("\"tenant\":\"uid-9\"");
        assertThat(json).endsWith("\n");
    }

    @Test
    void mapsWarnToCloudLoggingWarningSeverity() {
        LoggingEvent event = new LoggingEvent("fqcn", context.getLogger("io.lolae"),
                Level.WARN, "agent=backlog step=skipped", null, null);
        event.setMDCPropertyMap(Map.of());

        assertThat(formatter.format(event)).contains("\"severity\":\"WARNING\"");
    }

    @Test
    void includesStackTraceInMessageOnError() {
        LoggingEvent event = new LoggingEvent("fqcn", context.getLogger("io.lolae"),
                Level.ERROR, "boom", new IllegalStateException("jira down"), null);
        event.setMDCPropertyMap(Map.of());

        assertThat(formatter.format(event))
                .contains("\"severity\":\"ERROR\"")
                .contains("java.lang.IllegalStateException: jira down");
    }
}
