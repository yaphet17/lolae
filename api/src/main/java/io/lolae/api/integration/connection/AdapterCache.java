package io.lolae.api.integration.connection;

import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Caches per-owner vendor adapters keyed by the connection's {@code updatedAt} fingerprint, so a
 * reconnect takes effect without a restart. Cleared wholesale past {@code maxEntries}; adapters rebuild.
 */
public final class AdapterCache<K, A> {

    private final int maxEntries;
    private final ConcurrentHashMap<K, Cached<A>> cache = new ConcurrentHashMap<>();

    public AdapterCache(int maxEntries) {
        this.maxEntries = maxEntries;
    }

    public A resolve(K key, Connection connection, Function<Connection, A> factory) {
        Instant fingerprint = connection.getUpdatedAt();
        Cached<A> cached = cache.get(key);
        if (cached != null && Objects.equals(cached.fingerprint(), fingerprint)) {
            return cached.adapter();
        }
        A adapter = factory.apply(connection);
        if (cache.size() >= maxEntries) {
            cache.clear();
        }
        cache.put(key, new Cached<>(fingerprint, adapter));
        return adapter;
    }

    public void evict(K key) {
        cache.remove(key);
    }

    private record Cached<A>(Instant fingerprint, A adapter) {
    }
}
