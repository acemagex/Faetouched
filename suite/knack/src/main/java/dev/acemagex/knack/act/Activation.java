package dev.acemagex.knack.act;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Charge;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.UnusedUseEvent;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.ActivationRequest;
import dev.acemagex.knack.api.ActivationResult;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.BreakSpeedQuery;
import dev.acemagex.knack.api.Carried;
import dev.acemagex.knack.api.CarrierKind;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackActivatedEvent;
import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackOnStack;
import dev.acemagex.knack.api.KnackRun;
import dev.acemagex.knack.api.KnackView;
import dev.acemagex.knack.api.Knacks;
import dev.acemagex.knack.api.RunningKind;
import dev.acemagex.knack.resolve.KnacksImpl;
import dev.acemagex.knack.run.KnackRunsImpl;
import dev.acemagex.knack.run.RunningImpl;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.slf4j.Logger;

/**
 * Activation from the unused right-click, the per-block cost and the break-speed composition (suite/knack/docs/behaviours.md).
 * Server side, but for {@link #compose}, which the client entry also calls for the local player.
 */
public final class Activation {

    /** The note Knack's client attaches to Heddle's unused right-click report. */
    public static final ResourceLocation NOTE = ResourceLocation.fromNamespaceAndPath("knack", "activate");
    private static final Logger LOG = LogUtils.getLogger();

    private final KnacksImpl knacks;
    private final RunningImpl running;
    private final CostsImpl costs;
    private final Function<ResourceLocation, Optional<BehaviourSpec>> specs;
    private final Predicate<ServerPlayer> real;

    public Activation(final KnacksImpl knacks, final RunningImpl running, final CostsImpl costs, final Function<ResourceLocation, Optional<BehaviourSpec>> specs,
            final Predicate<ServerPlayer> real) {
        this.knacks = knacks;
        this.running = running;
        this.costs = costs;
        this.specs = specs;
        this.real = real;
    }

