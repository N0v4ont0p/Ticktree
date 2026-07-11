package io.github.n0v4ont0p.ticktree.ftc;

import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import com.qualcomm.robotcore.hardware.Gamepad;

import io.github.n0v4ont0p.ticktree.Condition;
import io.github.n0v4ont0p.ticktree.TickTree;

/**
 * Minimal gamepad-backed {@link Condition} factories (PLAN.md §9.3). The {@link Gamepad} reference is
 * stable while its fields update each loop, so these read the LIVE gamepad state on every tick.
 * Intentionally not an exhaustive wrapper — two representative helpers; richer ergonomics are Phase 8.
 */
public final class Conditions {

    private Conditions() {}

    /**
     * A Condition true while {@code test} holds for the gamepad, e.g.
     * {@code Conditions.gamepad("intake", gamepad1, g -> g.a)}.
     */
    public static Condition gamepad(String name, Gamepad gamepad, Predicate<Gamepad> test) {
        if (gamepad == null) throw new IllegalArgumentException("gamepad must not be null");
        if (test == null) throw new IllegalArgumentException("test must not be null");
        return TickTree.condition(name, bb -> test.test(gamepad));
    }

    /**
     * A Condition true while a trigger axis reads at or past {@code threshold}, e.g.
     * {@code Conditions.trigger("boost", gamepad1, g -> g.right_trigger, 0.5)}.
     */
    public static Condition trigger(String name, Gamepad gamepad, ToDoubleFunction<Gamepad> trigger, double threshold) {
        if (gamepad == null) throw new IllegalArgumentException("gamepad must not be null");
        if (trigger == null) throw new IllegalArgumentException("trigger must not be null");
        return TickTree.condition(name, bb -> trigger.applyAsDouble(gamepad) >= threshold);
    }
}
