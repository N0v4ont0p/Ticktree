package io.github.n0v4ont0p.ticktree;

/**
 * Ticks the child at most {@code hz} times per second: the child is ticked only when at least
 * 1/hz has elapsed since it was last actually ticked; throttled (skipped) ticks return RUNNING
 * (PLAN.md §6.3).
 *
 * <p><b>Between-tick return = RUNNING</b> (PLAN leaves this open — decision, see report): a
 * throttled tick means "I deliberately didn't produce a fresh child result this cycle." RUNNING
 * says "in progress, ask again later" and avoids surfacing a stale TERMINAL status that a parent
 * composite could act on twice. (Rate-limiting an instant Condition is therefore not the intended
 * use; that would want a cache-last-result decorator instead.)
 */
public final class RateLimit extends Decorator {

    private final long minPeriodNanos;
    private final TimeSource clock;
    private boolean tickedThisActivation = false;   // reset in onEnter → first tick always runs child
    private long lastTickNanos;

    public RateLimit(double hz, TimeSource clock, Node child) {
        super("rateLimit", child);
        if (clock == null) throw new IllegalArgumentException("rateLimit requires a TimeSource");
        if (hz <= 0) throw new IllegalArgumentException("rateLimit hz must be > 0");
        this.minPeriodNanos = (long) (1_000_000_000L / hz);
        this.clock = clock;
    }

    @Override
    protected void onEnter(Blackboard bb) {
        tickedThisActivation = false;
    }

    @Override
    protected Status doTick(Blackboard bb) {
        long now = clock.nowNanos();
        if (!tickedThisActivation || now - lastTickNanos >= minPeriodNanos) {
            tickedThisActivation = true;
            lastTickNanos = now;
            return child.tick(bb);
        }
        return Status.RUNNING;   // throttled this cycle
    }
}
