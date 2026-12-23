package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.function.Function;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * Where a mod registers everything it gives Heddle: rule types, mergers, sync channels and a medium engine. A mod-bus event,
 * posted once on the main thread during common setup, to each mod in turn with its container active.
 *
 * <pre>{@code
 * modBus.addListener(RegisterHeddleEvent.class, e ->
 *         e.condition(ResourceLocation.fromNamespaceAndPath("mymod", "roofed"), Roofed::parse));
 * }</pre>
 *
 * <p>A type's ID must be in the namespace of the mod registering it. A second registration of the same ID, of a
 * merger for the same component type, or of the same channel throws. After the event, everything registered in
 * Java is fixed.
 */
public class RegisterHeddleEvent extends Event implements IModBusEvent {

    private final Registrar registrar;

    /** Made by Heddle; the registrar is Heddle's own. */
    public RegisterHeddleEvent(final Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    public void condition(final ResourceLocation id, final ConditionType type) {
        registrar.condition(id, type);
    }

    public void quantity(final ResourceLocation id, final QuantityType type) {
        registrar.quantity(id, type);
    }

    public void outcome(final ResourceLocation id, final OutcomeType type) {
        registrar.outcome(id, type);
    }

    public <T> void merger(final DataComponentType<T> type, final Merger<T> merger) {
        registrar.merger(type, merger);
    }

    /**
     * A sync channel: its ID (in the registering mod's namespace), how its value is written, and the function
     * that makes the value from the running server at send time.
     */
    public <T> SyncChannel<T> syncChannel(final ResourceLocation id, final StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            final Function<MinecraftServer, T> serverValue) {
        return registrar.syncChannel(id, codec, serverValue);
    }

    /**
     * The Java medium engine ({@link MediumEngine}): its ID, in the registering mod's namespace. One engine answers at
     * a time, so a second registration, from any mod, throws; a Java engine answers instead of any script engine.
     */
    public void mediumEngine(final ResourceLocation id, final MediumEngine engine) {
        registrar.mediumEngine(id, engine);
    }

    /**
     * A touch guard (since 0.7.0): answers "may this action touch this block?" for the suite's own actions
     * ({@link PlayerActions}). Its ID is in the registering mod's namespace; a second guard under one ID throws. Guards are
     * asked in registration order.
     */
    public void touchGuard(final ResourceLocation id, final TouchGuard guard) {
        registrar.touchGuard(id, guard);
    }

    /**
     * A kind of activity (since 0.7.0): its ID in the registering mod's namespace, its rules, and the listener told what
     * the arbiter does to activities of the kind. A second kind under one ID throws.
     */
    public void activityKind(final ResourceLocation id, final ActivityRules rules, final ActivityListener listener) {
        registrar.activityKind(id, rules, listener);
    }

    /**
     * A timed input's server half (since 0.7.0): its ID in the registering mod's namespace, the kind passed to
     * {@link TimedInputs#start}. Its client half registers under the same ID in the client's own event. A second
     * handler under one ID throws.
     */
    public void timedInput(final ResourceLocation id, final TimedInputHandler handler) {
        registrar.timedInput(id, handler);
    }

    /**
     * A kind of target (since 0.9.0): its ID in the registering mod's namespace, read from a mod's target files through
     * {@link Targets#read}. A second kind under one ID throws. Heddle ships heddle:block, heddle:block_blob, heddle:zone and heddle:entity.
     */
    public void targetKind(final ResourceLocation id, final TargetKind kind) {
        registrar.targetKind(id, kind);
    }

    /**
     * A describer for one data component type (since 0.9.0): the lines another mod shows for its value, in a tooltip or a
     * Jade line, through {@link Describers}. From any mod, conventionally the mod that owns the type; a second describer
     * for one type throws.
     */
    public <T> void describer(final DataComponentType<T> type, final Describer<T> describer) {
        registrar.describer(type, describer);
    }

    /**
     * What a pick in the mod's scenes means (since 0.10.0): the server side of the scenes its client puts under the same
     * ID ({@code HeddleClientApi.scenes().put(id, scene)}). In the registering mod's namespace; a second handler under one
     * ID throws.
     */
    public void pickHandler(final ResourceLocation id, final PickHandler handler) {
        registrar.pickHandler(id, handler);
    }

    /**
     * A service that asks for chunk holds (since 0.22.0): its ID in the registering mod's namespace, one per kind of place
     * (a mod with a vat and a clam bed may use one or two), and the listener told when one of its holds changes on its own.
     * A second service under one ID throws. A saved hold of a service nobody registers is dropped.
     */
    public void chunkHolds(final ResourceLocation id, final HoldListener listener) {
        registrar.chunkHolds(id, listener);
    }

    /**
     * What is in the stacks of one item (since 0.24.0): the named stacks an assembled item is made of, which any mod reads
     * through {@link StackParts}. From any mod, conventionally the mod that owns the item; a second source for one item
     * throws.
     */
    public void parts(final Item item, final PartSource source) {
        registrar.parts(item, source);
    }

    /** What the event hands registrations to. Implemented by Heddle. */
    public interface Registrar {
        void condition(ResourceLocation id, ConditionType type);

        void quantity(ResourceLocation id, QuantityType type);

        void outcome(ResourceLocation id, OutcomeType type);

        <T> void merger(DataComponentType<T> type, Merger<T> merger);

        <T> SyncChannel<T> syncChannel(ResourceLocation id, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Function<MinecraftServer, T> serverValue);

        void mediumEngine(ResourceLocation id, MediumEngine engine);

        /** Since 0.7.0. */
        void touchGuard(ResourceLocation id, TouchGuard guard);

        /** Since 0.7.0. */
        void activityKind(ResourceLocation id, ActivityRules rules, ActivityListener listener);

        /** Since 0.7.0. */
        void timedInput(ResourceLocation id, TimedInputHandler handler);
        /** Since 0.9.0. */
        void targetKind(ResourceLocation id, TargetKind kind);
        /** Since 0.9.0. */
        <T> void describer(DataComponentType<T> type, Describer<T> describer);
        /** Since 0.10.0. */
        void pickHandler(ResourceLocation id, PickHandler handler);
        /** Since 0.22.0. */
        void chunkHolds(ResourceLocation id, HoldListener listener);
        /** Since 0.24.0. */
        void parts(Item item, PartSource source);
    }
}
