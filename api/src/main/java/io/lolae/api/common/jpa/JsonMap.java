package io.lolae.api.common.jpa;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A concrete JSON-object type for JSONB columns (SRS document-shaped fields). Being a concrete class
 * keeps Hibernate's {@code @JdbcTypeCode(SqlTypes.JSON)} mapping unambiguous while reading as a plain
 * {@code Map<String, Object>} in code.
 */
public class JsonMap extends LinkedHashMap<String, Object> {

    public JsonMap() {
    }

    public JsonMap(Map<String, Object> source) {
        super(source);
    }

    public static JsonMap of(String key, Object value) {
        JsonMap map = new JsonMap();
        map.put(key, value);
        return map;
    }
}
