package io.lolae.api.common.exception;

import org.springframework.http.HttpStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Base of the Lolae exception hierarchy. Carries the HTTP status the central handler maps to and
 * an ordered bag of diagnostic properties that are logged (never returned to the client) for 5xx.
 */
public class LolaeApiException extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, Object> properties = new LinkedHashMap<>();

    public LolaeApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public LolaeApiException set(String key, Object value) {
        properties.put(key, value);
        return this;
    }

    public Map<String, Object> getProperties() {
        return properties;
    }

    public String getMessageWithProperties() {
        return properties.isEmpty() ? getMessage() : getMessage() + " " + properties;
    }
}
