package io.github.n0v4ont0p.ticktree;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static io.github.n0v4ont0p.ticktree.Parallel.Policy.REQUIRE_ALL;
import static io.github.n0v4ont0p.ticktree.Parallel.Policy.REQUIRE_ONE;
import static io.github.n0v4ont0p.ticktree.Status.FAILURE;
import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static org.assertj.core.api.Assertions.assertThat;

/** Phase 2 Part B: Parallel, full 2×2 policy matrix (PLAN.md §6.2). */
class ParallelTest {

    /** Each row: successPolicy, failurePolicy, the two children's (immediate) statuses, expected
     *  outcome — chosen so the outcome is decided by success/failure COUNTS against the policies. */
    static Stream<Arguments> policyGrid() {
        return Stream.of(
            // REQUIRE_ALL success / REQUIRE_ONE failure  ("all must succeed; any fail aborts")
            Arguments.of(REQUIRE_ALL, REQUIRE_ONE, SUCCESS, SUCCESS, SUCCESS),
            Arguments.of(REQUIRE_ALL, REQUIRE_ONE, SUCCESS, FAILURE, FAILURE),
            // REQUIRE_ALL success / REQUIRE_ALL failure  (succeed iff all succeed; fail iff all fail)
            Arguments.of(REQUIRE_ALL, REQUIRE_ALL, SUCCESS, SUCCESS, SUCCESS),
            Arguments.of(REQUIRE_ALL, REQUIRE_ALL, FAILURE, FAILURE, FAILURE),
            // REQUIRE_ONE success / REQUIRE_ONE failure  (race; success wins a same-tick tie)
            Arguments.of(REQUIRE_ONE, REQUIRE_ONE, FAILURE, SUCCESS, SUCCESS),
            Arguments.of(REQUIRE_ONE, REQUIRE_ONE, FAILURE, FAILURE, FAILURE),
            // REQUIRE_ONE success / REQUIRE_ALL failure  (any success wins; fail only if all fail)
            Arguments.of(REQUIRE_ONE, REQUIRE_ALL, FAILURE, SUCCESS, SUCCESS),
            Arguments.of(REQUIRE_ONE, REQUIRE_ALL, FAILURE, FAILURE, FAILURE)
        );
    }

    @ParameterizedTest
    @MethodSource("policyGrid")
    void policyMatrixDecidesByCounts(Parallel.Policy sp, Parallel.Policy fp,
                                     Status childA, Status childB, Status expected) {
        Parallel p = new Parallel(sp, fp, new ScriptedLeaf("a", childA), new ScriptedLeaf("b", childB));
        assertThat(p.tick(new Blackboard())).isEqualTo(expected);
    }

    @Test
    void ticksAllChildrenEachTick_notShortCircuit() {
        ScriptedLeaf a = new ScriptedLeaf("a", RUNNING);
        ScriptedLeaf b = new ScriptedLeaf("b", RUNNING);
        Parallel p = Parallel.all(a, b);

        assertThat(p.tick(new Blackboard())).isEqualTo(RUNNING);
        assertThat(a.tickCount).isEqualTo(1);
        assertThat(b.tickCount).isEqualTo(1);   // both ticked even though the first was RUNNING
    }

    @Test
    void onTerminalDecision_haltsStillRunningChildrenExactlyOnce() {
        ScriptedLeaf done = new ScriptedLeaf("done", SUCCESS);       // finishes tick 1
        ScriptedLeaf running = new ScriptedLeaf("running", RUNNING); // still going
        Parallel race = Parallel.race(done, running);               // REQUIRE_ONE success → resolves

        assertThat(race.tick(new Blackboard())).isEqualTo(SUCCESS);
        assertThat(running.haltCount).isEqualTo(1);   // the still-running child was halted once
        assertThat(done.haltCount).isEqualTo(0);      // the naturally-finished child is not halted
    }

    /** Regression for the Round 5 interaction: a child that has gone terminal must NEVER be ticked
     *  again within the same Parallel activation (re-ticking would re-run its onEnter and restart it). */
    @Test
    void parallel_doesNotReTickAlreadyTerminalChild() {
        ScriptedLeaf quick = new ScriptedLeaf("quick", SUCCESS);            // terminal on tick 1
        ScriptedLeaf slow = new ScriptedLeaf("slow", RUNNING, RUNNING, SUCCESS);
        Parallel p = new Parallel(REQUIRE_ALL, REQUIRE_ONE, quick, slow);   // waits for both to succeed
        Blackboard bb = new Blackboard();

        assertThat(p.tick(bb)).isEqualTo(RUNNING);   // quick SUCCESS, slow RUNNING → not all-success yet
        assertThat(p.tick(bb)).isEqualTo(RUNNING);   // quick skipped, slow RUNNING
        assertThat(p.tick(bb)).isEqualTo(SUCCESS);   // quick skipped, slow SUCCESS → all succeeded

        assertThat(quick.tickCount).isEqualTo(1);    // ticked once despite three Parallel ticks
        assertThat(quick.onEnterCount).isEqualTo(1); // never re-entered / restarted
        assertThat(slow.tickCount).isEqualTo(3);
    }

    /** Distinct from onTerminalDecision above: an EXTERNAL .halt(bb) call (e.g. the tree being
     *  halted at OpMode stop) while Parallel is mid-activation and has NOT yet resolved — exercises
     *  Parallel's doHalt() reached via preemption, not via its own internal terminal decision. */
    @Test
    void externalHalt_whileUnresolved_haltsAllStillRunningChildren() {
        ScriptedLeaf a = new ScriptedLeaf("a", RUNNING);
        ScriptedLeaf b = new ScriptedLeaf("b", RUNNING);
        Parallel p = Parallel.all(a, b);
        Blackboard bb = new Blackboard();

        assertThat(p.tick(bb)).isEqualTo(RUNNING);   // neither resolved yet
        p.halt(bb);

        assertThat(a.haltCount).isEqualTo(1);
        assertThat(b.haltCount).isEqualTo(1);
    }
}
