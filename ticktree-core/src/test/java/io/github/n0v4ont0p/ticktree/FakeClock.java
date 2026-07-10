package io.github.n0v4ont0p.ticktree;

/**
 * Test clock: a manually-advanced {@link TimeSource}. Time only moves when a test calls
 * {@link #advance} — no test ever sleeps (PLAN.md §10).
 */
final class FakeClock implements TimeSource {
    private long nanos = 0;

    @Override public long nowNanos() { return nanos; }

    void advance(long deltaNanos) { nanos += deltaNanos; }
}
