package dev.acemagex.heddle.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.RuleWords;
import dev.acemagex.heddle.api.Verdict;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * Heddle 0.5.0's own world types (suite/heddle/docs/rules-writing.md; the author's call, 2026-12-03): the quantities
 * {@code light}, {@code time_of_day}, {@code moon_phase} and {@code health}, and the condition {@code fluid_is}: what a
 * vanilla predicate cannot say (a number about the world, anything about a fluid). A missing field answers the stand-in
 * (0, or no) with no log, as a missing subject does.
 */
public final class WorldRules {

    private WorldRules() {
    }

    /** Registers the types into the lookup's Java source: the five above and, since 0.21.0, the condition {@code item_is}. */
    public static void register(final TypeLookup lookup) {
        // B-114, H8: light answers on a client only for sky and block; combined (the default) reads sky darkening,
        // which ClientLevel updates only at creation while ServerLevel updates it every tick.
        lookup.registerJava(RuleKind.QUANTITY, Builtins.id("light"), new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject s, final RuleReader r) {
                return light(s, r);
            }

            @Override
            public boolean answersOnClient(final JsonObject s) {
                return lightAnswersOnClient(s);
            }
        });
        lookup.registerJava(RuleKind.QUANTITY, Builtins.id("time_of_day"), Builtins.clientQuantity((s, r) -> DataResult.success(new Builtins.Rule.Num(s,
                ctx -> Math.floorMod(ctx.level().getDayTime(), 24000L)).says(() -> Builtins.say("heddle.quantity.time_of_day.says", "the time of day")).values(WorldRules::clock).span(WorldRules::daySpan))));
        lookup.registerJava(RuleKind.QUANTITY, Builtins.id("moon_phase"), Builtins.clientQuantity((s, r) -> DataResult.success(new Builtins.Rule.Num(s,
                ctx -> ctx.level().getMoonPhase()).says(() -> Builtins.say("heddle.quantity.moon_phase.says", "the moon")).values(WorldRules::moon).span(WorldRules::moonSpan))));
        lookup.registerJava(RuleKind.QUANTITY, Builtins.id("health"), Builtins.clientQuantity(WorldRules::health));
        lookup.registerJava(RuleKind.CONDITION, Builtins.id("fluid_is"), Builtins.clientCondition(WorldRules::fluidIs));
        lookup.registerJava(RuleKind.CONDITION, Builtins.id("item_is"), Builtins.stackCondition(WorldRules::itemIs));
    }

    private static boolean lightAnswersOnClient(final JsonObject s) {
        final String w = word(s, "kind");
        return "sky".equals(w) || "block".equals(w);
    }

    @Nullable
    private static String word(final JsonObject s, final String key) {
        final JsonElement e = s.get(key);
        return e instanceof JsonPrimitive p && p.isString() ? p.getAsString() : null;
    }

    // ---------- light ----------

    private enum LightKind { COMBINED, SKY, BLOCK }

    private static DataResult<Quantity> light(final JsonObject s, final RuleReader r) {
        LightKind kind = LightKind.COMBINED;
        if (s.has("kind")) {
            final String w = word(s, "kind");
            if ("combined".equals(w)) kind = LightKind.COMBINED;
            else if ("sky".equals(w)) kind = LightKind.SKY;
            else if ("block".equals(w)) kind = LightKind.BLOCK;
            else return DataResult.error(() -> "kind: combined, sky or block, not " + s.get("kind"));
        }
        final LightKind k = kind;
        return DataResult.success(new Builtins.Rule.Num(s, ctx -> {
            final Optional<BlockPos> pos = ctx.position();
            if (pos.isEmpty()) return 0.0;
            final Level level = ctx.level();
            final BlockPos p = pos.get();
            // isLoaded never loads the chunk: an unloaded place answers the stand-in
            if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) return 0.0;
            return switch (k) {
                case COMBINED -> level.getMaxLocalRawBrightness(p);
                case SKY -> level.getBrightness(LightLayer.SKY, p);
                case BLOCK -> level.getBrightness(LightLayer.BLOCK, p);
            };
        }).says(() -> switch (k) {
            case COMBINED -> Builtins.say("heddle.quantity.light.says", "the light");
            case SKY -> Builtins.say("heddle.quantity.light.says.sky", "the light from the sky");
            case BLOCK -> Builtins.say("heddle.quantity.light.says.block", "the light from blocks");
        }));
    }

    // ---------- health ----------

    private static DataResult<Quantity> health(final JsonObject s, final RuleReader r) {
        boolean share = true;
        if (s.has("of")) {
            final String w = word(s, "of");
            if ("share".equals(w)) share = true;
            else if ("points".equals(w)) share = false;
            else return DataResult.error(() -> "of: share or points, not " + s.get("of"));
        }
        final boolean asShare = share;
        return DataResult.success(new Builtins.Rule.Num(s, ctx -> {
            if (!(ctx.entity().orElse(null) instanceof LivingEntity living)) return 0.0;
            final double health = living.getHealth();
            if (!asShare) return health;
            final double max = living.getMaxHealth();
            return max > 0.0 ? Math.max(0.0, Math.min(1.0, health / max)) : 0.0;
        }).says(() -> Builtins.say("heddle.quantity.health.says", "health")).values(asShare ? RuleWords::percent : RuleWords::number));
    }

    // ---------- words (0.36.0) ----------

    /** A time of day as a clock shows it: day begins at 6:00, so 13000 is 19:00. */
    private static Component clock(final double ticks) {
        final long minutes = Math.floorMod(Math.round(ticks * 60.0 / 1000.0) + 360L, 1440L);
        return Component.literal(minutes / 60 + ":" + (minutes % 60 < 10 ? "0" : "") + minutes % 60);
    }

    private static Component moon(final double phase) {
        return switch ((int) phase == phase ? (int) phase : -1) {
            case 0 -> Builtins.say("heddle.moon.0", "full");
            case 1 -> Builtins.say("heddle.moon.1", "waning gibbous");
            case 2 -> Builtins.say("heddle.moon.2", "a waning half");
            case 3 -> Builtins.say("heddle.moon.3", "a waning crescent");
            case 4 -> Builtins.say("heddle.moon.4", "new");
            case 5 -> Builtins.say("heddle.moon.5", "a waxing crescent");
            case 6 -> Builtins.say("heddle.moon.6", "a waxing half");
            case 7 -> Builtins.say("heddle.moon.7", "waxing gibbous");
            default -> RuleWords.number(phase);
        };
    }

    /** The day runs from 6:00 round to 6:00, so "at least 19:00" would leave out the hours after midnight. */
    private static Component daySpan(final Component what, final Builtins.Op op, final double ticks) {
        // nearer to 6:00 than half a minute, both ends would read 6:00
        if (!(ticks > 9.0 && ticks < 23991.0)) return op.says(what, RuleWords.number(ticks));
        final boolean after = op == Builtins.Op.GE || op == Builtins.Op.GT;
        return Builtins.say("heddle.quantity.time_of_day.says.span", "%s is from %s to %s", what, clock(after ? ticks : 0.0), clock(after ? 0.0 : ticks));
    }

    /** The phases run from full (0) to waxing gibbous (7): a comparison names the first and the last that hold. */
    private static Component moonSpan(final Component what, final Builtins.Op op, final double phase) {
        final double first = Math.max(0.0, op == Builtins.Op.GE ? Math.ceil(phase) : op == Builtins.Op.GT ? Math.floor(phase) + 1.0 : 0.0);
        final double last = Math.min(7.0, op == Builtins.Op.LE ? Math.floor(phase) : op == Builtins.Op.LT ? Math.ceil(phase) - 1.0 : 7.0);
        if (first > last) return op.says(what, RuleWords.number(phase));
        if (first == last) return Builtins.Op.EQ.says(what, moon(first));
        return Builtins.say("heddle.quantity.moon_phase.says.span", "%s is anywhere from %s to %s", what, moon(first), moon(last));
    }

    /** The name of what a rule asks for: a tag by the name mods give it ({@code tag.item.c.ingots.iron}), else as written; an entry by its own. */
    private static Component name(final Named n, final String kind, final Function<ResourceLocation, Component> own) {
        if (n.tag()) return Builtins.say("tag." + kind + "." + n.id().getNamespace() + "." + n.id().getPath().replace('/', '.'), n.text());
        return own.apply(n.id());
    }

    // ---------- fluid_is ----------

    private static Component reason(final String key, final String fallback, final Object... args) {
        return Component.translatableWithFallback(key, fallback, args);
    }

    /** An entry of a registry as a rule names it: its ID, or a tag. */
    private record Named(String text, ResourceLocation id, boolean tag) {
    }

    /** The setting {@code key} (which is also the word for what it names): an ID the registry has, never {@code nothing}, or a tag. */
    private static <T> DataResult<Named> named(final JsonObject s, final RuleReader r, final String key, final String one,
            final ResourceKey<? extends Registry<T>> registry, final String nothing) {
        final JsonElement e = s.get(key);
        if (e == null) return DataResult.error(() -> key + ": missing (" + one + "'s ID, or #a tag)");
        if (!(e instanceof JsonPrimitive p) || !p.isString()) return DataResult.error(() -> key + ": " + one + "'s ID or #a tag, not " + e);
        final String text = p.getAsString();
        final boolean isTag = text.startsWith("#");
        final ResourceLocation id = ResourceLocation.tryParse(isTag ? text.substring(1) : text);
        if (id == null) return DataResult.error(() -> key + ": \"" + text + "\" is not a valid " + (isTag ? "tag" : key + " ID"));
        if (!isTag) {
            if (id.equals(ResourceLocation.withDefaultNamespace(nothing))) return DataResult.error(() -> key + ": " + id + " is no " + key);
            final HolderLookup.Provider registries = registriesOrNull(r);
            if (registries != null && registries.lookup(registry).map(l -> l.get(ResourceKey.create(registry, id)).isEmpty()).orElse(false)) {
                return DataResult.error(() -> key + ": no " + key + " " + id);
            }
        }
        return DataResult.success(new Named(text, id, isTag));
    }

    /**
     * {@code {"type": "item_is", "item": "minecraft:stick"}} or {@code "#a:tag"} (0.21.0): whether the context's stack is
     * that item or in that tag. It reads the stack alone, so a tool type may pick by it and keep the answer.
     */
    static DataResult<Condition> itemIs(final JsonObject s, final RuleReader r) {
        return named(s, r, "item", "an item", Registries.ITEM, "air").map(n -> {
            final TagKey<Item> tag = n.tag() ? TagKey.create(Registries.ITEM, n.id()) : null;
            return new Builtins.Rule.Cond(s, ctx -> {
                final ItemStack stack = ctx.item().orElse(null);
                if (stack == null || stack.isEmpty()) return Verdict.no(reason("heddle.condition.item_is.none", "No item here"));
                final boolean same = tag != null ? stack.is(tag) : n.id().equals(stack.getItem().builtInRegistryHolder().key().location());
                return same ? Verdict.yes() : Verdict.no(reason("heddle.condition.item_is", "%s is not %s", stack.getHoverName(), n.text()));
            }).says(() -> Builtins.say("heddle.condition.item_is.says", "the item is %s", name(n, "item", i -> BuiltInRegistries.ITEM.get(i).getDescription())));
        });
    }

    static DataResult<Condition> fluidIs(final JsonObject s, final RuleReader r) {
        final DataResult<Named> named = named(s, r, "fluid", "a fluid", Registries.FLUID, "empty");
        if (named.error().isPresent()) return DataResult.error(() -> named.error().get().message());
        final String text = named.getOrThrow().text();
        final boolean isTag = named.getOrThrow().tag();
        final ResourceLocation id = named.getOrThrow().id();
        long min = 0;
        long max = Long.MAX_VALUE;
        final JsonElement a = s.get("amount");
        if (a != null) {
            if (!a.isJsonObject()) return DataResult.error(() -> "amount: an object with min and/or max (mB), not " + a);
            final JsonObject o = a.getAsJsonObject();
            for (final String key : o.keySet()) {
                if (!key.equals("min") && !key.equals("max")) return DataResult.error(() -> "amount: only min and max, not " + key);
            }
            final DataResult<Long> lo = whole(o, "min", 0L);
            if (lo.error().isPresent()) return DataResult.error(() -> lo.error().get().message());
            final DataResult<Long> hi = whole(o, "max", Long.MAX_VALUE);
            if (hi.error().isPresent()) return DataResult.error(() -> hi.error().get().message());
            min = lo.getOrThrow();
            max = hi.getOrThrow();
            if (min > max) {
                final long mn = min;
                final long mx = max;
                return DataResult.error(() -> "amount: min " + mn + " is above max " + mx);
            }
        }
        final long lo = min;
        final long hi = max;
        final String range = (a == null ? "any amount" : (lo + " to " + (hi == Long.MAX_VALUE ? "any" : Long.toString(hi)) + " mB"));
        final TagKey<Fluid> tag = isTag ? TagKey.create(Registries.FLUID, id) : null;
        return DataResult.success(new Builtins.Rule.Cond(s, ctx -> {
            final FluidStack stack = ctx.fluid().orElse(null);
            if (stack == null || stack.isEmpty()) return Verdict.no(reason("heddle.condition.fluid_is.none", "No fluid here"));
            final boolean same = tag != null ? stack.is(tag) : id.equals(stack.getFluid().builtInRegistryHolder().key().location());
            if (!same) return Verdict.no(reason("heddle.condition.fluid_is", "%s is not %s", stack.getHoverName(), text));
            final long amount = stack.getAmount();
            if (amount < lo || amount > hi) return Verdict.no(reason("heddle.condition.fluid_is.amount", "%s mB is not within %s", Long.toString(amount), range));
            return Verdict.yes();
        }).says(() -> {
            final Component fluid = name(named.getOrThrow(), "fluid", i -> BuiltInRegistries.FLUID.get(i).getFluidType().getDescription());
            return a == null ? Builtins.say("heddle.condition.fluid_is.says", "the fluid is %s", fluid)
                    : Builtins.say("heddle.condition.fluid_is.says.amount", "the fluid is %s, %s", fluid, range);
        }));
    }

    private static DataResult<Long> whole(final JsonObject o, final String key, final long otherwise) {
        final JsonElement e = o.get(key);
        if (e == null) return DataResult.success(otherwise);
        if (e instanceof JsonPrimitive p && p.isNumber()) {
            final double d = p.getAsDouble();
            if (d >= 0 && d == Math.rint(d) && d <= Long.MAX_VALUE) return DataResult.success((long) d);
        }
        return DataResult.error(() -> "amount: " + key + ": a whole number of mB from 0, not " + e);
    }

    @Nullable
    private static HolderLookup.Provider registriesOrNull(final RuleReader r) {
        try {
            return r.registries();
        } catch (final IllegalStateException noRegistries) {
            return null;
        }
    }
}
