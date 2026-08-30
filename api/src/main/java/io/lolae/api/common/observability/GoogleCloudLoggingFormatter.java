package io.lolae.api.common.observability;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import org.springframework.boot.json.JsonWriter;
import org.springframework.boot.logging.structured.JsonWriterStructuredLogFormatter;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Emits each log event as one JSON line in the shape Google Cloud Logging ingests natively (NFR-4):
 * {@code severity} and {@code message} are the fields Cloud Run/Logging promote, and the per-run MDC
 * ({@code run}/{@code agent}/{@code tenant}, set by {@link RunTrace}) rides along as top-level payload
 * fields, so the whole agent reasoning chain for one run pulls up with a single {@code jsonPayload.run}
 * filter. Only ids are logged, never transcript content (NFR-5). Activated in production only via
 * {@code logging.structured.format.console}; local dev and tests keep the human-readable console pattern.
 */
public class GoogleCloudLoggingFormatter extends JsonWriterStructuredLogFormatter<ILoggingEvent> {

    /** Top-level field names this formatter owns; an MDC key of the same name is dropped, not duplicated. */
    private static final Set<String> RESERVED = Set.of("severity", "message", "timestamp", "logger", "thread");

    public GoogleCloudLoggingFormatter() {
        super(JsonWriter.<ILoggingEvent>of(GoogleCloudLoggingFormatter::members).withNewLineAtEnd());
    }

    private static void members(JsonWriter.Members<ILoggingEvent> members) {
        members.add("severity", GoogleCloudLoggingFormatter::severityOf);
        members.add("message", GoogleCloudLoggingFormatter::messageOf);
        members.add("timestamp", event -> Instant.ofEpochMilli(event.getTimeStamp()).toString());
        members.add("logger", ILoggingEvent::getLoggerName);
        members.add("thread", ILoggingEvent::getThreadName);
        // run / agent / tenant (and any other MDC) as top-level fields for Cloud Logging filtering.
        members.addMapEntries(GoogleCloudLoggingFormatter::mdcWithoutReservedKeys);
    }

    private static Map<String, String> mdcWithoutReservedKeys(ILoggingEvent event) {
        Map<String, String> mdc = event.getMDCPropertyMap();
        if (mdc.isEmpty() || mdc.keySet().stream().noneMatch(RESERVED::contains)) {
            return mdc;
        }
        Map<String, String> filtered = new LinkedHashMap<>(mdc);
        filtered.keySet().removeAll(RESERVED);
        return filtered;
    }

    /** Maps logback levels onto Cloud Logging severities (which has no TRACE; WARN is WARNING). */
    private static String severityOf(ILoggingEvent event) {
        Level level = event.getLevel();
        if (level == Level.WARN) {
            return "WARNING";
        }
        if (level == Level.TRACE) {
            return "DEBUG";
        }
        return level.toString();
    }

    private static String messageOf(ILoggingEvent event) {
        String message = event.getFormattedMessage();
        IThrowableProxy throwable = event.getThrowableProxy();
        return throwable == null ? message : message + "\n" + ThrowableProxyUtil.asString(throwable);
    }
}
