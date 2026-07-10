package io.github.n0v4ont0p.ticktree;

/**
 * After the child returns a terminal status, blocks re-runs — returning FAILURE without ticking the
 * child — until {@code durationNanos} has elapsed since that terminal return; then the child is
 * tickable again as a fresh activation (PLAN.md §6.3).
 *
 * <p>The cooldown timer is CROSS-activation state (it must survive the decorator's own re-entry
 * after it returns a terminal), so it is intentionally not reset in onEnter.
 */
public final class Cooldown extends Decorator {

    private final long durationNanos;
    private final TimeSource clock;
    private boolean cooling = false;
    private long cooldownStartNanos;

    public Cooldown(long durationNanos, TimeSource clock, Node child) {
        super("cooldown", child);
        if (clock == null) throw new IllegalArgumentException("cooldown requires a TimeSource");
        this.durationNanos = durationNanos;
        this.clock = clock;
    }

    @Override
    protected Status doTick(Blackboard bb) {
        if (cooling) {
            if (clock.nowNanos() - cooldownStartNanos >= durationNanos) {
                cooling = false;                 // cooldown elapsed — child becomes tickable again
            } else {
                return Status.FAILURE;           // still cooling: do not tick the child
            }
        }
        Status s = child.tick(bb);
        if (s != Status.RUNNING) {               // child just finished — start cooling
            cooling = true;
            cooldownStartNanos = clock.nowNanos();
        }
        return s;
    }
}
