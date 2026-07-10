package io.github.n0v4ont0p.ticktree;

/**
 * Injectable clock for time-based decorators (PLAN.md §6.3, §8.4). A single method returning the
 * current time as {@code long} nanoseconds — no {@code java.time} in the tick path. Injecting this
 * (instead of calling {@link System#nanoTime()} directly) is what makes timeout/cooldown/rateLimit/
 * delay testable with a fake clock and no sleeping (§10).
 *
 * <p>(Pulled forward from Phase 4 because Phase 3's time-based decorators cannot be implemented
 * without it; the typed {@code Key<T>} Blackboard store remains Phase 4's job.)
 */
public interface TimeSource {
    /** Current time in nanoseconds. Only differences are meaningful (may be negative in absolute). */
    long nowNanos();
}