    public void register(final IEventBus bus) {
        bus.addListener(UnusedUseEvent.class, this::onUnusedUse);
        bus.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, this::onBreak);
        bus.addListener(PlayerEvent.BreakSpeed.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && counts(real.test(p), p.gameMode.getGameModeForPlayer())) compose(knacks, running, p, e);
        });
    }

    /**
     * B-138: the knack a right-click that activated nothing should name. A knack this tool's active slot may carry is
     * running for the player while the tool does not carry it (a fresh tool, another knack, or its own tool gone), so the
     * click reaches nothing; the client then says so. The first such knack in the slot's order, or none.
     */
    public static Optional<ResourceLocation> runningElsewhere(final List<ResourceLocation> slotKnacks, final Optional<ResourceLocation> carried,
            final java.util.function.Predicate<ResourceLocation> runningAndActivated) {
        for (final ResourceLocation k : slotKnacks) {
            if (carried.isPresent() && carried.get().equals(k)) continue;
            if (runningAndActivated.test(k)) return Optional.of(k);
        }
        return Optional.empty();
    }

    /** The note for a click: the active slot and its knack, when that knack is activated at all. */
    public static OptionalLong note(final Knacks knacks, final Function<ResourceLocation, Optional<BehaviourSpec>> specs, final Player player) {
        final Optional<KnackOnStack> active = knacks.active(player.getItemInHand(InteractionHand.MAIN_HAND), player.level());
        if (active.isEmpty()) return OptionalLong.empty();
        final ActivationKind kind = specs.apply(active.get().knack().behaviourId()).map(BehaviourSpec::activation).orElse(ActivationKind.NONE);
        if (kind == ActivationKind.NONE) return OptionalLong.empty();
        return OptionalLong.of(noteFor(active.get().slot().id(), active.get().knack().id()));
    }

    /**
     * The note itself (since 0.3.0, on Heddle 0.9.0's notes of one long): the slot's hash in the high half and the
     * knack's in the low half, as the client saw them. The server works both out from the stack again; the note only lets
     * it check that the client agreed, and two choices clash only when both halves do. {@code String.hashCode} is fixed
     * by the Java specification, so client and server agree on it. Before 0.2.1 the note was two strings in a
     * {@code CompoundTag}, over Heddle's old size limit and left out of every report (B-129).
     */
    public static long noteFor(final String slot, final ResourceLocation knack) {
        return ((long) slot.hashCode() << 32) | (knack.toString().hashCode() & 0xFFFF_FFFFL);
    }

    /** Whether a note names the slot and knack the server found. */
    public static boolean agrees(final long note, final String slot, final ResourceLocation knack) {
        return note == noteFor(slot, knack);
    }

    /**
     * B-157, the author's answer of 2026-12-12: a fresh tool does not join a running mode, and a right-click with it ends
     * the mode. The mode a click from another tool may end: the held tool carries no active knack, or one never
     * activated (an activated one takes the click as its own); the note names a knack the tool's active slot may carry and
     * the tool does not; and that knack runs as a mode. Empty otherwise.
     */
    public static Optional<ResourceLocation> modeToEnd(final List<ResourceLocation> slotKnacks, final String slot, final Optional<ResourceLocation> carried,
            final boolean carriedActivated, final long note, final java.util.function.Predicate<ResourceLocation> runningMode) {
        if (carried.isPresent() && carriedActivated) return Optional.empty();
        for (final ResourceLocation k : slotKnacks) {
            if (carried.filter(k::equals).isPresent()) continue; // the tool carrying it ends it through its own activation
            if (agrees(note, slot, k) && runningMode.test(k)) return Optional.of(k);
        }
        return Optional.empty();
    }

    /**
     * B-157, the client's half: the running mode a right-click from a tool that carries no activated knack should end,
     * looked for before anything else, so a burst running beside the mode (Surge's knack:run takes no claim) never hides
     * it: the first knack in the slot's order that the tool does not carry and that runs as a mode, or none.
     */
    public static Optional<ResourceLocation> modeElsewhere(final List<ResourceLocation> slotKnacks, final Optional<ResourceLocation> carried,
            final java.util.function.Predicate<ResourceLocation> runningMode) {
        for (final ResourceLocation k : slotKnacks) {
            if (carried.filter(k::equals).isPresent()) continue;
            if (runningMode.test(k)) return Optional.of(k);
        }
        return Optional.empty();
    }

    private void endElsewhere(final UnusedUseEvent e, final ServerPlayer player, final ItemStack stack, final Optional<KnackOnStack> active, final long note) {
        final Optional<dev.acemagex.knack.api.SlotSpec> slot = knacks.toolTypeOf(stack, player.level()).flatMap(t -> t.activeSlot());
        if (slot.isEmpty()) return;
        final boolean activated = active.isPresent()
                && specs.apply(active.get().knack().behaviourId()).map(BehaviourSpec::activation).orElse(ActivationKind.NONE) != ActivationKind.NONE;
        final Optional<ResourceLocation> k = modeToEnd(slot.get().knacks(), slot.get().id(), active.map(a -> a.knack().id()), activated, note,
                id -> running.run(player, id).filter(r -> !r.paused()).isPresent() && knacks.knack(LogicalSide.SERVER, id)
                        .flatMap(d -> specs.apply(d.behaviourId())).map(s -> s.running() == RunningKind.MODE).orElse(false));
        if (k.isEmpty()) return;
        e.setHandled();
        // as a right-click on a tool carrying it would: ACTIVATED_AGAIN, its off sound, a word on the action bar
        new KnackRunsImpl(running, HeddleApi.activities(), player, k.get(), RunningKind.MODE).stop();
        knacks.knack(LogicalSide.SERVER, k.get()).ifPresent(d -> {
            knacks.playSound(player, d, "off");
            player.displayClientMessage(Component.translatable("knack.ended", d.name()), true);
        });
    }

    private void onUnusedUse(final UnusedUseEvent e) {
        if (e.isHandled()) return;
        final OptionalLong note = e.note(NOTE);
        if (note.isEmpty()) return;
        final ServerPlayer player = e.getPlayer();
        if (!counts(real.test(player), player.gameMode.getGameModeForPlayer())) return;
        final ItemStack stack = e.getMainHand();
        final Optional<KnackOnStack> active = knacks.active(stack, player.level());
        // the press is Knack's only if the server agrees on the slot and the knack (a stack change, a reload, a modified client)
        if (active.isEmpty() || !agrees(note.getAsLong(), active.get().slot().id(), active.get().knack().id())) {
            // B-157: or it names a running mode this tool's slot may carry while the tool does not carry it: the mode ends
            endElsewhere(e, player, stack, active, note.getAsLong());
            return;
        }
        // a knack that is never activated leaves the click to others (a note for it comes only from a modified client)
        if (specs.apply(active.get().knack().behaviourId()).map(BehaviourSpec::activation).orElse(ActivationKind.NONE) == ActivationKind.NONE) return;
        e.setHandled();
        activate(player, stack, active.get(), active.get().knack(), e);
    }

    private <S> void activate(final ServerPlayer player, final ItemStack stack, final KnackOnStack on, final KnackDefinition<S> knack, final UnusedUseEvent e) {
        final KnackContext<S> ctx = new KnackContext<>(player, LogicalSide.SERVER, knack,
                Optional.of(new Carried(CarrierKind.HELD, stack, on.toolType(), on.slot(), on.source())));
        final RunningKind kind = specs.apply(knack.behaviourId()).map(BehaviourSpec::running).orElse(RunningKind.PLAIN);
        final long clock = HeddleApi.activities().clock(player);
        if (running.run(player, knack.id()).isEmpty()) {
            final long until = running.cooldownUntil(player, knack.id());
            if (until > clock) {
                player.displayClientMessage(Component.translatable("knack.cooldown", knack.name(), (until - clock + 19) / 20), true);
                return;
            }
            if (costs.check(ctx, CostWhen.ACTIVATION, null) instanceof Charge.WouldBreak) {
                player.displayClientMessage(Component.translatable("knack.cost.would_break"), true);
                return;
            }
        }
        final ActivationResult result;
        try {
            result = knack.behaviour().activated(new ActivationRequest<>(player, ctx, e.getHit(), e.whileMining(), clock,
                    new KnackRunsImpl(running, HeddleApi.activities(), player, knack.id(), kind)));
        } catch (final RuntimeException ex) {
            LOG.error("Knack: {}'s behaviour {} threw in activated", knack.id(), knack.behaviourId(), ex);
            return;
        }
        switch (result) {
            case ActivationResult.Started s -> started(player, stack, on, ctx, s.run());
            case ActivationResult.Refused r -> player.displayClientMessage(r.reason(), true);
            case ActivationResult.Stopped st -> { }
            case ActivationResult.Ignored ig -> { }
        }
    }

    private <S> void started(final ServerPlayer player, final ItemStack stack, final KnackOnStack on, final KnackContext<S> ctx, final Optional<KnackRun> run) {
        // the cost after the act; if it would now break the tool (the act changed the stack), the act is undone
        if (costs.take(ctx, CostWhen.ACTIVATION, null) instanceof Charge.WouldBreak) {
            run.ifPresent(KnackRun::stop);
            return;
        }
        ctx.knack().onActivate().ifPresent(outcome -> {
            final ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
            final ItemStack copy = held.copy();
            final Outputs outputs = Outputs.ofItems(List.of(copy));
            try {
                outcome.apply(RuleContext.of(player.level()).actor(player).item(copy).build(), outputs);
            } catch (final RuntimeException ex) {
                LOG.error("Knack: {}'s on_activate threw", ctx.id(), ex);
                return;
            }
            final ItemStack out = outputs.items().get(0);
            if (!ItemStack.matches(held, out)) player.setItemInHand(InteractionHand.MAIN_HAND, out);
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new KnackActivatedEvent(player, ctx.knack(), stack, on.slot().id()));
    }

    /** Whether a player is real to Knack: a stand-in (a machine's FakePlayer) only under the test switch. */
    public static boolean real(final boolean testSwitch, final boolean standIn) {
        return testSwitch || !standIn;
    }

    /** Whether Knack acts for a player: a real one (never a stand-in, but under the test switch), in survival exactly. */
    public static boolean counts(final boolean real, final GameType mode) {
        return real && mode == GameType.SURVIVAL;
    }

    /** Whether the per-block listener takes a knack's cost: only a cost written "block". */
    public static boolean costedPerBlock(final KnackDefinition<?> knack) {
        return knack.cost(CostWhen.BLOCK).isPresent();
    }

    /** The per-block cost: a real survival player's every held knack costed "block", inside the break, before the game's wear. */
    private void onBreak(final BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !counts(real.test(p), p.gameMode.getGameModeForPlayer())) return;
        for (final KnackContext<?> k : knacks.held(p)) {
            if (costedPerBlock(k.knack())) costs.take(k, CostWhen.BLOCK, e.getPos());
        }
    }

    /**
     * Break speed, composed by Knack alone on both sides: each knack the held stack carries, in slot order, given the
     * speed the one before returned, with its view as this side holds it. Never 0, never cancelled.
     */
    public static void compose(final Knacks knacks, final RunningImpl running, final Player player, final PlayerEvent.BreakSpeed e) {
        final List<KnackContext<?>> held = knacks.held(player);
        if (held.isEmpty()) return;
        final float original = e.getOriginalSpeed();
        final java.util.List<java.util.function.UnaryOperator<Float>> answers = new java.util.ArrayList<>();
        for (final KnackContext<?> k : held) answers.add(s -> ask(k, running.view(player, k.id()), e, original, s));
        final float speed = fold(e.getNewSpeed(), answers);
        if (speed > 0 && Float.isFinite(speed)) e.setNewSpeed(speed);
    }

    /** A behaviour's answer, unless it is 0, negative or not finite (then the speed it was handed). */
    public static float kept(final float speed, final float answer) {
        return answer > 0 && Float.isFinite(answer) ? answer : speed;
    }

    private static final java.util.Set<ResourceLocation> COMPLAINED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static <S> float ask(final KnackContext<S> k, final KnackView view, final PlayerEvent.BreakSpeed e, final float original, final float speed) {
        final float answer;
        try {
            answer = k.knack().behaviour().breakSpeed(new BreakSpeedQuery<>(k, view, e.getState(), e.getPosition(), original, speed));
        } catch (final RuntimeException ex) {
            if (COMPLAINED.add(k.id())) LOG.error("Knack: {}'s behaviour {} threw in breakSpeed (logged once; its speed is left as it was)", k.id(), k.knack().behaviourId(), ex);
            return speed;
        }
        if (kept(speed, answer) == speed && answer != speed && COMPLAINED.add(k.id())) {
            LOG.warn("Knack: {}'s behaviour {} answered a break speed of {} (logged once; a speed is never 0, below 0 or not finite, so it was ignored)", k.id(), k.knack().behaviourId(), answer);
        }
        return kept(speed, answer);
    }

    /** Composes answers in slot order: each given the speed the one before returned, a nonsense answer ignored. */
    public static float fold(final float start, final java.util.List<java.util.function.UnaryOperator<Float>> answers) {
        float speed = start;
        for (final java.util.function.UnaryOperator<Float> a : answers) speed = kept(speed, a.apply(speed));
        return speed;
    }
}
