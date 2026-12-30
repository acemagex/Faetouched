package dev.acemagex.stint.api;

import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetSpec;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a step type is handed on each call: the target and record, its settings and state, and the ways it changes the
 * stint. Only Stint implements it, so it may gain methods in a minor release (0.2.0 added the record's props, on
 * Heddle 0.10.0's prop lines). Valid only during the call it is given to; server thread only.
 *
 * <p>Resolving ({@link #pass}, {@link #fail}, {@link #skip}, {@link #failStint}) takes effect after the call returns,
 * never inside it, so a step type may set its state and resolve in either order. The first resolution wins; later ones
 * in the same call are ignored (logged).
 */
public interface StepContext<S, T> {

    /** The target's level (an entity target: the entity's level now). */
    ServerLevel level();

    /** The record as it stands, this step included (a snapshot). */
    RecordView record();

    /** This step's ID in the sequence. */
    String step();

    S settings();

    /** The step's state now. */
    T state();

    /** Replaces the step's state whole; encoded and written into the record at once (a value its codec refuses throws here). */
    void state(T next);

    /** The world's game time (the overworld's), the clock every stored time is on. */
    long now();

    /** The player acting or beginning; empty at a deadline found with no player (a chunk loading). */
    Optional<ServerPlayer> player();

    /** The acting player's session on this target (a Heddle activity claiming {@code heddle:attack} and {@code heddle:beat}), for a step's own timed input. */
    Optional<Activity> session();

    /** The target's holders who are online. */
    Set<ServerPlayer> holders();

    /** The target file's spec, for anchors, numbers and the still-there check; empty if the file no longer loads. */
    Optional<TargetSpec> spec();

    /** The spec's anchors now (a blob's exposed faces, worked out live). */
    List<Anchor> anchors();

    /**
     * A rule context for this step's quantities and conditions: the target's level, the acting player as the actor and
     * their main-hand stack as the item (when there is a player), and the target with its drawn numbers and the kind's
     * live ones ({@code heddle:target_number}); by name, the inputs drawn (0.14.0) and what a workpiece was placed from
     * ({@link Workpieces#PLACED_FROM}, 0.19.0).
     */
    RuleContext.Builder rules();

    /**
     * The step's own luck (0.25.0): a new source at each call, worked out from the stint's luck, the step and how often it asked
     * before. A stint played again draws the same, so a step type takes its luck from here and never from the level. Asked in a call that
     * changes nothing ({@link StepType#ready}, {@link StepType#mayAct}), it is the level's.
     */
    default net.minecraft.util.RandomSource random() {
        return level().getRandom();
    }

    /** Passes this step with a score from 0 to 1 (clamped). */
    void pass(double score);

    /**
     * Passes this step without a score: a yield's weighted mean leaves the step out, weight and all (Stint 0.8.0). For a
     * step that had nothing to play through no fault of the player's.
     */
    void passUnscored();

    /**
     * Stops the sequence's clock for good, if one is running (Stint 0.8.0): what is left runs by itself, so it can no
     * longer cost the player anything.
     */
    void stopClock();

    /**
     * Fails this step with the share it scored (0 to 1, clamped; misses count 0); the step's {@code on_fail} decides
     * what follows (see {@link OnFail}).
     */
    void fail(double scoreSoFar);

    /** {@link #fail(double)} with nothing scored. */
    default void fail() {
        fail(0);
    }

    /** Skips this step: an optional step only (refused and logged on a required one). */
    void skip();

    /**
     * Ends the stint, failed, its inputs lost: a step type's own loss (a live session's timer). Allowed only when the
     * step's type offers {@link OnFail#FAIL_STINT} ({@link StepType#offers}), and never on ore (the builder's floor);
     * otherwise refused and logged, and nothing changes.
     */
    void failStint(Component reason);

    /** Tells the acting player why nothing happened; changes nothing. */
    void refuse(Component reason);

    /** Keeps the acting holder's session from timing out for idleness. */
    void touch();

    /** The step's input count from data, worked out now; 0 for a step with no input or no acting player. Of a list of inputs (0.14.0) this, {@link #inputsHeld} and {@link #draw} mean the first. */
    int inputsWanted();

    /** How many of the step's input the acting player holds now, inventory and offhand; 0 with no input or no player (Stint 0.3.0). */
    int inputsHeld();

    /** Draws inputs from the acting player's inventory (the step's {@code input}), written into the record at once. */
    DrawResult draw(int count);

    /** Starts a choreography: one message to every watcher, with its start in game time. Its params are at most 1 KiB as NBT; more is refused (logged). */
    void choreograph(ResourceLocation id, int ticks, CompoundTag params);

    /** A held zone: the block the step is about to make at {@code pos} by another path, so the watch never reports it. */
    void setExpected(BlockPos pos, BlockState state);

    /** A held zone: sets the block and expects it. */
    void place(BlockPos pos, BlockState state);

    /** Records a new target this stint made (a felled log), released, under its target file. */
    void handOff(Target target, ResourceLocation targetFile);

    // ---- Stint 0.2.0: props --------------------------------------------------------------------------

    /** The props a step of this record owns (this step or another), in the order set (Stint 0.2.0). */
    List<PropLine> props(String step);

    /**
     * Adds a prop this step owns, or replaces the one with the same key (Stint 0.2.0). Written into the record at once
     * and sent to every watcher with the next summary, inside this step's shown data. Throws when the key is longer than
     * 24 characters, or the step or the record would hold more than 8 or 32 props (0.2.0's bounds, so a step's shown
     * data stays under its 4 KiB), or the line names a backing entity (not supported in 0.2.0: Stint would
     * have to make and remove the entity), and draws it without its {@code pick}: that is only
     * where a {@code stint:hammer} strikes it (0.23.0), a shape in the prop's posed frame. A step that wants its props picked
     * otherwise puts a scene of its own.
     */
    void setProp(PropLine line);

    /** Changes a prop any step of this record owns (a drive moving the spikes another step set); nothing when there is none by that key (Stint 0.2.0). */
    void changeProp(String step, String key, UnaryOperator<PropLine> change);

    /** Removes a prop any step of this record owns; nothing when there is none (Stint 0.2.0). */
    void removeProp(String step, String key);

    // ---- Stint 0.7.0 ---------------------------------------------------------------------------------------------

    /**
     * Drops members this step took away from the record's target (a carving's chipped blocks, Stint 0.7.0), so the
     * target's still-there check and its harvest see only what is left. The record keeps its identity; a member not in
     * the target is ignored; the last member is never dropped (refused and logged). Written into the record at once.
     */
    void dropMembers(java.util.Collection<BlockPos> gone);

    // ---- Stint 0.16.0 --------------------------------------------------------------------------------------------

    /**
     * Sets this step's deadline anew, {@code ticks} (at least 1) of the server from now: {@link StepType#deadline} is called when
     * they have passed, whatever {@code "length"} its file gave it. Saved with the record. A live mechanic sets its length once,
     * as it begins ({@code LiveContext.setLength}), and this is the same there. Stint's own contexts all have it; the default is for
     * another mod's stand-in for a test.
     */
    default void deadlineIn(final long ticks) {
        throw new UnsupportedOperationException("this context sets no deadline");
    }
}
