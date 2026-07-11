package io.github.n0v4ont0p.ticktree.ftc;

import java.lang.reflect.Proxy;

import org.firstinspires.ftc.robotcore.external.Telemetry;

import org.junit.jupiter.api.Test;

import io.github.n0v4ont0p.ticktree.BehaviorTree;
import io.github.n0v4ont0p.ticktree.Blackboard;
import io.github.n0v4ont0p.ticktree.Status;
import io.github.n0v4ont0p.ticktree.TickTree;
import io.github.n0v4ont0p.ticktree.TreeVisitor;

import static org.assertj.core.api.Assertions.assertThat;

/** Phase 7 Part B: TreeTelemetry writes the active-path line to SDK Telemetry (§9.3, §6.8). */
class TreeTelemetryTest {

    @Test void addActivePathWritesTheActivePathLineUnderCaption() {
        // Telemetry is a large interface — use a dynamic proxy that just records the addData(caption, value) call.
        Object[] captured = new Object[2];
        Telemetry telemetry = (Telemetry) Proxy.newProxyInstance(
            Telemetry.class.getClassLoader(),
            new Class[]{Telemetry.class},
            (proxy, method, args) -> {
                if (method.getName().equals("addData") && args != null && args.length == 2) {
                    captured[0] = args[0];
                    captured[1] = args[1];
                }
                Class<?> rt = method.getReturnType();
                if (rt == boolean.class) return false;
                if (rt.isPrimitive()) return 0;
                return null;
            });

        BehaviorTree tree = TickTree.tree("teleop")
            .root(TickTree.action("run", () -> Status.RUNNING))
            .build(new Blackboard());
        tree.tick();

        TreeTelemetry.addActivePath(telemetry, "Tree", tree);

        assertThat(captured[0]).isEqualTo("Tree");
        assertThat(captured[1]).isEqualTo(TreeVisitor.activePath(tree));   // "teleop ▸ run [RUNNING]"
    }
}
