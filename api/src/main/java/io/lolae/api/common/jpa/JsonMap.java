package io.lolae.api.common.jpa;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Concrete map type for JSONB columns — keeps Hibernate's {@code SqlTypes.JSON} mapping unambiguous. */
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

    public JsonMap and(String key, Object value) {
        put(key, value);
        return this;
    }

    public List<String> stringList(String key) {
        if (!(get(key) instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().map(String::valueOf).toList();
    }
}
