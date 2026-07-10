package io.github.n0v4ont0p.ticktree;

/** Real clock backing {@link TimeSource} with {@link System#nanoTime()}. */
public final class SystemTimeSource implements TimeSource {
    public static final SystemTimeSource INSTANCE = new SystemTimeSource();

    @Override
    public long nowNanos() {
        return System.nanoTime();
    }
}
