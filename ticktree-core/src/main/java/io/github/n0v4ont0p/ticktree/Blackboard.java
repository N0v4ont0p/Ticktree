package io.github.n0v4ont0p.ticktree;

import java.util.HashMap;
import java.util.Map;

/**
 * The tree's shared, typed key-value state, passed to every node each tick (PLAN.md §6.5).
 *
 * <p>Storage is an {@code Object}-typed map internally (the standard technique for a type-safe
 * generic wrapper), but the PUBLIC API is fully typed through {@link Key}: there is no raw
 * {@code Object}-keyed map exposed, so reads/writes are compile-checked and cannot mismatch types
 * (PLAN.md §3.5 pitfall #3).
 *
 * <p>Allocation: the map is created once and reused. Updating an already-present key
 * ({@link #set}) does not allocate (HashMap replaces the value in place), matching the §7.3
 * build-vs-steady-state rule — only a key's first insertion may grow the map.
 */
public final class Blackboard {

    private final Map<Key<?>, Object> store = new HashMap<>();

    /** Store {@code value} under {@code key}. Rejects null and (defense-in-depth) wrong-typed values. */
    public <T> void set(Key<T> key, T value) {
        if (key == null) throw new IllegalArgumentException("key must not be null");
        if (value == null) {
            throw new IllegalArgumentException("value must not be null (use has()/getOrDefault for absence)");
        }
        if (!key.type().isInstance(value)) {
            throw new IllegalArgumentException(
                "value " + value + " is not a " + key.type().getSimpleName() + " for " + key);
        }
        store.put(key, value);
    }

    /** The value stored under {@code key}, or {@code null} if unset. */
    public <T> T get(Key<T> key) {
        return key.type().cast(store.get(key));
    }

    /**
     * The value stored under {@code key}, or throws {@link IllegalStateException} (naming the key)
     * if unset. Use this in a guard/condition that requires a key to be present, so it fails
     * immediately and legibly at the real call site instead of NPEing on unboxing elsewhere.
     */
    public <T> T getRequired(Key<T> key) {
        Object v = store.get(key);   // set() rejects null, so absent <=> null here
        if (v == null) {
            throw new IllegalStateException("required blackboard key " + key + " is not set");
        }
        return key.type().cast(v);
    }

    /** The value stored under {@code key}, or {@code defaultValue} if unset. */
    public <T> T getOrDefault(Key<T> key, T defaultValue) {
        Object v = store.get(key);
        return v != null ? key.type().cast(v) : defaultValue;
    }

    /** Whether a value is currently stored under {@code key}. */
    public boolean has(Key<?> key) {
        return store.containsKey(key);
    }
}
