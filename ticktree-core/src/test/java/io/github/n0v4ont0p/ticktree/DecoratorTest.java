package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.FAILURE;
import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phase 3 non-time decorators (PLAN.md §6.3). Time-based ones live in {@link TimedDecoratorTest}. */
class DecoratorTest {

    private final Blackboard bb = new Blackboard();

    @Nested
    class StatelessRemaps {
        @Test void inverterSwapsTerminals_passesRunning() {
            assertThat(new Inverter(new ScriptedLeaf(SUCCESS)).tick(bb)).isEqualTo(FAILURE);
            assertThat(new Inverter(new ScriptedLeaf(FAILURE)).tick(bb)).isEqualTo(SUCCESS);
            assertThat(new Inverter(new ScriptedLeaf(RUNNING)).tick(bb)).isEqualTo(RUNNING);
        }

        @Test void forceSuccessMapsTerminalsToSuccess_passesRunning() {
            assertThat(new ForceSuccess(new ScriptedLeaf(FAILURE)).tick(bb)).isEqualTo(SUCCESS);
            assertThat(new ForceSuccess(new ScriptedLeaf(RUNNING)).tick(bb)).isEqualTo(RUNNING);
        }

        @Test void forceFailureMapsTerminalsToFailure_passesRunning() {
            assertThat(new ForceFailure(new ScriptedLeaf(SUCCESS)).tick(bb)).isEqualTo(FAILURE);
            assertThat(new ForceFailure(new ScriptedLeaf(RUNNING)).tick(bb)).isEqualTo(RUNNING);
        }

        /** Inverter, ForceSuccess, ForceFailure, RepeatForever, and Subtree all rely on Decorator's
         *  SHARED default doHalt (delegate to child) rather than overriding it themselves — this proves
         *  that shared code path actually works when a decorator using it is halted while its child is
         *  genuinely RUNNING (every existing halt-after-terminal call exercised only the no-op case). */
        @Test void sharedDefaultDoHalt_delegatesToARunningChild() {
            ScriptedLeaf child = new ScriptedLeaf(RUNNING);
            Inverter inv = new Inverter(child);

            assertThat(inv.tick(bb)).isEqualTo(RUNNING);
            inv.halt(bb);

            assertThat(child.haltCount).isEqualTo(1);
        }
    }

    @Nested
    class RepeatAndRetry {
        @Test void repeatRunsChildNTimes_thenSucceeds() {
            ScriptedLeaf child = new ScriptedLeaf(SUCCESS);   // instant success each activation
            Repeat r = new Repeat(3, child);
            assertThat(r.tick(bb)).isEqualTo(RUNNING);   // 1st success
            assertThat(r.tick(bb)).isEqualTo(RUNNING);   // 2nd
            assertThat(r.tick(bb)).isEqualTo(SUCCESS);   // 3rd → done
            assertThat(child.onEnterCount).isEqualTo(3); // child re-entered (restarted) each iteration
            assertThat(child.tickCount).isEqualTo(3);
        }

        @Test void repeatAbortsOnChildFailure() {
            Repeat r = new Repeat(3, new ScriptedLeaf(FAILURE));
            assertThat(r.tick(bb)).isEqualTo(FAILURE);
        }

        @Test void repeatForeverRestartsOnSuccess_exitsOnFailure() {
            ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
            RepeatForever r = new RepeatForever(child);
            assertThat(r.tick(bb)).isEqualTo(RUNNING);
            assertThat(r.tick(bb)).isEqualTo(RUNNING);
            assertThat(child.onEnterCount).isEqualTo(2);  // restarted each time
            assertThat(new RepeatForever(new ScriptedLeaf(FAILURE)).tick(bb)).isEqualTo(FAILURE);
        }

        @Test void retrySucceedsWithinAttempts() {
            // Each attempt re-enters the child (fresh activation), so the "fails then succeeds"
            // behaviour must be cross-activation state (MutableLeaf), not a per-activation script.
            MutableLeaf child = new MutableLeaf("c", FAILURE);
            Retry r = new Retry(3, child);
            assertThat(r.tick(bb)).isEqualTo(RUNNING);   // attempt 1 failed → retry
            child.status = SUCCESS;                      // the world changed
            assertThat(r.tick(bb)).isEqualTo(SUCCESS);   // attempt 2 (re-entered) succeeded
            assertThat(child.onEnterCount).isEqualTo(2);
        }

