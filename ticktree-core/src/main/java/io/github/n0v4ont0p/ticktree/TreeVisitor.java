package io.github.n0v4ont0p.ticktree;

import java.util.ArrayList;
import java.util.List;

/**
 * Walks a built {@link BehaviorTree} to produce human/machine introspection (PLAN.md §6.8). Call it
 * yourself after a tick — it is NOT invoked from the tick path, so a tick with nobody watching does
 * zero telemetry work and no allocation. The only always-on cost is a single field write per node
 * ({@link AbstractNode#lastStatus()}), which this reads.
 */
public final class TreeVisitor {

    private static final String ARROW = " ▸ ";   // " ▸ "

    private TreeVisitor() {}

    /**
     * Compact active-path line, e.g. {@code "teleop ▸ autoScore ▸ alignToGoal [RUNNING]"}: the tree
     * name, then each currently-active node descending to the deepest one, then its last status.
     */
    public static String activePath(BehaviorTree tree) {
        StringBuilder sb = new StringBuilder(tree.name());
        AbstractNode cur = (AbstractNode) tree.root();
        AbstractNode next;
        while ((next = firstActiveChild(cur)) != null) {
            sb.append(ARROW).append(next.name());
            cur = next;
        }
        return sb.append(" [").append(cur.lastStatus()).append(']').toString();
    }

    /** Structured recursive snapshot of the tree, rooted at the root node. */
    public static NodeSnapshot snapshot(BehaviorTree tree) {
        return snapshotOf((AbstractNode) tree.root());
    }

    private static AbstractNode firstActiveChild(AbstractNode node) {
        for (Node c : node.children()) {
            AbstractNode child = (AbstractNode) c;
            if (child.isActive()) {
                return child;
            }
        }
        return null;
    }

    private static NodeSnapshot snapshotOf(AbstractNode node) {
        Node[] kids = node.children();
        List<NodeSnapshot> childSnaps = new ArrayList<>(kids.length);
        for (Node c : kids) {
            childSnaps.add(snapshotOf((AbstractNode) c));
        }
        return new NodeSnapshot(
            node.name(), node.getClass().getSimpleName(), node.lastStatus(), node.isActive(), childSnaps);
    }
}
