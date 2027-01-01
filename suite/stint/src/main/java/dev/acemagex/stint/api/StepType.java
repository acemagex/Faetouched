package dev.acemagex.stint.api;

import com.mojang.serialization.DataResult;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * A step type: Java, registered in {@link RegisterStintEvent} by Stint or by a system mod, named by ID in a sequence
 * file and tuned by the step's settings there. A system mod implements it; it only ever gains {@code default} methods.
 * Every method takes one context object, so a field can be added to the context without changing any step type.
 *
 * <p>Called on the server thread only. A step type keeps no state of its own between calls: its state is {@code T},
 * stored in the record under the type's own format ({@link #state()}), replaced whole through
 * {@link StepContext#state(Object)}.
 *
 * @param <S> the step's settings, read once per data load
 * @param <T> the step's state in the record
 * @param <A> an act a client or a server caller sends to the step
 */
public interface StepType<S, T, A> {

    /** The step's settings: its {@code "settings"} object in the sequence (empty when absent). Refuse keys you do not know. */
    DataResult<S> settings(StepSettings in);

    /** The step's state in the record: its codec, format number, first value and migrations. */
    StepFormat<T> state();

    /** How an act is sent from a client; {@link Acts#none()} for a step that takes none. An act is at most 1 KiB encoded. */
    StreamCodec<RegistryFriendlyByteBuf, A> acts();

    /** The act's class, so an act handed in from Java is checked before it reaches {@link #act}. */
    Class<A> actType();

    /** The consequences a failure of this step may name in data; the load refuses any other. */
    default Set<OnFail> offers() {
        return EnumSet.of(OnFail.COUNT_AS_MISSED);
    }

    /**
     * True when a client may send this step acts through Stint's {@code stint:act} payload. False by default: a step
     * whose acts come from the server alone (a beat's hits, judged by Heddle's timed input) never takes one from a
     * client, whatever the client sends.
     */
    default boolean clientActs() {
        return false;
    }

    /** True when the step draws its inputs itself ({@link StepContext#draw}); otherwise Stint draws them all before {@link #begin}. */
    default boolean drawsInputsItself() {
        return false;
    }

    /**
     * Whether this step, with these settings, draws its inputs itself (Stint 0.3.0); the engine asks this one. By
     * default the type-wide answer, {@link #drawsInputsItself()}, so no step type's behaviour changes.
     */
    default boolean drawsInputsItself(final S settings) {
        return drawsInputsItself();
    }

    /** {@link #acts()} for a step with these settings (Stint 0.9.0); the type-wide codec by default. */
    default StreamCodec<RegistryFriendlyByteBuf, ?> acts(final S settings) {
        return acts();
    }

    /** {@link #actType()} for a step with these settings (Stint 0.9.0); the type-wide class by default. */
    default Class<?> actType(final S settings) {
        return actType();
    }

    /** {@link #clientActs()} for a step with these settings (Stint 0.9.0); the type-wide answer by default. */
    default boolean clientActs(final S settings) {
        return clientActs();
    }

    /**
     * What the player reads after "Failed: " when this step fails its stint and its file has no words of its own
     * ({@code "fail_text"}, Stint 0.22.0): a few words on what went wrong, in lower case and with no full stop. By default
     * "the work went wrong". Asked for a failure with no reason of its own ({@code StepContext.fail}): one that
     * {@code failStint} ends says the reason given there. Not asked when the time ran out or the work was left: Stint says that itself.
     */
    default Component failText(final S settings) {
        return Component.translatable("stint.failed.work");
    }

    /**
     * Whether each act of a player's on this step asks again what the step's {@code "needs"} asks of the stack in their hand
     * (Stint 0.24.0): then an act with anything else in hand is refused before {@link #act}, as though it had never been made.
     * Only the conditions that read that stack and nothing else are asked again; the rest is asked once, when the step begins.
     * A client is sent those conditions with the step's {@link #shown} data, as texts under {@code stint_tool}. While the step is
     * open and has not begun it is sent them alone, beside {@code stint_waits}. False by default.
     */
    default boolean handAtEveryAct() {
        return false;
    }

    /** The step became current (or, optional, open). It may resolve at once (the mark does). */
    void begin(StepContext<S, T> ctx);

    /** A player's act, from the step's client half or a server caller. By default the step takes no acts. */
    default void act(final StepAct<S, T, A> act) {
        act.ctx().refuse(Component.translatable("stint.act.none"));
    }

    /**
     * Asked before an act on this step ends the step before it ({@code "ended_by"}, Stint 0.8.0), while this step is not
     * yet open: a reason refuses the act, told to the player, and nothing changes. {@code ctx} changes nothing and its
     * state is the first value. The act itself still reaches {@link #act}, which checks for itself.
     */
    default Optional<Component> mayAct(final StepContext<S, T> ctx, final A act) {
        return Optional.empty();
    }

    /**
     * The step ends now, not by its own rules: a later step's act ended it, or the sequence's clock ran out (Stint
     * 0.8.0). Resolve with what there is so far. By default it fails with nothing scored, as it also does when nothing
     * is resolved here.
     */
    default void endNow(final StepContext<S, T> ctx) {
        ctx.fail();
    }

    /**
     * Whether this open step has all it asks for and only waits for something to play out (Stint 0.13.0). An act of the later
     * step that ends it ({@code "ended_by"}) then ends it at the first try: there is nothing left to lose, so the player is
     * not asked to act again. {@code ctx} changes nothing. False by default.
     */
    default boolean finished(final StepContext<S, T> ctx) {
        return false;
    }

    /** A time-gated step's deadline passed (found when it passed, at a chunk load or at a touch). By default it fails. */
    default void deadline(final StepContext<S, T> ctx) {
        ctx.fail();
    }

    /** The session on the target ended (left, idle, too far, death, logout). An open step waits as it is by default. */
    default void left(final StepContext<S, T> ctx) {
    }

    /**
     * What clients need of the step's state to draw it, sent in the summary; at most 4 KiB as NBT ({@code Summary.MAX_SHOWN}),
     * the step's props included, or it is left out. Since Stint 0.2.0 Stint adds the props the step owns under
     * {@link StintProp#SHOWN_KEY}, which a step type does not write (if it does, its own data is sent and its props are
     * not, logged). When a summary passes
     * 8 KiB, resolved steps' shown data is dropped first: keep it small.
     */
    default Optional<CompoundTag> shown(final StepContext<S, T> ctx) {
        return Optional.empty();
    }

    /**
     * Asked before the step's inputs are drawn and before {@link #begin} (Stint 0.2.0): a reason refuses to begin, told
     * to the player; the step stays pending and unbegun, its inputs undrawn, and the next touch asks again. A stint's first
     * step is asked before there is a stint (since 0.21.0): the context's record is then in no world file and nobody holds it.
     */
    default Optional<Component> ready(final StepContext<S, T> ctx) {
        return Optional.empty();
    }

    /**
     * A choreography this record played has ended: its start plus its ticks have passed, found on the server tick with
     * the target loaded, also after a restart (Stint 0.2.0). Told to every open, begun step of the record.
     */
    default void choreographyEnded(final StepContext<S, T> ctx, final ResourceLocation choreography) {
    }

    /**
     * A player took the stint up (a touch) while this step was open and already begun: a resume, by its holder again or
     * by another player taking over, also after a restart, when no session left it (Stint 0.2.0). After the
     * touch's session is claimed and before steps not yet begun begin.
     */
    default void resumed(final StepContext<S, T> ctx) {
    }

    /**
     * What other mods may read of a step in this state, as small named figures (Stint 0.23.0): which side a cut is on, how
     * much of a hinge is left. Read through {@link StepView#numbers()}, worked out when asked for. None by default.
     */
    default java.util.Map<String, Double> numbers(final S settings, final T state) {
        return java.util.Map.of();
    }

    /**
     * This step's state once its workpiece has been lifted off and put down {@code by} away (Stint 0.14.0): every place in the
     * world that the state holds, moved; the state itself when it holds none. Empty, as by default: it cannot go along, so a
     * piece is not lifted while such a step is begun and not yet resolved.
     */
    default Optional<T> moved(final S settings, final T state, final net.minecraft.core.Vec3i by) {
        return Optional.empty();
    }

    /**
     * How this type's acts are kept in a recording and played again (Stint 0.25.0). None by default: then no stint with an act of
     * it can be recorded. A type that gives one draws all its luck from {@link StepContext#random}, and what comes of the work
     * hangs on the target as it was, the acts and that luck alone.
     */
    default Optional<ActForm<S, A>> recorded() {
        return Optional.empty();
    }

    /**
     * Whether a recorded act can be done now (Stint 0.32.0), asked before a worker does it, each tick until the answer is no longer "not
     * yet". For work in which time decides: the act keeps the outcome it came to, such as the colour the metal had, and this says
     * whether the work is there now, will be, or is past it. Never by how long the player took. {@code ctx} changes nothing. Now, by default.
     */
    default Moment moment(final StepContext<S, T> ctx, final A act) {
        return Moment.NOW;
    }
}