        @Test void retryExhaustsAttempts_returnsFailure() {
            Retry r = new Retry(2, new ScriptedLeaf(FAILURE));
            assertThat(r.tick(bb)).isEqualTo(RUNNING);   // attempt 1
            assertThat(r.tick(bb)).isEqualTo(FAILURE);   // attempt 2 → exhausted
        }

        @Test void retryPassesRunningThrough_withoutCountingAnAttempt() {
            ScriptedLeaf child = new ScriptedLeaf(RUNNING, FAILURE);
            Retry r = new Retry(1, child);   // only 1 attempt allowed
            assertThat(r.tick(bb)).isEqualTo(RUNNING);   // child still running — not an attempt yet
            assertThat(r.tick(bb)).isEqualTo(FAILURE);   // child's eventual FAILURE is attempt 1 of 1 → exhausted
        }

        @Test void repeatRejectsNonPositiveCount() {
            assertThatThrownBy(() -> new Repeat(0, new ScriptedLeaf(SUCCESS)))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RunOnceGroup {
        @Test void runsChildOnceEver_thenReplaysCachedResult() {
            ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
            RunOnce once = new RunOnce(child);

            assertThat(once.tick(bb)).isEqualTo(SUCCESS);   // runs the child (terminal → RunOnce terminal)
            assertThat(once.tick(bb)).isEqualTo(SUCCESS);   // re-activation → cached, child NOT ticked again
            assertThat(once.tick(bb)).isEqualTo(SUCCESS);
            assertThat(child.tickCount).isEqualTo(1);       // once ever, across activations
            assertThat(child.onEnterCount).isEqualTo(1);
        }

        /** The documented "while the child is still completing its single run it returns RUNNING and
         *  nothing is cached yet" behavior (RunOnce's own class doc) — every prior test used a child
         *  that was instantly terminal, never exercising the RUNNING/not-yet-cached branch. */
        @Test void whileChildStillRunning_returnsRunningAndDoesNotCacheYet() {
            ScriptedLeaf child = new ScriptedLeaf(RUNNING, RUNNING, SUCCESS);
            RunOnce once = new RunOnce(child);

            assertThat(once.tick(bb)).isEqualTo(RUNNING);   // not cached yet
            assertThat(once.tick(bb)).isEqualTo(RUNNING);   // still not cached
            assertThat(once.tick(bb)).isEqualTo(SUCCESS);   // now completes and caches
            assertThat(child.tickCount).isEqualTo(3);

            assertThat(once.tick(bb)).isEqualTo(SUCCESS);   // replayed from cache — child not re-ticked
            assertThat(child.tickCount).isEqualTo(3);
        }
    }

    @Nested
    class GuardGroup {
        @Test void guardTicksChildWhileConditionHolds() {
            ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
            Guard g = new Guard(b -> true, child);
            assertThat(g.tick(bb)).isEqualTo(SUCCESS);
            assertThat(child.tickCount).isEqualTo(1);
        }

        @Test void guardFlippingFalseWhileChildRunning_haltsChildAndFails() {
            boolean[] hold = {true};
            ScriptedLeaf child = new ScriptedLeaf(RUNNING);
            Guard g = new Guard(b -> hold[0], child);

            assertThat(g.tick(bb)).isEqualTo(RUNNING);   // condition true → child running
            assertThat(g.tick(bb)).isEqualTo(RUNNING);
            assertThat(child.haltCount).isEqualTo(0);

            hold[0] = false;                             // observer-abort
            assertThat(g.tick(bb)).isEqualTo(FAILURE);
            assertThat(child.haltCount).isEqualTo(1);    // running child halted exactly once
            assertThat(child.tickCount).isEqualTo(2);    // not ticked on the abort tick
        }
    }

    @Nested
    class SubtreeGroup {
        @Test void subtreeDelegatesAndReportsGivenName() {
            ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
            Subtree s = new Subtree("scoreRoutine", child);
            assertThat(s.name()).isEqualTo("scoreRoutine");
            assertThat(s.tick(bb)).isEqualTo(SUCCESS);
            assertThat(child.tickCount).isEqualTo(1);
            s.halt(bb);   // delegates (no-op here; child idle after terminal)
        }
    }
}
