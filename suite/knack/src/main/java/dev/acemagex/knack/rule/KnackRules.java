package dev.acemagex.knack.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.knack.api.ChargeQuery;
import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackOnStack;
import dev.acemagex.knack.api.KnackSlots;
import dev.acemagex.knack.api.KnackSource;
import dev.acemagex.knack.api.SlotSpec;
import dev.acemagex.knack.api.ToolType;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Knack's Heddle rule types (api-sketch-0.1.md, section 7): the conditions {@code knack:has} (answers on a client) and
 * {@code knack:running}, the quantity {@code knack:charge}, and the outcomes {@code knack:grant}, {@code knack:remove}
 * and {@code knack:swap}, which end their actor's mode of a knack they take off a tool (R2). Settings are parsed by
 * static functions, so plain tests need no game; what they read and write at run time comes through {@link Host}.
 */
public final class KnackRules {

    public static final ResourceLocation HAS = ResourceLocation.fromNamespaceAndPath("knack", "has");
    public static final ResourceLocation RUNNING = ResourceLocation.fromNamespaceAndPath("knack", "running");
    public static final ResourceLocation CHARGE = ResourceLocation.fromNamespaceAndPath("knack", "charge");
    public static final ResourceLocation GRANT = ResourceLocation.fromNamespaceAndPath("knack", "grant");
    public static final ResourceLocation REMOVE = ResourceLocation.fromNamespaceAndPath("knack", "remove");
    public static final ResourceLocation SWAP = ResourceLocation.fromNamespaceAndPath("knack", "swap");

    /** What the rule types reach at run time: Knack's resolution, runs and component. */
    public interface Host {
        List<KnackOnStack> on(ItemStack stack, Level level);

        Optional<ToolType> toolTypeOf(ItemStack stack, Level level);

        KnackSlots slots(ItemStack stack);

        void setSlots(ItemStack stack, KnackSlots slots);

        Optional<KnackDefinition<?>> serverKnack(ResourceLocation id);

        Optional<KnackContext<?>> held(Player player, ResourceLocation knack);

        boolean runningUnpaused(ServerPlayer player, ResourceLocation knack);

        /** R2: ends the player's mode run of this knack, if one is current (STOPPED). */
        void endModeOf(ServerPlayer player, ResourceLocation knack);
    }

    private static final java.util.Set<ResourceLocation> CHARGE_COMPLAINED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private KnackRules() {
    }

