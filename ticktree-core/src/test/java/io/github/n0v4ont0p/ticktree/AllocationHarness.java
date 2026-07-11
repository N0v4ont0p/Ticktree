package io.github.n0v4ont0p.ticktree;

import java.lang.management.ManagementFactory;

/**
 * Shared allocation-measurement helper for the §7.3 zero-steady-state-allocation tests (test-only,
 * not shipped). Wraps {@code com.sun.management.ThreadMXBean.getThreadAllocatedBytes} — a per-thread
 * heap-allocation counter — behind a warm-up + measure pattern.
 *
 * <p><b>Why per-thread matters:</b> JIT compilation runs on separate compiler threads, so its
 * allocation does NOT pollute the measured thread's counter. Warm-up therefore only needs to ensure
 * the measured code is compiled (fast, non-deopting) before the measured pass; it doesn't need to
 * "absorb" compiler allocation.
 *
 * <p><b>WARMUP = MEASURE = 200,000.</b> Tiered C2 compilation kicks in around ~15k invocations of a
 * method; a 200k warm-up drives every node method in even a deep tree well past that with wide
 * margin, so the measured pass runs fully-compiled and stable (chosen for CI headroom, not just
 * local — see report). 200k measured iterations also make the threshold meaningful: see
 * {@link #NOISE_FLOOR_BYTES}.
 *
 * <p><b>NOISE_FLOOR_BYTES = 16,384.</b> The smallest realistic per-tick allocation is a single boxed
 * primitive (~16 bytes); over 200k iterations that is ~3.2 MB. 16 KB is ~200× below that, so it
 * cleanly separates "genuinely zero-alloc plus measurement jitter" from any real per-call allocation,
 * while leaving margin for a noisier shared CI runner.
 */
final class AllocationHarness {

    static final int WARMUP = 200_000;
    static final int MEASURE = 200_000;
    static final long NOISE_FLOOR_BYTES = 16_384;

    private static final com.sun.management.ThreadMXBean TMX = threadBean();

    private AllocationHarness() {}

    private static com.sun.management.ThreadMXBean threadBean() {
        java.lang.management.ThreadMXBean b = ManagementFactory.getThreadMXBean();
        return (b instanceof com.sun.management.ThreadMXBean) ? (com.sun.management.ThreadMXBean) b : null;
    }

    /** Whether per-thread allocation measurement is available (guard tests with assumeTrue on this). */
    static boolean supported() {
        return TMX != null && TMX.isThreadAllocatedMemorySupported();
    }

    /** Heap bytes allocated by {@code action} over {@link #MEASURE} iterations, after warm-up. */
    static long bytesOver(Runnable action) {
        TMX.setThreadAllocatedMemoryEnabled(true);
        long tid = Thread.currentThread().getId();
        for (int i = 0; i < WARMUP; i++) action.run();
        long before = TMX.getThreadAllocatedBytes(tid);
        for (int i = 0; i < MEASURE; i++) action.run();
        return TMX.getThreadAllocatedBytes(tid) - before;
    }
}
