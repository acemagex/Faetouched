package dev.acemagex.haftandhelm.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The rule types a cause file may ask beside Heddle's own: the conditions {@code haftandhelm:block_is},
 * {@code haftandhelm:right_tool}, {@code haftandhelm:part_state} and {@code haftandhelm:wet}, and the quantity {@code haftandhelm:hardness}. All
 * answer on a client too.
 */
public final class HaftRules {

    public static final ResourceLocation BLOCK_IS = id("block_is");
    public static final ResourceLocation RIGHT_TOOL = id("right_tool");
    public static final ResourceLocation PART_STATE = id("part_state");
    public static final ResourceLocation WET = id("wet");
    public static final ResourceLocation HARDNESS = id("hardness");

    /** What {@code part_state} asks of the mod: a stack's tool file on this side, and its wear. */
    public interface Host {
        Optional<Tool> toolOf(ItemStack stack, Level level);

        Wear wearOf(ItemStack stack);
    }

    private HaftRules() {
    }

    public static void register(final RegisterHeddleEvent e, final Host host) {
        e.condition(BLOCK_IS, new Type(HaftRules::blockIs, false));
        e.condition(RIGHT_TOOL, new Type(HaftRules::rightTool, false));
        e.condition(PART_STATE, new Type(s -> partState(s, host), true));
        e.condition(WET, new Type(HaftRules::wet, false));
        e.quantity(HARDNESS, new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject settings, final RuleReader reader) {
                return hardness(settings);
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }
        });
    }

    /** A condition that answers on both sides. */
    private record Type(Function<JsonObject, DataResult<Condition>> read, boolean stackAlone) implements ConditionType {
        @Override
        public DataResult<Condition> parse(final JsonObject settings, final RuleReader reader) {
            return read.apply(settings);
        }

        @Override
        public boolean answersOnClient(final JsonObject settings) {
            return true;
        }

        @Override
        public boolean readsStackAlone(final JsonObject settings) {
            return stackAlone;
        }
    }

    // ---- block_is ----

    static DataResult<Condition> blockIs(final JsonObject s) {
        return keys(s, "block").flatMap(ok -> text(s, "block")).flatMap(text -> {
            final boolean tag = text.startsWith("#");
            final ResourceLocation id = ResourceLocation.tryParse(tag ? text.substring(1) : text);
            if (id == null) return DataResult.error(() -> "block: \"" + text + "\" is no block's ID and no #tag");
            final TagKey<Block> asTag = TagKey.create(Registries.BLOCK, id);
            final ResourceKey<Block> asBlock = ResourceKey.create(Registries.BLOCK, id);
            final Predicate<BlockState> is = tag ? b -> b.is(asTag) : b -> b.getBlockHolder().is(asBlock);
            return DataResult.success(new Rule(s, ctx -> ctx.block().filter(is).isPresent(), "block_is", text));
        });
    }

    // ---- right_tool ----

    static DataResult<Condition> rightTool(final JsonObject s) {
        return keys(s).map(ok -> new Rule(s, ctx -> ctx.item().isPresent() && ctx.block().isPresent()
                && HeddleApi.tools().correctFor(ctx.item().get(), ctx.block().get()), "right_tool"));
    }

    // ---- part_state ----

    static DataResult<Condition> partState(final JsonObject s, final Host host) {
        return keys(s, "part", "at_least").flatMap(ok -> text(s, "part")).flatMap(place -> text(s, "at_least").map(state ->
                new Rule(s, ctx -> ctx.item().filter(i -> reached(i, ctx.level(), place, state, host)).isPresent(), "part_state", place, state)));
    }

    private static boolean reached(final ItemStack stack, final Level level, final String place, final String state, final Host host) {
        final Tool tool = host.toolOf(stack, level).filter(t -> t.parts().containsKey(place)).orElse(null);
        if (tool == null) return false;
        final OptionalInt from = tool.parts().get(place).indexOf(state);
        return from.isPresent() && host.wearOf(stack).index(tool, place) >= from.getAsInt();
    }

    // ---- wet ----

    /** As the game has it for whoever the rule is about: in water, or where rain, and not only bad weather, falls on them. */
    static DataResult<Condition> wet(final JsonObject s) {
        return keys(s).map(ok -> new Rule(s, ctx -> ctx.entity().filter(Entity::isInWaterOrRain).isPresent(), "wet"));
    }

    // ---- hardness ----

    /** How hard the block is (stone 1.5, obsidian 50); 0 with no block, and for one that nothing breaks. */
    static DataResult<Quantity> hardness(final JsonObject s) {
        return keys(s).map(ok -> new Number(s, ctx -> ctx.block()
                .map(b -> (double) Math.max(0, b.getDestroySpeed(ctx.level(), ctx.position().orElse(BlockPos.ZERO)))).orElse(0.0)));
    }

    // ---- shared ----

    /** @param why the name of the refusal's words, {@code haftandhelm.reason.<why>}, which take what the rule named */
    private record Rule(JsonObject source, Predicate<RuleContext> passes, String why, Object... named) implements Condition {
        @Override
        public Verdict test(final RuleContext ctx) {
            return Verdict.of(passes.test(ctx), Component.translatable("haftandhelm.reason." + why, named));
        }

        @Override
        public boolean answersOnClient() {
            return true;
        }
    }

    private record Number(JsonObject source, ToDoubleFunction<RuleContext> read) implements Quantity {
        @Override
        public double value(final RuleContext ctx) {
            return read.applyAsDouble(ctx);
        }

        @Override
        public boolean answersOnClient() {
            return true;
        }
    }

    private static DataResult<Boolean> keys(final JsonObject s, final String... own) {
        for (final String k : s.keySet()) {
            if (!List.of(own).contains(k) && !RuleReader.reserved(k)) {
                return DataResult.error(() -> "unknown key \"" + k + "\"" + (own.length == 0 ? "; it takes no settings" : "; it takes " + String.join(", ", own)));
            }
        }
        return DataResult.success(true);
    }

    private static DataResult<String> text(final JsonObject s, final String key) {
        final JsonElement e = s.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString() || e.getAsString().isEmpty()) {
            return DataResult.error(() -> key + ": some text, not " + e);
        }
        return DataResult.success(e.getAsString());
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("haftandhelm", path);
    }
}
