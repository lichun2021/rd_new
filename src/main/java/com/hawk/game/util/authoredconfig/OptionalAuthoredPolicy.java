package com.hawk.game.util.authoredconfig;

import java.util.function.Predicate;
import org.hawk.config.HawkConfigBase;
import org.hawk.config.HawkConfigStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Author-supplied failure isolation for optional policies. Hawk retains its normal path resolution.
 * First read loads once; only explicit reload/restart retries. No global storage registration.
 * Reload publishes one complete policy (or null), never a partially initialized or stale fallback.
 * Existing per-battle selection/probability caches are deliberately not rebuilt by reload.
 */
public final class OptionalAuthoredPolicy<T extends HawkConfigBase> {
    private static final Logger LOGGER = LoggerFactory.getLogger(OptionalAuthoredPolicy.class);
    private final Class<? extends T> rowClass;
    private final Predicate<T> valid;
    private final String resource;
    private volatile boolean loaded;
    private volatile T policy;

    public OptionalAuthoredPolicy(Class<? extends T> rowClass, Predicate<T> valid, String resource) {
        this.rowClass = rowClass;
        this.valid = valid;
        this.resource = resource;
    }

    public T get() {
        if (!loaded) {
            synchronized (this) {
                if (!loaded) reload();
            }
        }
        T current = policy;
        return current != null && valid.test(current) ? current : null;
    }

    public synchronized T reload() {
        T next = null;
        String failure = null;
        try {
            HawkConfigStorage storage = new HawkConfigStorage(rowClass);
            if (storage.getConfigSize() != 1 || !storage.checkValid()) {
                throw new IllegalArgumentException("expected exactly one valid id1 row");
            }
            next = storage.getConfigByKey(1);
            if (next == null || !valid.test(next)) {
                throw new IllegalArgumentException("missing valid id1 row");
            }
        } catch (Exception ex) {
            // Only this independent storage attempt is optional. Never catch Error or global init.
            // Do not copy exception messages: parser input may contain sensitive file content.
            next = null;
            failure = ex.getClass().getSimpleName();
        }
        policy = next;
        loaded = true;
        if (failure != null) {
            LOGGER.warn("Optional authored policy disabled; {}: {}", resource, failure);
        }
        return next;
    }
}