    public static void register(final RegisterHeddleEvent e, final Host host) {
        e.condition(HAS, new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject settings, final RuleReader reader) {
                return Has.parse(settings).map(s -> new HasCondition(s, settings, host));
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }
        });
        e.condition(RUNNING, (ConditionType) (settings, reader) -> optionalKnack(settings, "knack:running").map(k -> new RunningCondition(k, settings, host)));
        e.quantity(CHARGE, (QuantityType) (settings, reader) -> optionalKnack(settings, "knack:charge").map(k -> new ChargeQuantity(k, settings, host)));
        e.outcome(GRANT, (OutcomeType) (settings, reader) -> Grant.parse(settings).map(s -> new GrantOutcome(s, settings, host)));
        e.outcome(REMOVE, (OutcomeType) (settings, reader) -> Remove.parse(settings).map(s -> new RemoveOutcome(s, settings, host)));
        e.outcome(SWAP, (OutcomeType) (settings, reader) -> Swap.parse(settings).map(s -> new SwapOutcome(s, settings, host)));
    }

    /** A knack's charge for a player (knack:charge, and the script binding's Knack.charge): 0 when it throws or is not finite. */
    public static double chargeOf(final KnackDefinition<?> knack, final ServerPlayer player, final Optional<KnackContext<?>> held) {
        return ChargeQuantity.charge(knack, player, held);
    }

    // ---------- settings ----------

    static DataResult<ResourceLocation> id(final JsonElement e, final String key) {
        final ResourceLocation id = e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? ResourceLocation.tryParse(e.getAsString()) : null;
        return id == null ? DataResult.error(() -> key + ": a knack ID, not " + e) : DataResult.success(id);
    }

    static DataResult<Void> keys(final JsonObject s, final String type, final Set<String> allowed) {
        for (final String k : s.keySet()) {
            if (!allowed.contains(k) && !RuleReader.reserved(k)) return DataResult.error(() -> type + ": unknown key \"" + k + "\" (" + String.join(", ", allowed.stream().sorted().toList()) + ")");
        }
        return DataResult.success(null);
    }

    static DataResult<Boolean> bool(final JsonObject s, final String key, final boolean dflt) {
        final JsonElement e = s.get(key);
        if (e == null) return DataResult.success(dflt);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) return DataResult.error(() -> key + ": true or false, not " + e);
        return DataResult.success(e.getAsBoolean());
    }

    static DataResult<Optional<String>> slotSetting(final JsonObject s, final boolean required) {
        final JsonElement e = s.get("slot");
        if (e == null) return required ? DataResult.error(() -> "slot: required (a slot ID)") : DataResult.success(Optional.empty());
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString() || !KnackSlots.SLOT_ID.matcher(e.getAsString()).matches()) {
            return DataResult.error(() -> "slot: 1 to 32 of a-z, 0-9 and _, not " + e);
        }
        return DataResult.success(Optional.of(e.getAsString()));
    }

    static DataResult<Optional<ResourceLocation>> optionalKnack(final JsonObject s, final String type) {
        final DataResult<Void> k = keys(s, type, Set.of("knack"));
        if (k.error().isPresent()) return DataResult.error(() -> k.error().get().message());
        if (!s.has("knack")) return DataResult.success(Optional.empty());
        return id(s.get("knack"), "knack").map(Optional::of);
    }

    /** knack:has's settings. */
    record Has(ResourceLocation knack, Optional<String> slot, Optional<KnackSource> source) {
        static DataResult<Has> parse(final JsonObject s) {
            final DataResult<Void> k = keys(s, "knack:has", Set.of("knack", "slot", "source"));
            if (k.error().isPresent()) return DataResult.error(() -> k.error().get().message());
            final DataResult<ResourceLocation> knack = id(s.get("knack"), "knack");
            if (knack.error().isPresent()) return DataResult.error(() -> knack.error().get().message());
            final DataResult<Optional<String>> slot = slotSetting(s, false);
            if (slot.error().isPresent()) return DataResult.error(() -> slot.error().get().message());
            Optional<KnackSource> source = Optional.empty();
            final JsonElement src = s.get("source");
            if (src != null) {
                final String t = src.isJsonPrimitive() ? src.getAsString() : "";
                switch (t) {
                    case "innate" -> source = Optional.of(KnackSource.INNATE);
                    case "conferred" -> source = Optional.of(KnackSource.CONFERRED);
                    case "derived" -> source = Optional.of(KnackSource.DERIVED);
                    default -> {
                        return DataResult.error(() -> "source: innate, conferred or derived, not " + src);
                    }
                }
            }
            return DataResult.success(new Has(knack.getOrThrow(), slot.getOrThrow(), source));
        }
    }

    /** knack:grant's settings. */
    record Grant(ResourceLocation knack, Optional<String> slot, boolean fixed, boolean replace) {
        static DataResult<Grant> parse(final JsonObject s) {
            final DataResult<Void> k = keys(s, "knack:grant", Set.of("knack", "slot", "fixed", "replace"));
            if (k.error().isPresent()) return DataResult.error(() -> k.error().get().message());
            final DataResult<ResourceLocation> knack = id(s.get("knack"), "knack");
            if (knack.error().isPresent()) return DataResult.error(() -> knack.error().get().message());
            final DataResult<Optional<String>> slot = slotSetting(s, false);
            if (slot.error().isPresent()) return DataResult.error(() -> slot.error().get().message());
            final DataResult<Boolean> fixed = bool(s, "fixed", false);
            if (fixed.error().isPresent()) return DataResult.error(() -> fixed.error().get().message());
            final DataResult<Boolean> replace = bool(s, "replace", false);
            if (replace.error().isPresent()) return DataResult.error(() -> replace.error().get().message());
            return DataResult.success(new Grant(knack.getOrThrow(), slot.getOrThrow(), fixed.getOrThrow(), replace.getOrThrow()));
        }
    }

    /** knack:remove's settings: a slot or a knack. */
    record Remove(Optional<String> slot, Optional<ResourceLocation> knack, boolean force) {
        static DataResult<Remove> parse(final JsonObject s) {
            final DataResult<Void> k = keys(s, "knack:remove", Set.of("slot", "knack", "force"));
            if (k.error().isPresent()) return DataResult.error(() -> k.error().get().message());
            if (s.has("slot") == s.has("knack")) return DataResult.error(() -> "knack:remove: name a \"slot\" or a \"knack\" (one of them)");
            final DataResult<Optional<String>> slot = slotSetting(s, false);
            if (slot.error().isPresent()) return DataResult.error(() -> slot.error().get().message());
            Optional<ResourceLocation> knack = Optional.empty();
            if (s.has("knack")) {
                final DataResult<ResourceLocation> id = id(s.get("knack"), "knack");
                if (id.error().isPresent()) return DataResult.error(() -> id.error().get().message());
                knack = Optional.of(id.getOrThrow());
            }
            final DataResult<Boolean> force = bool(s, "force", false);
            if (force.error().isPresent()) return DataResult.error(() -> force.error().get().message());
            return DataResult.success(new Remove(slot.getOrThrow(), knack, force.getOrThrow()));
        }
    }

    /** knack:swap's settings: a slot, and "next", "previous" or a knack ID. */
    record Swap(String slot, int step, Optional<ResourceLocation> to) {
        static DataResult<Swap> parse(final JsonObject s) {
            final DataResult<Void> k = keys(s, "knack:swap", Set.of("slot", "to"));
            if (k.error().isPresent()) return DataResult.error(() -> k.error().get().message());
            final DataResult<Optional<String>> slot = slotSetting(s, true);
            if (slot.error().isPresent()) return DataResult.error(() -> slot.error().get().message());
            final JsonElement to = s.get("to") == null ? new JsonPrimitive("next") : s.get("to");
            final String t = to.isJsonPrimitive() && to.getAsJsonPrimitive().isString() ? to.getAsString() : null;
            if (t == null) return DataResult.error(() -> "to: \"next\", \"previous\" or a knack ID, not " + to);
            if (t.equals("next")) return DataResult.success(new Swap(slot.getOrThrow().orElseThrow(), 1, Optional.empty()));
            if (t.equals("previous")) return DataResult.success(new Swap(slot.getOrThrow().orElseThrow(), -1, Optional.empty()));
            final ResourceLocation id = ResourceLocation.tryParse(t);
            if (id == null || !t.contains(":")) return DataResult.error(() -> "to: \"next\", \"previous\" or a knack ID, not " + to);
            return DataResult.success(new Swap(slot.getOrThrow().orElseThrow(), 0, Optional.of(id)));
        }

        /** The knack the slot moves to, cycling through its allowed list; an empty slot takes the first (or the named). */
        Optional<ResourceLocation> next(final List<ResourceLocation> allowed, final Optional<ResourceLocation> current) {
            if (allowed.isEmpty()) return Optional.empty();
            if (to.isPresent()) return allowed.contains(to.get()) ? to : Optional.empty();
            final int at = current.map(allowed::indexOf).orElse(-1);
            if (at < 0) return Optional.of(allowed.get(0));
            return Optional.of(allowed.get(Math.floorMod(at + step, allowed.size())));
        }
    }

    // ---------- the outcomes' decisions (pure: a stack's tool type and component in, the new component out) ----------

    /** knack:grant: the new value, or empty to leave the stack; a knack it replaces is added to takenOff (R2). */
    static Optional<KnackSlots> grant(final Grant s, final ToolType type, final KnackSlots before, final List<ResourceLocation> takenOff) {
        Optional<SlotSpec> slot = s.slot().flatMap(type::slot);
        if (s.slot().isEmpty()) slot = type.slots().stream().filter(x -> x.source() == KnackSource.CONFERRED && x.knacks().contains(s.knack())).findFirst();
        if (slot.isEmpty() || slot.get().source() != KnackSource.CONFERRED || !slot.get().knacks().contains(s.knack())) return Optional.empty();
        final Optional<KnackSlots.Conferred> held = before.get(slot.get().id());
        if (held.isPresent() && (held.get().fixed() || !s.replace())) return Optional.empty();
        if (held.isPresent() && !held.get().knack().equals(s.knack())) takenOff.add(held.get().knack());
        return Optional.of(before.with(slot.get().id(), new KnackSlots.Conferred(s.knack(), s.fixed())));
    }

    /** knack:remove: by slot, or by knack from every slot holding it; a fixed one only with force. */
    static Optional<KnackSlots> remove(final Remove s, final KnackSlots before, final List<ResourceLocation> takenOff) {
        KnackSlots after = before;
        for (final java.util.Map.Entry<String, KnackSlots.Conferred> e : before.slots().entrySet()) {
            final KnackSlots.Conferred held = e.getValue();
            final boolean named = s.slot().isPresent() ? s.slot().get().equals(e.getKey()) : held.knack().equals(s.knack().orElseThrow());
            if (!named || (held.fixed() && !s.force())) continue;
            if (!takenOff.contains(held.knack())) takenOff.add(held.knack());
            after = after.without(e.getKey());
        }
        return after.equals(before) ? Optional.empty() : Optional.of(after);
    }

    /** knack:swap: the slot's knack moved along its list; a fixed one left. */
    static Optional<KnackSlots> swap(final Swap s, final ToolType type, final KnackSlots before, final List<ResourceLocation> takenOff) {
        final Optional<SlotSpec> slot = type.slot(s.slot()).filter(x -> x.source() == KnackSource.CONFERRED);
        if (slot.isEmpty()) return Optional.empty();
        final Optional<KnackSlots.Conferred> held = before.get(s.slot());
        if (held.isPresent() && held.get().fixed()) return Optional.empty();
        final Optional<ResourceLocation> next = s.next(slot.get().knacks(), held.map(KnackSlots.Conferred::knack));
        if (next.isEmpty() || held.map(h -> h.knack().equals(next.get())).orElse(false)) return Optional.empty();
        held.ifPresent(h -> takenOff.add(h.knack()));
        return Optional.of(before.with(s.slot(), new KnackSlots.Conferred(next.get(), false)));
    }

    /** Of the knacks taken out of a slot, those the changed stack no longer carries in effect: their modes end. One that
     *  another slot carries yet goes on, and a stored one that is not in effect holds nothing. */
    static List<ResourceLocation> gone(final List<ResourceLocation> takenOff, final List<ResourceLocation> inEffect) {
        return takenOff.stream().filter(k -> !inEffect.contains(k)).toList();
    }

    // ---------- run time ----------

    /** The stack a rule asks about or changes: the context's item, else (with an actor) the actor's main hand. */
    static Optional<ItemStack> stack(final RuleContext ctx) {
        if (ctx.item().isPresent()) return ctx.item();
        return ctx.actor().map(p -> p.getItemInHand(InteractionHand.MAIN_HAND));
    }

    /** The knack a rule names, else the knack in the active slot of the context's item. */
    static Optional<ResourceLocation> knackOf(final Optional<ResourceLocation> named, final RuleContext ctx, final Host host) {
        if (named.isPresent()) return named;
        return stack(ctx).flatMap(s -> host.on(s, ctx.level()).stream().filter(k -> k.slot().kind() == dev.acemagex.knack.api.SlotKind.ACTIVE).findFirst())
                .map(k -> k.knack().id());
    }

    record HasCondition(Has s, JsonObject source, Host host) implements Condition {
        @Override
        public Verdict test(final RuleContext ctx) {
            final Optional<ItemStack> stack = stack(ctx);
            if (stack.isPresent() && !stack.get().isEmpty()) {
                for (final KnackOnStack k : host.on(stack.get(), ctx.level())) {
                    if (!k.knack().id().equals(s.knack())) continue;
                    if (s.slot().isPresent() && !k.slot().id().equals(s.slot().get())) continue;
                    if (s.source().isPresent() && k.source() != s.source().get()) continue;
                    return Verdict.yes();
                }
            }
            return Verdict.no(Component.translatable("knack.rule.lacks", s.knack().toString()));
        }

        @Override
        public boolean answersOnClient() {
            return true;
        }
    }

    record RunningCondition(Optional<ResourceLocation> knack, JsonObject source, Host host) implements Condition {
        @Override
        public Verdict test(final RuleContext ctx) {
            final Optional<ResourceLocation> id = knackOf(knack, ctx, host);
            final boolean yes = id.isPresent() && ctx.actor().orElse(null) instanceof ServerPlayer p && host.runningUnpaused(p, id.get());
            return yes ? Verdict.yes() : Verdict.no(Component.translatable("knack.rule.not_running", id.map(ResourceLocation::toString).orElse("?")));
        }
    }

    record ChargeQuantity(Optional<ResourceLocation> knack, JsonObject source, Host host) implements Quantity {
        @Override
        public double value(final RuleContext ctx) {
            final Optional<ResourceLocation> id = knackOf(knack, ctx, host);
            if (id.isEmpty() || !(ctx.actor().orElse(null) instanceof ServerPlayer p)) return 0;
            final Optional<KnackDefinition<?>> d = host.serverKnack(id.get());
            if (d.isEmpty()) return 0;
            return charge(d.get(), p, host.held(p, id.get()));
        }

        @SuppressWarnings("unchecked")
        private static <S> double charge(final KnackDefinition<S> d, final ServerPlayer p, final Optional<KnackContext<?>> held) {
            final KnackContext<S> ctx = held.map(c -> (KnackContext<S>) c).orElseGet(() -> new KnackContext<>(p, net.neoforged.fml.LogicalSide.SERVER, d, Optional.empty()));
            try {
                final double v = d.behaviour().charge(new ChargeQuery<>(p, ctx));
                return Double.isFinite(v) ? v : 0;
            } catch (final RuntimeException e) {
                if (CHARGE_COMPLAINED.add(d.id())) org.slf4j.LoggerFactory.getLogger(KnackRules.class).error("Knack: {}'s behaviour {} threw in charge (logged once; its charge reads 0)", d.id(), d.behaviourId(), e);
                return 0;
            }
        }
    }

    /** Applies a change to every non-empty item output that has a tool type, writing a changed copy back in place. */
    private interface StackChange {
        /** The new value, or empty to leave the stack. Also told the knacks taken off. */
        Optional<KnackSlots> change(ToolType type, KnackSlots before, List<ResourceLocation> takenOff);
    }

    private static void apply(final RuleContext ctx, final Outputs outputs, final Host host, final StackChange change) {
        final List<ItemStack> items = outputs.items();
        for (int i = 0; i < items.size(); i++) {
            final ItemStack stack = items.get(i);
            if (stack.isEmpty()) continue;
            final Optional<ToolType> type = host.toolTypeOf(stack, ctx.level());
            if (type.isEmpty()) continue;
            final List<ResourceLocation> takenOff = new java.util.ArrayList<>();
            final Optional<KnackSlots> next = change.change(type.get(), host.slots(stack), takenOff);
            if (next.isEmpty()) continue;
            final ItemStack copy = stack.copy();
            host.setSlots(copy, next.get());
            items.set(i, copy);
            // R2: the actor's mode of a knack taken off this stack ends
            if (!takenOff.isEmpty() && ctx.actor().orElse(null) instanceof ServerPlayer p) {
                for (final ResourceLocation k : gone(takenOff, host.on(copy, ctx.level()).stream().map(o -> o.knack().id()).toList())) host.endModeOf(p, k);
            }
        }
    }

    record GrantOutcome(Grant s, JsonObject source, Host host) implements Outcome {
        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            KnackRules.apply(ctx, outputs, host, (type, before, takenOff) -> grant(s, type, before, takenOff));
        }
    }

    record RemoveOutcome(Remove s, JsonObject source, Host host) implements Outcome {
        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            KnackRules.apply(ctx, outputs, host, (type, before, takenOff) -> remove(s, before, takenOff));
        }
    }

    record SwapOutcome(Swap s, JsonObject source, Host host) implements Outcome {
        @Override
        public void apply(final RuleContext ctx, final Outputs outputs) {
            KnackRules.apply(ctx, outputs, host, (type, before, takenOff) -> swap(s, type, before, takenOff));
        }
    }
}
