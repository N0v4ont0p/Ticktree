package io.github.n0v4ont0p.ticktree;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static io.github.n0v4ont0p.ticktree.Status.FAILURE;
import static io.github.n0v4ont0p.ticktree.Status.RUNNING;
import static io.github.n0v4ont0p.ticktree.Status.SUCCESS;
import static org.assertj.core.api.Assertions.assertThat;

/** Phase 3 time-based decorators — all driven by {@link FakeClock}, never sleeping (PLAN.md §6.3, §10). */
class TimedDecoratorTest {

    private final Blackboard bb = new Blackboard();

    @Nested
    class TimeoutGroup {
        @Test void passesChildThroughBeforeExpiry() {
            FakeClock clock = new FakeClock();
            assertThat(new Timeout(1000, clock, new ScriptedLeaf(SUCCESS)).tick(bb)).isEqualTo(SUCCESS);
        }

        @Test void onExpiry_haltsRunningChildAndReturnsFailure() {
            FakeClock clock = new FakeClock();
            ScriptedLeaf child = new ScriptedLeaf(RUNNING);   // never finishes on its own
            Timeout t = new Timeout(1000, clock, child);

            assertThat(t.tick(bb)).isEqualTo(RUNNING);        // elapsed 0
            clock.advance(500);
            assertThat(t.tick(bb)).isEqualTo(RUNNING);        // elapsed 500 <= 1000
            clock.advance(600);                               // elapsed 1100 > 1000
            assertThat(t.tick(bb)).isEqualTo(FAILURE);
            assertThat(child.haltCount).isEqualTo(1);         // running child halted on expiry
            assertThat(child.tickCount).isEqualTo(2);         // not ticked on the expiry tick
        }
    }

    @Nested
    class CooldownGroup {
        @Test void blocksReRunUntilDurationElapses() {
            FakeClock clock = new FakeClock();
            ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
            Cooldown c = new Cooldown(1000, clock, child);

            assertThat(c.tick(bb)).isEqualTo(SUCCESS);   // child runs, cooldown starts
            assertThat(c.tick(bb)).isEqualTo(FAILURE);   // still cooling → child not ticked
            assertThat(child.tickCount).isEqualTo(1);

            clock.advance(1000);
            assertThat(c.tick(bb)).isEqualTo(SUCCESS);   // cooldown elapsed → child tickable again
            assertThat(child.tickCount).isEqualTo(2);
        }

        @Test void doesNotStartCoolingWhileChildStillRunning() {
            FakeClock clock = new FakeClock();
            ScriptedLeaf child = new ScriptedLeaf(RUNNING, RUNNING, SUCCESS);
            Cooldown c = new Cooldown(1000, clock, child);

            assertThat(c.tick(bb)).isEqualTo(RUNNING);   // child running — no cooldown started
            assertThat(c.tick(bb)).isEqualTo(RUNNING);   // ticked straight through, not blocked
            assertThat(child.tickCount).isEqualTo(2);

            assertThat(c.tick(bb)).isEqualTo(SUCCESS);   // child finishes now — cooldown starts here
            assertThat(c.tick(bb)).isEqualTo(FAILURE);   // and only NOW blocks re-runs
        }
    }

    @Nested
    class RateLimitGroup {
        @Test void throttlesChildTicks_returningRunningBetween() {
            FakeClock clock = new FakeClock();
            ScriptedLeaf child = new ScriptedLeaf(RUNNING);
            RateLimit r = new RateLimit(1000.0, clock, child);   // min period = 1_000_000 ns

            assertThat(r.tick(bb)).isEqualTo(RUNNING);   // first tick runs child
            assertThat(child.tickCount).isEqualTo(1);
            assertThat(r.tick(bb)).isEqualTo(RUNNING);   // throttled → child not ticked
            assertThat(child.tickCount).isEqualTo(1);

            clock.advance(1_000_000);
            assertThat(r.tick(bb)).isEqualTo(RUNNING);   // period elapsed → child ticked again
            assertThat(child.tickCount).isEqualTo(2);
        }

        @Test void allowedTickReportsChildActualStatus() {
            FakeClock clock = new FakeClock();
            assertThat(new RateLimit(1000.0, clock, new ScriptedLeaf(SUCCESS)).tick(bb)).isEqualTo(SUCCESS);
        }
    }

    @Nested
    class DelayGroup {
        @Test void withholdsChildUntilDurationElapses() {
            FakeClock clock = new FakeClock();
            ScriptedLeaf child = new ScriptedLeaf(SUCCESS);
            Delay d = new Delay(1000, clock, child);

            assertThat(d.tick(bb)).isEqualTo(RUNNING);   // waiting; child untouched
            clock.advance(500);
            assertThat(d.tick(bb)).isEqualTo(RUNNING);
            assertThat(child.tickCount).isEqualTo(0);

            clock.advance(500);                          // total 1000
            assertThat(d.tick(bb)).isEqualTo(SUCCESS);   // delay elapsed → child ticked
            assertThat(child.tickCount).isEqualTo(1);
        }
    }
}
