package dev.acemagex.stint.api;

import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Beginning stints and acting on them, server thread only. Only Stint implements it. */
public interface Stints {

    /**
     * A system mod's own way in: a stint on what {@code touched} finds under one target file (a staked plot). A workpiece the
     * file is not for ({@code placed_from}, {@code pattern}; Stint 0.21.0) answers {@link StintStart.NotThis}. Nothing begins when
     * each step open from the start refuses (0.21.0): {@link StintStart.Refused}, and no {@link StintBegunEvent}.
     */
    StintStart begin(ServerPlayer player, ResourceLocation targetFile, Touched touched);

    /**
     * {@link #begin(ServerPlayer, ResourceLocation, Touched)} with arguments for the live mechanic the sequence runs
     * (Stint 0.9.0): handed to {@link LiveMechanic#begun}. Arguments of another type than the mechanic's
     * {@link LiveMechanic#beginArgs()} are refused before anything changes; on a target where a step has begun already or whose stint is another file's, or a sequence
     * with no live step beginning at once, they are ignored (logged).
     */
    StintStart begin(ServerPlayer player, ResourceLocation targetFile, Touched touched, Object args);

    /** What the mark does: the record a member or entity already belongs to, else every target file, those for certain workpieces first (Stint 0.21.0), then in ID order. */
    StintStart touch(ServerPlayer player, Touched touched);

    /** A server-side act on an open step (a step type's own timed-input handler, a system mod's hit); checked against the step. */
    ActResult act(ServerPlayer player, TargetIdentity target, String step, Object act);

    /**
     * One point of a stroke along an open {@code stint:trace} step's paths, from the server (a machine that traces, a test):
     * judged as a player's own sample is. Samples with one {@code stroke} number belong together (since 0.23.0).
     */
    ActResult trace(ServerPlayer player, TargetIdentity target, String step, int stroke, net.minecraft.world.phys.Vec3 at);

    /** One blow of an open {@code stint:hammer} step on one of its props, from the server: as a player's own, their tool looked at (since 0.23.0). */
    ActResult strike(ServerPlayer player, TargetIdentity target, String step, String prop);

    /**
     * Looks at the end of this tick whether the target of a stint still stands, and ends the stint when it does not. Stint
     * does so by itself when a member is broken; a mod asks when something else took the target (a tree chopped above its
     * foot). Nothing happens for a target with no stint (since 0.23.0).
     */
    void recheck(TargetIdentity target);

    /**
     * Said by an outcome in the yield of a sequence with {@code "harvest": false}, while it runs: what the stint pays with
     * could not be taken (a claim forbids it). The stint is not over then: the outcomes after this one are left out, nothing is given, what
     * was laid in stays, and the next touch pays again. An outcome that may say so comes first, since those before it have
     * run and will run again. It is meant for a target that pays by itself: a workpiece counts as used by then, so one that is
     * broken while the stint waits gives nothing back. Nothing happens at any other time (since 0.23.0).
     */
    void unpaid(TargetIdentity target);

    /**
     * An act on an open live step with no player, from the mechanic's own world side (an entity of its own reporting;
     * Stint 0.9.0): its source is {@link ActSource#WORLD}. Refused while nobody holds the session (its simulation stands
     * still), while the zone is not wholly loaded, and from inside another call on the same record.
     */
    ActResult worldAct(TargetIdentity target, String step, Object act);
}
