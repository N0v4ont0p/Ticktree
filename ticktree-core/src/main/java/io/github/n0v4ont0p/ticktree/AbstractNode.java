package io.github.n0v4ont0p.ticktree;

/**
 * Base class that supplies the activation lifecycle so every driver can be dumb (PLAN.md §6.1,
 * §6.6; addresses §3.5 pitfall #1 — tree state leaking across ticks — by centralizing the
 * "newly activating vs. continuing" bookkeeping in ONE place instead of every composite).
 *
 * <p>{@link #tick} is the fixed entry point: on the first tick of an activation it calls the
 * {@link #onEnter} hook once, delegates the real work to {@link #doTick}, and clears the active
 * flag when a terminal status (SUCCESS/FAILURE) is returned so the next tick re-enters. {@link #halt}
 * calls {@link #doHalt} only if currently active and resets the flag. Subclasses implement
 * {@link #doTick} and {@link #name}; {@link #onEnter}/{@link #doHalt} are optional hooks.
 */
public abstract class AbstractNode implements Node {

    static final Node[] NO_CHILDREN = new Node[0];

    private boolean active = false;      // true between onEnter and the terminal tick / halt
    private Status lastStatus = null;    // most recent tick() return, for introspection (§6.8)

    @Override
    public final Status tick(Blackboard bb) {
        if (!active) {
            onEnter(bb);
            active = true;
        }
        Status s = doTick(bb);
        if (s != Status.RUNNING) {
            active = false;   // terminal — next tick starts a fresh activation
        }
        lastStatus = s;       // single field write, no allocation — always on, not "telemetry work"
        return s;
    }

    /** The most recent status this node returned from {@link #tick}, or null if never ticked (§6.8). */
    public final Status lastStatus() {
        return lastStatus;
    }

    /** Whether this node is mid-activation (last tick returned RUNNING and it hasn't been halted). */
    public final boolean isActive() {
        return active;
    }

    /** This node's children, for the introspection walk (§6.8). Empty for leaves; overridden by
     *  {@link Composite} and {@link Decorator}. Package-private — not part of the public Node API. */
    Node[] children() {
        return NO_CHILDREN;
    }

    @Override
    public final void halt(Blackboard bb) {
        if (active) {
            doHalt(bb);
            active = false;
        }
    }

    /** Called once per activation, before the first {@link #doTick}. Reset per-activation state here. */
    protected void onEnter(Blackboard bb) {}

    /** The node's real per-tick logic. Returns SUCCESS, FAILURE, or RUNNING. */
    protected abstract Status doTick(Blackboard bb);

    /** Called when preempted while RUNNING — stop any actuators / side effects this node owns. */
    protected void doHalt(Blackboard bb) {}
}
