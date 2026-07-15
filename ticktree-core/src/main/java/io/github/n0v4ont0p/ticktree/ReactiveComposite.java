package io.github.n0v4ont0p.ticktree;

/**
 * Shared logic for the REACTIVE (memoryless) composites (ReactiveSequence, ReactiveSelector) —
 * PLAN.md §6.2.
 *
 * <p>Re-ticks from index 0 EVERY tick, so earlier children (guards) are always re-evaluated. Same
 * {@code advanceOn} propagation as {@link MemoryComposite}. The extra job: if a guard flip changes
 * which child is RUNNING this tick, the previously-running child must be HALTED (preemption). The
 * only state kept is {@code lastRunning} — the index that was RUNNING last tick — which is
 * TickTree's own bookkeeping about which child to halt, NOT lifecycle management of the child
 * (the dumb-driver rule still holds: we call only tick()/halt() on children).
 */
abstract class ReactiveComposite extends Composite {

    private final Status advanceOn;
    private int lastRunning = -1;   // index RUNNING last tick, or -1; reset in onEnter

    ReactiveComposite(String name, Status advanceOn, Node[] children) {
        super(name, children);
        this.advanceOn = advanceOn;
    }

    @Override
    protected void onEnter(Blackboard bb) {
        lastRunning = -1;
    }

    @Override
    protected final Status doTick(Blackboard bb) {
        int runningThisTick = -1;
        Status result = advanceOn;      // if every child advances, that's the outcome
        for (int i = 0; i < children.length; i++) {
            Status s = children[i].tick(bb);
            if (s == advanceOn) {
                continue;               // this child passes — keep re-evaluating
            }
            if (s == Status.RUNNING) {
                runningThisTick = i;
                result = Status.RUNNING;
            } else {
                result = s;             // opposite terminal → short-circuit
            }
            break;
        }
        // Whichever child was RUNNING last tick is abandoned if a different (or no) child runs now.
        if (lastRunning != -1 && lastRunning != runningThisTick) {
            children[lastRunning].halt(bb);
        }
        lastRunning = runningThisTick;
        return result;
    }

    @Override
    protected void doHalt(Blackboard bb) {
        // Same reasoning as MemoryComposite.doHalt: AbstractNode only calls doHalt() while
        // active==true, which requires the last doTick() to have returned RUNNING — and doTick()
        // only sets result=RUNNING in the branch that also sets runningThisTick to a valid index
        // (never -1). So lastRunning is always valid here; no defensive check needed (Round 15).
        children[lastRunning].halt(bb);
    }
}
