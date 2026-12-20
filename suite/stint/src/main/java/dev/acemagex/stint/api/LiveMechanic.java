package dev.acemagex.stint.api;

import com.mojang.serialization.DataResult;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;

/**
 * A live mechanic: what a {@code stint:live_session} step runs on the world's clock while its session is held (the
 * garden's board). A system mod implements it; it only ever gains {@code default} methods. Made real in Stint 0.9.0
 * (docs/api-sketch-live-sessions.md); before it the step was a stub that called only {@link #deadline}.
 *
 * <p><b>Its state</b> is the checkpoint, kept in memory by reference while the target's zone is loaded: every call is
 * handed the same instance ({@link LiveContext#state()}), and a mutable type is the expected use. Stint encodes it only
 * at its own moments (the last holder leaving, a chunk of the zone unloading, the world saving, the server stopping) and
 * on {@link LiveContext#checkpoint()}.
 *
 * <p><b>Which calls may resolve the step</b> ({@code pass}, {@code fail}, {@code failStint}): {@link #begun},
 * {@link #tick}, {@link #act}, {@link #deadline}, {@link #holders} and {@link #loaded}; in {@link #unloading} and {@link #ended} it is
 * ignored and logged. Server thread only.
 *
 * @param <M> its settings, read from the session step's {@code "settings"."mechanic_settings"}
 * @param <C> its checkpoint, stored in the record under its own format
 * @param <A> an act a client or a server caller sends it
 * @param <L> a live change sent to watchers
 */
public interface LiveMechanic<M, C, A, L> {

    /** Its settings; refuse keys you do not know. */
    DataResult<M> settings(StepSettings in);

    /** The checkpoint's codec, format and first value. The first value must encode: it is written when the step begins. */
    StepFormat<C> checkpoint();

    StreamCodec<RegistryFriendlyByteBuf, A> acts();

    Class<A> actType();

    StreamCodec<RegistryFriendlyByteBuf, L> changes();

    /** How many may hold a session at once, from its settings (the garden: a cap in data). One by default. */
    default Party party(final M settings) {
        return Party.ONE;
    }

    /** Once a server tick while at least one holder is online in the zone's level and the whole zone is loaded; never otherwise (the author's C5). */
    default void tick(final LiveContext<M, C, L> ctx) {
    }

    /** An act from a holder, or with no player from the mechanic's own world side ({@link Stints#worldAct}). Applied in the order the server receives them. */
    default void act(final LiveAct<M, C, A, L> act) {
        act.ctx().refuse(Component.translatable("stint.act.none"));
    }

    /** The session's length ran out on the world's clock, held or not; called once the whole zone is loaded. By default the stint fails. */
    default void deadline(final LiveContext<M, C, L> ctx) {
        ctx.failStint(Component.translatable("stint.live.timed_out"));
    }

    // ---- Stint 0.9.0 ---------------------------------------------------------------------------------------------

    /** The type of the begin arguments this mechanic takes from {@link Stints#begin(net.minecraft.server.level.ServerPlayer, net.minecraft.resources.ResourceLocation, dev.acemagex.heddle.api.Touched, Object)}; {@code Void} (none) by default. */
    default Class<?> beginArgs() {
        return Void.class;
    }

    /**
     * The live step began: before the first tick, {@code ctx().player()} the beginner. The one place
     * {@link LiveContext#setLength} may be called. A throw here fails the stint ({@link #ended} then cleans up).
     */
    default void begun(final LiveBegin<M, C, L> begin) {
    }

    /**
     * Whether a player who does not hold the session may take it up or join its party by this touch: {@code ctx.player()}
     * is who touches, with what they hold in hand. Asked before its room is looked at; false leaves the touch to others
     * (a knack), with no refusal. Nothing it does changes the session. True by default.
     */
    default boolean mayJoin(final LiveContext<M, C, L> ctx) {
        return true;
    }

    /**
     * A player joined the party or left it, {@code ctx().holders()} being who holds it now. When the last one leaves,
     * this is heard first, then the checkpoint is written. Not called for the player who begins the stint, nor for
     * anyone when the stint ends.
     */
    default void holders(final LiveHolder<M, C, L> change) {
    }

    /**
     * The whole zone is loaded, has been compared with its expected blocks and is watched again, held or not: make again
     * what the world lost (the mechanic's own entities, which must never save). Once each time the zone loads.
     */
    default void loaded(final LiveContext<M, C, L> ctx) {
    }

    /**
     * A chunk of the zone is unloading (it is already marked not loaded): note what is going. No block may be placed or
     * expected. The checkpoint is written just after. Once each time the zone unloads; not called when the server stops.
     */
    default void unloading(final LiveContext<M, C, L> ctx) {
    }

    /**
     * The stint is ending, for any reason but {@code /stint prune}: {@code ctx().state()} is the last state, and the
     * record and its watch still stand, so {@code place} is expected and never reported. Called once.
     */
    default void ended(final LiveEnd<M, C, L> end) {
    }

    /** A whole view for a player who starts watching when none has been sent since the zone loaded. Nothing it does changes the session. Empty by default: that player waits for the next {@link LiveContext#send}. */
    default Optional<L> view(final LiveContext<M, C, L> ctx) {
        return Optional.empty();
    }

    /** Whether a call may have changed the state (asked after each); the record file is then marked to be saved. True by default. */
    default boolean changed(final LiveContext<M, C, L> ctx) {
        return true;
    }
}
