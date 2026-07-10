package io.github.n0v4ont0p.ticktree;

/**
 * A typed, immutable handle to one blackboard slot (PLAN.md §6.5). The type parameter {@code T} is
 * the slot's value type, checked by the compiler at every {@link Blackboard} call site.
 *
 * <p><b>Identity-based (deliberate — PLAN.md §3.5 pitfall #3).</b> {@code Key} intentionally does
 * NOT override {@code equals}/{@code hashCode}: each constructed instance is its own distinct slot.
 * The {@code name} is for telemetry/debugging only, never for equality — so a {@code Key<Integer>}
 * and an unrelated {@code Key<String>} that happen to share a name can never collide in the backing
 * map. The normal usage pattern is to declare each key once as a {@code static final} constant and
 * share that instance:
 * <pre>{@code static final Key<Double> HEADING = Key.of("drive.heading", Double.class); }</pre>
 *
 * <p>The {@link Class} token additionally lets {@link Blackboard#set} reject a wrong-typed value
 * (via raw-type/reflection misuse) with a clear exception instead of a later {@link ClassCastException}.
 */
public final class Key<T> {

    private final String name;
    private final Class<T> type;

    private Key(String name, Class<T> type) {
        this.name = name;
        this.type = type;
    }

    public static <T> Key<T> of(String name, Class<T> type) {
        if (name == null) throw new IllegalArgumentException("key name must not be null");
        if (type == null) throw new IllegalArgumentException("key type must not be null");
        return new Key<>(name, type);
    }

    public String name() {
        return name;
    }

    /** The slot's value type — used by {@link Blackboard} for its defense-in-depth check. */
    Class<T> type() {
        return type;
    }

    // No equals/hashCode override: identity IS the slot. See class doc.

    @Override
    public String toString() {
        return "Key(" + name + ":" + type.getSimpleName() + ")";
    }
}
