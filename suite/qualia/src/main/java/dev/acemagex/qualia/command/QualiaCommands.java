package dev.acemagex.qualia.command;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import dev.acemagex.qualia.life.LifeReader;
import dev.acemagex.qualia.life.LifeRule;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.HeldPortion;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergeResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.SyncChannel;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.carry.CarryReader;
import dev.acemagex.qualia.carry.CarryRule;
import dev.acemagex.qualia.carry.Carrying;
import dev.acemagex.qualia.display.Tanks;
import dev.acemagex.qualia.quale.DefinitionsValue;
import dev.acemagex.qualia.quale.QualeLoader;
import dev.acemagex.qualia.quale.QualeReader;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.StackValues;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.CompoundTagArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.BlockPos;
import dev.acemagex.qualia.effect.EffectFile;
import dev.acemagex.qualia.effect.EffectLoader;
import dev.acemagex.qualia.effect.EffectPlan;
import dev.acemagex.qualia.effect.Effects;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;

/**
 * {@code /qualia ...}: operator level 2. Each answers in chat, logs {@code [qualia] <command> -> <answer>} and returns a
 * number a test reads through Brigadier (suite/qualia/docs/commands.md).
 *
 * <p>A carrier is {@code item <item> <count>} or {@code fluid <fluid> <amount> <values>}, where {@code <values>} is a
 * compound tag of written values ({@code {}} for a plain fluid).
 */
public final class QualiaCommands {

    private static final Logger LOG = LogUtils.getLogger();

    private final QualiaCore core;
    private final Supplier<SyncChannel<DefinitionsValue>> channel;

    public QualiaCommands(final QualiaCore core, final Supplier<SyncChannel<DefinitionsValue>> channel) {
        this.core = core;
        this.channel = channel;
    }

    public void register(final CommandDispatcher<CommandSourceStack> dispatcher, final CommandBuildContext build) {
        final var root = Commands.literal("qualia").requires(s -> s.hasPermission(2));
        root.then(Commands.literal("list").executes(this::list));
        root.then(Commands.literal("refused").executes(this::refused));
        root.then(Commands.literal("check").then(Commands.argument("name", ResourceLocationArgument.id())
                .then(Commands.argument("json", StringArgumentType.greedyString()).executes(this::check))));

        final var get = Commands.literal("get");
        carrier(get, "", build, Commands.argument("quale", ResourceLocationArgument.id()).executes(this::get).build());
        root.then(get);

        final var set = Commands.literal("set");
        carrier(set, "", build, Commands.argument("quale", ResourceLocationArgument.id())
                // 0.4.0: set ... <quale> from_number <n> (a literal wins over the value argument in Brigadier's parse)
                .then(Commands.literal("from_number").then(Commands.argument("number", DoubleArgumentType.doubleArg()).executes(this::setFromNumber)))
                .then(Commands.argument("value", StringArgumentType.string()).executes(c -> set(c, "replace"))
                        .then(Commands.argument("mode", StringArgumentType.word()).executes(c -> set(c, StringArgumentType.getString(c, "mode"))))).build());
        root.then(set);

        // 0.4.0: breeding and spawn rules, by hand and listed
        root.then(Commands.literal("breed").then(Commands.argument("parent_a", EntityArgument.entity()).then(Commands.argument("parent_b", EntityArgument.entity())
                .then(Commands.argument("child", EntityArgument.entity()).executes(c -> breed(c, false))
                        .then(Commands.literal("seed").then(Commands.argument("seed", LongArgumentType.longArg()).executes(c -> breed(c, true))))))));
        final var spawnedType = Commands.argument("type", StringArgumentType.word()).executes(c -> spawned(c, true, false))
                .then(Commands.literal("seed").then(Commands.argument("seed", LongArgumentType.longArg()).executes(c -> spawned(c, true, true))));
        root.then(Commands.literal("spawned").then(Commands.argument("entity", EntityArgument.entity()).executes(c -> spawned(c, false, false))
                .then(Commands.literal("type").then(spawnedType))
                .then(Commands.literal("seed").then(Commands.argument("seed", LongArgumentType.longArg()).executes(c -> spawned(c, false, true))))));
        for (final LifeRule.Kind kind : LifeRule.Kind.values()) {
            final String word = kind == LifeRule.Kind.BREEDING ? "breeding" : "spawn";
            root.then(Commands.literal(word)
                    .then(Commands.literal("list").executes(c -> lifeList(c, kind)))
                    .then(Commands.literal("refused").executes(c -> lifeRefused(c, kind)))
                    .then(Commands.literal("check").then(Commands.argument("name", ResourceLocationArgument.id())
                            .then(Commands.argument("json", StringArgumentType.greedyString()).executes(c -> lifeCheck(c, kind))))));
        }

        // effect files (0.5.0): the files, and what Qualia holds on an entity
        root.then(Commands.literal("effect")
                .then(Commands.literal("list").executes(this::effectList))
                .then(Commands.literal("refused").executes(this::effectRefused))
                .then(Commands.literal("check").then(Commands.argument("name", ResourceLocationArgument.id())
                        .then(Commands.argument("json", StringArgumentType.greedyString()).executes(this::effectCheck)))));
        final var effects = Commands.literal("effects");
        effects.then(Commands.literal("refresh").then(Commands.argument("targets", EntityArgument.entities()).executes(this::effectsRefresh)));
        effects.then(Commands.literal("reload").executes(this::effectsReload));
        final var held = Commands.argument("target", EntityArgument.entity()).executes(c -> effectsHeld(c, ""));
        for (final String part : List.of("modifiers", "effects", "particles")) held.then(Commands.literal(part).executes(c -> effectsHeld(c, part)));
        effects.then(held);
        root.then(effects);

        final var test = Commands.literal("probe");
        final var testQuale = Commands.argument("quale", ResourceLocationArgument.id())
                .then(Commands.argument("test", StringArgumentType.word()).then(Commands.argument("value", StringArgumentType.string()).executes(this::test)));
        carrier(test, "", build, testQuale.build());
        root.then(test);

        final var merge = Commands.literal("merge");
        final CommandNode<CommandSourceStack> afterB = Commands.literal("read").then(Commands.argument("quale", ResourceLocationArgument.id()).executes(c -> merge(c, true))).build();
        // merge <a> <b> [read <quale>]: the second carrier's last argument both runs and takes "read"
        carrierEnd(merge, build, afterB);
        root.then(merge);

        final var rule = Commands.literal("rule");
        for (final String kind : List.of("quantity", "condition")) {
            final var k = Commands.literal(kind);
            final CommandNode<CommandSourceStack> json = Commands.argument("json", StringArgumentType.greedyString()).executes(c -> rule(c, kind, false)).build();
            final CommandNode<CommandSourceStack> score = Commands.literal("score").then(Commands.argument("score", DoubleArgumentType.doubleArg(0, 1))
                    .then(Commands.argument("json", StringArgumentType.greedyString()).executes(c -> rule(c, kind, true)))).build();
            carrier(k, "", build, json, score);
            rule.then(k);
        }
        final var outcome = Commands.literal("outcome");
        final CommandNode<CommandSourceStack> readJson = Commands.literal("read").then(Commands.argument("quale", ResourceLocationArgument.id())
                .then(Commands.argument("json", StringArgumentType.greedyString()).executes(c -> rule(c, "outcome", false)))).build();
        final CommandNode<CommandSourceStack> scoreRead = Commands.literal("score").then(Commands.argument("score", DoubleArgumentType.doubleArg(0, 1))
                .then(Commands.literal("read").then(Commands.argument("quale", ResourceLocationArgument.id())
                        .then(Commands.argument("json", StringArgumentType.greedyString()).executes(c -> rule(c, "outcome", true)))))).build();
        carrier(outcome, "", build, readJson, scoreRead);
        rule.then(outcome);
        root.then(rule);

        root.then(Commands.literal("sync").executes(this::sync).then(Commands.literal("client").executes(this::syncClient)));

        // carry rules: list, refused, check, and run (which posts a made notice)
        final var carry = Commands.literal("carry");
        carry.then(Commands.literal("list").executes(this::carryList));
        carry.then(Commands.literal("refused").executes(this::carryRefused));
        carry.then(Commands.literal("check").then(Commands.argument("name", ResourceLocationArgument.id())
                .then(Commands.argument("json", StringArgumentType.greedyString()).executes(this::carryCheck))));
        final var to = Commands.literal("to");
        carrier(to, "out_", build, Commands.literal("read").then(Commands.argument("quale", ResourceLocationArgument.id()).executes(this::carryRun)).build());
        final var target = Commands.argument("target", ResourceLocationArgument.id());
        carrier(target, "in_", build, to.build());
        carry.then(Commands.literal("run").then(target));
        // 0.8.0: how many carry files the qualia:carry_files channel would send now
        carry.then(Commands.literal("channel").executes(this::carryChannel));
        root.then(carry);

        // 0.8.0: a recipe ingredient given as text, tested on an item, each requirement's verdict named
        root.then(Commands.literal("ingredient").then(Commands.literal("check").then(Commands.argument("item", ItemArgument.item(build))
                .then(Commands.argument("json", StringArgumentType.greedyString()).executes(this::ingredientCheck)))));
        // 0.8.1: the recipe index the recipe viewer builds, on this server's recipes, or on copies passed through the
        // network codec as a client receives them ("network")
        root.then(Commands.literal("recipe")
                .then(Commands.literal("index").executes(c -> recipeIndex(c, false)).then(Commands.literal("network").executes(c -> recipeIndex(c, true))))
                .then(Commands.literal("demands").then(Commands.argument("recipe", ResourceLocationArgument.id()).executes(c -> recipeDemands(c, false))
                        .then(Commands.literal("network").executes(c -> recipeDemands(c, true))))));

        // the formatter's lines: for a carrier, or for a block's tanks (what Qualia's Jade lines draw)
        final var lines = Commands.literal("lines");
        lines.then(Commands.literal("item").then(Commands.argument("item", ItemArgument.item(build))
                .then(Commands.argument("count", IntegerArgumentType.integer(1)).executes(this::lines))));
        lines.then(Commands.literal("fluid").then(Commands.argument("fluid", ResourceLocationArgument.id())
                .then(Commands.argument("amount", IntegerArgumentType.integer(1)).then(Commands.argument("values", CompoundTagArgument.compoundTag()).executes(this::lines)))));
        lines.then(Commands.literal("block").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(this::linesBlock)));
        lines.then(Commands.literal("entity").then(Commands.argument("entity", EntityArgument.entity()).executes(this::lines)));
        root.then(lines);
        dispatcher.register(root);
    }

    // ---- carriers in the command tree

    /** Adds {@code item <item> <count>} and {@code fluid <fluid> <amount> <values>} under parent, each ending in next. */
    @SafeVarargs
    private static void carrier(final ArgumentBuilder<CommandSourceStack, ?> parent, final String p, final CommandBuildContext build, final CommandNode<CommandSourceStack>... next) {
        final var count = Commands.argument(p + "count", IntegerArgumentType.integer(1));
        final var values = Commands.argument(p + "values", CompoundTagArgument.compoundTag());
        for (final CommandNode<CommandSourceStack> n : next) {
            count.then(n);
            values.then(n);
        }
        parent.then(Commands.literal("item").then(Commands.argument(p + "item", ItemArgument.item(build)).then(count)));
        parent.then(Commands.literal("fluid").then(Commands.argument(p + "fluid", ResourceLocationArgument.id())
                .then(Commands.argument(p + "amount", IntegerArgumentType.integer(1)).then(values))));
        // 0.4.0: an entity, by vanilla's single-entity argument (a selector, a name or a UUID)
        final var entity = Commands.argument(p + "entity", EntityArgument.entity());
        for (final CommandNode<CommandSourceStack> n : next) entity.then(n);
        parent.then(Commands.literal("entity").then(entity));
    }

    /** merge's two carriers: the second one's last argument runs the merge, and also takes {@code read <quale>}. */
    private void carrierEnd(final ArgumentBuilder<CommandSourceStack, ?> parent, final CommandBuildContext build, final CommandNode<CommandSourceStack> read) {
        final var bCount = Commands.argument("b_count", IntegerArgumentType.integer(1)).executes(c -> merge(c, false)).then(read);
        final var bValues = Commands.argument("b_values", CompoundTagArgument.compoundTag()).executes(c -> merge(c, false)).then(read);
        final CommandNode<CommandSourceStack> bItem = Commands.literal("item").then(Commands.argument("b_item", ItemArgument.item(build)).then(bCount)).build();
        final CommandNode<CommandSourceStack> bFluid = Commands.literal("fluid").then(Commands.argument("b_fluid", ResourceLocationArgument.id())
                .then(Commands.argument("b_amount", IntegerArgumentType.integer(1)).then(bValues))).build();
        carrier(parent, "a_", build, bItem, bFluid);
    }

    /** The carrier the command named: a stack, built (a fluid's values written through Qualia), or an entity. */
    private Object stack(final CommandContext<CommandSourceStack> c, final String p) throws CommandSyntaxException {
        try {
            return ItemArgument.getItem(c, p + "item").createItemStack(IntegerArgumentType.getInteger(c, p + "count"), true);
        } catch (final IllegalArgumentException notItem) {
            // a fluid or an entity
        }
        try {
            return EntityArgument.getEntity(c, p + "entity");
        } catch (final IllegalArgumentException notEntity) {
            // a fluid
        }
        final ResourceLocation id = ResourceLocationArgument.getId(c, p + "fluid");
        final Fluid fluid = BuiltInRegistries.FLUID.getOptional(id).orElse(Fluids.EMPTY);
        if (fluid == Fluids.EMPTY) throw new IllegalStateException("no fluid " + id);
        final FluidStack stack = new FluidStack(fluid, IntegerArgumentType.getInteger(c, p + "amount"));
        final CompoundTag values = CompoundTagArgument.getCompoundTag(c, p + "values");
        for (final String key : values.getAllKeys()) {
            final ResourceLocation q = ResourceLocation.tryParse(key);
            if (q == null) throw new IllegalStateException("not a quale ID: " + key);
            final JsonElement written = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, values.get(key));
            final DataResult<?> r = core.setWritten(stack, Carrier.FLUID, q, written);
            if (r.error().isPresent()) throw new IllegalStateException(r.error().get().message());
        }
        return stack;
    }

    private static Carrier kind(final Object stack) {
        return StackValues.carrierOf(stack).orElseThrow();
    }

    // ---- the commands

    private int list(final CommandContext<CommandSourceStack> c) {
        final QualeSet set = core.definitions().server();
        final StringBuilder b = new StringBuilder();
        for (final Quale q : set.all()) {
            if (!b.isEmpty()) b.append("; ");
            b.append(q.id()).append(' ').append(q.shape().type()).append(" default ").append(q.shape().written(q.defaultValue()))
                    .append(" on ").append(q.carriers().stream().map(Carrier::id).sorted().toList())
                    .append(q.combine().map(x -> " combine " + x.rule() + (x.hasShare() ? " min_share " + x.minShare() : "")).orElse(""));
        }
        return answer(c.getSource(), "list", set.size() + " declared" + (b.isEmpty() ? "" : ": " + b), set.size());
    }

    private int refused(final CommandContext<CommandSourceStack> c) {
        final Map<ResourceLocation, String> r = core.definitions().refused();
        return answer(c.getSource(), "refused", r.size() + " refused" + (r.isEmpty() ? "" : ": " + String.join(" | ", r.values())), r.size());
    }

    private int check(final CommandContext<CommandSourceStack> c) {
        final ResourceLocation name = ResourceLocationArgument.getId(c, "name");
        final String text = StringArgumentType.getString(c, "json");
        final JsonElement json;
        try {
            json = JsonParser.parseString(text);
        } catch (final RuntimeException e) {
            return answer(c.getSource(), "check " + name, "refused: " + name + ": not JSON: " + e.getMessage(), 0);
        }
        final DataResult<Quale> r = core.definitions().reader().read(name, QualeReader.fileOf(name), json);
        if (r.error().isPresent()) return answer(c.getSource(), "check " + name, "refused: " + r.error().get().message(), 0);
        return answer(c.getSource(), "check " + name, "accepted (nothing declared)", 1);
    }

    private Optional<Quale> declared(final CommandContext<CommandSourceStack> c, final String command, final ResourceLocation id) {
        final Optional<Quale> q = core.definitions().server().get(id);
        if (q.isEmpty()) answer(c.getSource(), command, "error: no quale " + id + " is declared", 0);
        return q;
    }

    private int get(final CommandContext<CommandSourceStack> c) {
        final String command = "get";
        try {
            final Object stack = stack(c, "");
            final ResourceLocation id = ResourceLocationArgument.getId(c, "quale");
            final Optional<Quale> q = declared(c, command, id);
            if (q.isEmpty()) return -1;
            final int v = core.read(stack, q.get());
            final boolean stored = core.isStored(stack, q.get());
            return answer(c.getSource(), command + " " + id, q.get().shape().read(v) + " (" + q.get().shape().written(v) + "), " + (stored ? "stored" : "default") + ", stored number " + v, v);
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), command, "error: " + e.getMessage(), -1);
        }
    }

    private int set(final CommandContext<CommandSourceStack> c, final String mode) {
        final String command = "set";
        try {
            final Object stack = stack(c, "");
            final ResourceLocation id = ResourceLocationArgument.getId(c, "quale");
            final DataResult<?> r = core.write(stack, kind(stack), id, mode, written(StringArgumentType.getString(c, "value")));
            if (r.error().isPresent()) return answer(c.getSource(), command + " " + id, "refused: " + r.error().get().message(), -1);
            final QualiaValues v = core.valuesOf(stack);
            return answer(c.getSource(), command + " " + id, describe(stack), v == null ? 0 : v.map().size());
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), command, "error: " + e.getMessage(), -1);
        }
    }

    /** {@code set <carrier> <quale> from_number <n>}: returns the quale's stored number afterwards; -1 refused. */
    private int setFromNumber(final CommandContext<CommandSourceStack> c) {
        final String command = "set from_number";
        try {
            final Object stack = stack(c, "");
            final ResourceLocation id = ResourceLocationArgument.getId(c, "quale");
            final double n = DoubleArgumentType.getDouble(c, "number");
            final DataResult<?> r = core.setFromNumber(stack, kind(stack), id, n);
            if (r.error().isPresent()) return answer(c.getSource(), command + " " + id, "refused: " + r.error().get().message(), -1);
            final Optional<Quale> q = declared(c, command, id);
            if (q.isEmpty()) return -1;
            final int v = core.read(stack, q.get());
            return answer(c.getSource(), command + " " + id, describe(stack) + "; stored number " + v, v);
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), command, "error: " + e.getMessage(), -1);
        }
    }

    private int breed(final CommandContext<CommandSourceStack> c, final boolean seeded) {
        final String command = "breed";
        try {
            final CommandSourceStack src = c.getSource();
            final Entity a = EntityArgument.getEntity(c, "parent_a");
            final Entity b = EntityArgument.getEntity(c, "parent_b");
            final Entity child = EntityArgument.getEntity(c, "child");
            final ServerLevel level = (ServerLevel) child.level();
            final RuleContext base = seeded ? RuleContext.of(level).seed(LongArgumentType.getLong(c, "seed")).build() : null;
            final int ran = core.breed(level, a, b, child, src.getPlayer(), base);
            return answer(src, command, ran + " entries and outcomes ran; child " + describe(child), ran);
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), command, "error: " + e.getMessage(), -1);
        }
    }

    private int spawned(final CommandContext<CommandSourceStack> c, final boolean typed, final boolean seeded) {
        final String command = "spawned";
        try {
            final CommandSourceStack src = c.getSource();
            final Entity e = EntityArgument.getEntity(c, "entity");
            final String type = typed ? StringArgumentType.getString(c, "type") : "command";
            if (!LifeReader.SPAWN_TYPES.contains(type)) return answer(src, command, "error: no spawn type " + type, -1);
            final ServerLevel level = (ServerLevel) e.level();
            final RuleContext base = seeded ? RuleContext.of(level).seed(LongArgumentType.getLong(c, "seed")).build() : null;
            final int ran = core.spawned(level, e, type, src.getPlayer(), base);
            return answer(src, command + " " + type, ran + " outcomes ran; " + describe(e), ran);
        } catch (final CommandSyntaxException | RuntimeException ex) {
            return answer(c.getSource(), command, "error: " + ex.getMessage(), -1);
        }
    }

    private int lifeList(final CommandContext<CommandSourceStack> c, final LifeRule.Kind kind) {
        final List<LifeRule> rules = core.life().rules().all(kind);
        final String word = kind == LifeRule.Kind.BREEDING ? "breeding" : "spawn";
        final StringBuilder b = new StringBuilder();
        for (final LifeRule r : rules) {
            if (!b.isEmpty()) b.append("; ");
            b.append(r.id()).append(" for ").append(r.types()).append(r.tags().isEmpty() ? "" : " #" + r.tags());
            if (!r.spawnTypes().isEmpty()) b.append(" on ").append(r.spawnTypes());
            if (!r.entries().isEmpty()) b.append(": ").append(r.entries().size()).append(" entries");
            if (r.outcome().isPresent()) b.append(", an outcome");
        }
        return answer(c.getSource(), word + " list", rules.size() + " " + word + " rule(s)" + (b.isEmpty() ? "" : ": " + b), rules.size());
    }

    private int lifeRefused(final CommandContext<CommandSourceStack> c, final LifeRule.Kind kind) {
        final Map<ResourceLocation, String> r = core.life().rules().refused(kind);
        final String word = kind == LifeRule.Kind.BREEDING ? "breeding" : "spawn";
        return answer(c.getSource(), word + " refused", r.size() + " refused" + (r.isEmpty() ? "" : ": " + String.join(" | ", r.values())), r.size());
    }

    private int lifeCheck(final CommandContext<CommandSourceStack> c, final LifeRule.Kind kind) {
        final ResourceLocation name = ResourceLocationArgument.getId(c, "name");
        final String command = (kind == LifeRule.Kind.BREEDING ? "breeding" : "spawn") + " check " + name;
        final JsonElement json;
        try {
            json = JsonParser.parseString(StringArgumentType.getString(c, "json"));
        } catch (final RuntimeException e) {
            return answer(c.getSource(), command, "refused: " + name + ": not JSON: " + e.getMessage(), 0);
        }
        final RuleReader reader = HeddleApi.rules(c.getSource().getServer().registryAccess());
        final DataResult<LifeRule> r = new LifeReader(core.definitions().server().lookup(), BuiltInRegistries.ENTITY_TYPE::containsKey, reader::outcome, reader::quantity)
                .read(kind, name, LifeReader.fileOf(kind, name), json);
        if (r.error().isPresent()) return answer(c.getSource(), command, "refused: " + r.error().get().message(), 0);
        return answer(c.getSource(), command, "accepted (nothing loaded)", 1);
    }

    // ---- effect files (0.5.0)

    private int effectList(final CommandContext<CommandSourceStack> c) {
        final List<EffectFile> files = core.effects().server().loaded().files();
        final StringBuilder b = new StringBuilder();
        for (final EffectFile f : files) {
            if (!b.isEmpty()) b.append("; ");
            b.append(f.id()).append(" (").append(f.quale()).append(") on ").append(f.onItems() ? "items " : "entities ").append(f.types())
                    .append(f.tags().isEmpty() ? "" : " #" + f.tags()).append(f.slots().map(s -> " in " + s.getSerializedName()).orElse(""))
                    .append(": ").append(f.attributes().size()).append(" attribute(s), ").append(f.effects().size()).append(" effect(s), ")
                    .append(f.particles().size()).append(" particle(s)");
            final String formula = EffectPlan.clientFormulaSummary(f);
            if (!formula.isEmpty()) b.append(" [").append(formula).append(']');
        }
        return answer(c.getSource(), "effect list", files.size() + " effect file(s)" + (b.isEmpty() ? "" : ": " + b), files.size());
    }

    private int effectRefused(final CommandContext<CommandSourceStack> c) {
        final Map<ResourceLocation, String> r = core.effects().server().loaded().refused();
        return answer(c.getSource(), "effect refused", r.size() + " refused" + (r.isEmpty() ? "" : ": " + String.join(" | ", new java.util.TreeMap<>(r).values())), r.size());
    }

    private int effectCheck(final CommandContext<CommandSourceStack> c) {
        final ResourceLocation name = ResourceLocationArgument.getId(c, "name");
        final String command = "effect check " + name;
        final JsonElement json;
        try {
            json = JsonParser.parseString(StringArgumentType.getString(c, "json"));
        } catch (final RuntimeException e) {
            return answer(c.getSource(), command, "refused: " + name + ": not JSON: " + e.getMessage(), 0);
        }
        final RuleReader reader = HeddleApi.rules(c.getSource().getServer().registryAccess());
        final DataResult<EffectFile> r = EffectLoader.check(core.definitions(), reader, name, json);
        if (r.error().isPresent()) return answer(c.getSource(), command, "refused: " + r.error().get().message(), 0);
        final String formula = EffectPlan.clientFormulaSummary(r.getOrThrow());
        return answer(c.getSource(), command, "accepted (nothing loaded)" + (formula.isEmpty() ? "" : "; " + formula), 1);
    }

    private int effectsRefresh(final CommandContext<CommandSourceStack> c) {
        try {
            int n = 0;
            for (final Entity e : EntityArgument.getEntities(c, "targets")) n += core.effects().refresh(e);
            return answer(c.getSource(), "effects refresh", n + " change(s)", n);
        } catch (final CommandSyntaxException e) {
            return answer(c.getSource(), "effects refresh", "error: " + e.getMessage(), 0);
        }
    }

    private int effectsReload(final CommandContext<CommandSourceStack> c) {
        final int n = core.effects().reloadPass(c.getSource().getServer());
        return answer(c.getSource(), "effects reload", "the reload pass ran over " + n + " living entit" + (n == 1 ? "y" : "ies"), n);
    }

    private int effectsHeld(final CommandContext<CommandSourceStack> c, final String part) {
        try {
            final Entity e = EntityArgument.getEntity(c, "target");
            final Effects.Held h = core.effects().held(e);
            final int n = switch (part) {
                case "modifiers" -> h.modifiers();
                case "effects" -> h.effects();
                case "particles" -> h.particles();
                default -> h.modifiers() + h.effects() + h.particles();
            };
            return answer(c.getSource(), "effects " + e.getStringUUID() + (part.isEmpty() ? "" : " " + part),
                    h.modifiers() + " modifier(s), " + h.effects() + " effect(s), " + h.particles() + " particle entr(y/ies)", n);
        } catch (final CommandSyntaxException e) {
            return answer(c.getSource(), "effects", "error: " + e.getMessage(), 0);
        }
    }

    private int test(final CommandContext<CommandSourceStack> c) {
        final String command = "probe";
        try {
            final Object stack = stack(c, "");
            final ResourceLocation id = ResourceLocationArgument.getId(c, "quale");
            final String test = StringArgumentType.getString(c, "test");
            final Optional<Quale> q = declared(c, command, id);
            if (q.isEmpty()) return 0;
            final JsonElement value = written(StringArgumentType.getString(c, "value"));
            final DataResult<java.util.function.IntPredicate> t = q.get().shape().test(test, value);
            if (t.error().isPresent()) return answer(c.getSource(), command + " " + id, "error: " + t.error().get().message(), 0);
            final int found = core.read(stack, q.get());
            final boolean passed = t.getOrThrow().test(found);
            return answer(c.getSource(), command + " " + id, passed ? "yes" : "no: " + q.get().shape().written(found) + " fails " + test + " " + value, passed ? 2 : 1);
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), command, "error: " + e.getMessage(), 0);
        }
    }

    private int merge(final CommandContext<CommandSourceStack> c, final boolean read) {
        final String command = "merge";
        try {
            final Object a = stack(c, "a_");
            final Object b = stack(c, "b_");
            if (a instanceof Entity || b instanceof Entity) return answer(c.getSource(), command, "refused: entities do not merge", read ? -1 : 1);
            final MergeResult r;
            final Object joined;
            if (a instanceof ItemStack ia && b instanceof ItemStack ib) {
                if (!ItemStack.isSameItem(ia, ib)) return answer(c.getSource(), command, "refused: not the same item", read ? -1 : 1);
                r = HeddleApi.mergers().merge(ia.getPrototype(), MergeContext.of(c.getSource().getLevel(), MergeKind.ITEM),
                        List.of(new HeldPortion(ia.getComponentsPatch(), ia.getCount()), new HeldPortion(ib.getComponentsPatch(), ib.getCount())));
                joined = r instanceof MergeResult.Joined j ? new ItemStack(ia.getItemHolder(), ia.getCount() + ib.getCount(), j.patch()) : null;
            } else if (a instanceof FluidStack fa && b instanceof FluidStack fb) {
                if (!FluidStack.isSameFluid(fa, fb)) return answer(c.getSource(), command, "refused: not the same fluid", read ? -1 : 1);
                r = HeddleApi.mergers().merge(DataComponentMap.EMPTY, MergeContext.of(c.getSource().getLevel(), MergeKind.FLUID),
                        List.of(new HeldPortion(fa.getComponentsPatch(), fa.getAmount()), new HeldPortion(fb.getComponentsPatch(), fb.getAmount())));
                joined = r instanceof MergeResult.Joined j ? new FluidStack(fa.getFluidHolder(), fa.getAmount() + fb.getAmount(), j.patch()) : null;
            } else {
                return answer(c.getSource(), command, "refused: an item and a fluid", read ? -1 : 1);
            }
            if (r instanceof MergeResult.Refused f) {
                return answer(c.getSource(), command, "refused: " + BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(f.type()) + ": " + f.reason().getString(), read ? -1 : 1);
            }
            if (!read) return answer(c.getSource(), command, "joined: " + describe(joined), 2);
            final ResourceLocation id = ResourceLocationArgument.getId(c, "quale");
            final Optional<Quale> q = declared(c, command, id);
            if (q.isEmpty()) return -1;
            final int v = core.read(joined, q.get());
            return answer(c.getSource(), command + " read " + id, "joined: " + describe(joined) + "; " + id + " stored number " + v, v);
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), command, "error: " + e.getMessage(), read ? -1 : 0);
        }
    }

    private int rule(final CommandContext<CommandSourceStack> c, final String kind, final boolean withScore) {
        final String command = "rule " + kind;
        final int error = kind.equals("condition") ? 0 : kind.equals("outcome") ? -1 : 0;
        try {
            final CommandSourceStack src = c.getSource();
            final Object stack = stack(c, "");
            final RuleContext.Builder b = RuleContext.of(src.getLevel()).position(BlockPos.containing(src.getPosition()));
            if (src.getPlayer() != null) b.actor(src.getPlayer());
            if (stack instanceof ItemStack i) b.item(i);
            if (stack instanceof FluidStack f) b.fluid(f);
            if (stack instanceof Entity e) b.entity(e);
            if (withScore) b.score(DoubleArgumentType.getDouble(c, "score"));
            final RuleContext ctx = b.build();
            final RuleReader reader = HeddleApi.rules(src.getServer().registryAccess());
            final JsonElement json = JsonParser.parseString(StringArgumentType.getString(c, "json"));
            switch (kind) {
                case "quantity" -> {
                    final DataResult<Quantity> r = reader.quantity(json);
                    if (r.error().isPresent()) return answer(src, command, "error: " + r.error().get().message(), error);
                    final double v = r.getOrThrow().value(ctx);
                    return answer(src, command, String.valueOf(v), (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, Math.floor(v))));
                }
                case "condition" -> {
                    final DataResult<Condition> r = reader.condition(json);
                    if (r.error().isPresent()) return answer(src, command, "error: " + r.error().get().message(), error);
                    final Verdict v = r.getOrThrow().test(ctx);
                    return answer(src, command, v.passed() ? "yes" : "no: " + v.reason().orElseThrow().getString(), v.passed() ? 2 : 1);
                }
                default -> {
                    final DataResult<Outcome> r = reader.outcome(json);
                    if (r.error().isPresent()) return answer(src, command, "error: " + r.error().get().message(), error);
                    // an entity is written in place (the context's entity); a stack is the outcome's one output
                    final Outputs out = stack instanceof Entity ? Outputs.none()
                            : stack instanceof ItemStack i ? Outputs.of(List.of(i.copy()), List.of()) : Outputs.of(List.of(), List.of(((FluidStack) stack).copy()));
                    r.getOrThrow().apply(ctx, out);
                    final Object after = stack instanceof Entity ? stack : stack instanceof ItemStack ? out.items().get(0) : out.fluids().get(0);
                    final ResourceLocation id = ResourceLocationArgument.getId(c, "quale");
                    final Optional<Quale> q = declared(c, command, id);
                    if (q.isEmpty()) return -1;
                    final int v = core.read(after, q.get());
                    return answer(src, command, "ran; output " + describe(after) + "; " + id + " stored number " + v, v);
                }
            }
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), command, "error: " + e.getMessage(), error);
        }
    }

    private int sync(final CommandContext<CommandSourceStack> c) {
        final QualeSet set = core.definitions().server();
        return answer(c.getSource(), "sync", set.size() + " definitions on channel qualia:definitions, about " + QualeLoader.syncSize(set) + " bytes", set.size());
    }

    private int syncClient(final CommandContext<CommandSourceStack> c) {
        final SyncChannel<DefinitionsValue> ch = channel.get();
        final int n = ch == null ? 0 : ch.clientValue().map(v -> v.entries().size()).orElse(0);
        final String where = FMLEnvironment.dist.isDedicatedServer() ? " (a dedicated server has no client side)" : "";
        return answer(c.getSource(), "sync client", "the client side holds " + n + " definitions" + where, n);
    }

    // ---- carry rules and lines

    private int carryChannel(final CommandContext<CommandSourceStack> c) {
        final int n = core.carrying().rules().channelValue().entries().size();
        return answer(c.getSource(), "carry channel", "qualia:carry_files would send " + n + " carry file(s)", n);
    }

    /**
     * {@code /qualia ingredient check <item> <json>}: 1 when the stack passes the ingredient, 0 when not, or when the text
     * is no ingredient (the reason named). The text is a {@code qualia:quale} ingredient's JSON, with or without "type".
     */
    private int ingredientCheck(final CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final net.minecraft.world.item.ItemStack stack = ItemArgument.getItem(c, "item").createItemStack(1, false);
        final com.google.gson.JsonElement json;
        try {
            json = com.google.gson.JsonParser.parseString(StringArgumentType.getString(c, "json"));
        } catch (final RuntimeException e) {
            return answer(c.getSource(), "ingredient check", "not JSON: " + e.getMessage(), 0);
        }
        final var parsed = dev.acemagex.qualia.recipe.QualeIngredient.CODEC.codec().parse(com.mojang.serialization.JsonOps.INSTANCE, json);
        if (parsed.error().isPresent()) return answer(c.getSource(), "ingredient check", "not an ingredient: " + parsed.error().get().message(), 0);
        final dev.acemagex.qualia.recipe.QualeIngredient ing = parsed.getOrThrow();
        final StringBuilder b = new StringBuilder();
        b.append(ing.items().contains(stack.getItemHolder()) ? "item: yes" : "item: no");
        for (final dev.acemagex.qualia.recipe.Demand d : ing.require().list()) {
            final boolean ok = new dev.acemagex.qualia.recipe.DemandCheck(new dev.acemagex.qualia.recipe.Demands(List.of(d))).passes(core, stack);
            b.append("; ").append(d.quale()).append(' ').append(d.test()).append(' ').append(d.written()).append(": ").append(ok ? "yes" : "no");
        }
        final boolean all = ing.test(stack);
        return answer(c.getSource(), "ingredient check", (all ? "passes" : "does not pass") + " (" + b + ")", all ? 1 : 0);
    }

    /** The server's recipes, or their network copies (a recipe that fails the trip is counted, not indexed). */
    private static java.util.Collection<net.minecraft.world.item.crafting.RecipeHolder<?>> recipesFor(final CommandSourceStack src, final boolean network,
                                                                                                    final java.util.Map<ResourceLocation, String> dropped) {
        final var server = src.getServer();
        final java.util.Collection<net.minecraft.world.item.crafting.RecipeHolder<?>> all = server.getRecipeManager().getRecipes();
        return network ? dev.acemagex.qualia.recipe.RecipeIndex.networkCopies(all, server.registryAccess(), dropped) : all;
    }

    private int recipeIndex(final CommandContext<CommandSourceStack> c, final boolean network) {
        final java.util.Map<ResourceLocation, String> dropped = new java.util.TreeMap<>();
        final var recipes = recipesFor(c.getSource(), network, dropped);
        final var index = dev.acemagex.qualia.recipe.RecipeIndex.buildQuiet(recipes, c.getSource().getServer().registryAccess());
        final String trip = network ? " (network copies; " + dropped.size() + " failed the trip" + (dropped.isEmpty() ? "" : ": " + dropped.keySet()) + ")" : "";
        return answer(c.getSource(), "recipe index", index.summary(recipes.size()) + trip, index.all().size());
    }

    private int recipeDemands(final CommandContext<CommandSourceStack> c, final boolean network) {
        final ResourceLocation id = ResourceLocationArgument.getId(c, "recipe");
        final java.util.Map<ResourceLocation, String> dropped = new java.util.TreeMap<>();
        final var recipes = recipesFor(c.getSource(), network, dropped);
        final String what = "recipe demands";
        if (dropped.containsKey(id)) return answer(c.getSource(), what, id + " failed the network trip: " + dropped.get(id), 0);
        final var one = recipes.stream().filter(h -> h.id().equals(id)).toList();
        if (one.isEmpty()) return answer(c.getSource(), what, id + " is not a recipe here", 0);
        final var index = dev.acemagex.qualia.recipe.RecipeIndex.buildQuiet(one, c.getSource().getServer().registryAccess());
        final var entries = index.forRecipe(id);
        final StringBuilder b = new StringBuilder();
        int n = 0;
        for (final var e : entries) {
            for (final dev.acemagex.qualia.recipe.Demand d : e.demands().list()) {
                if (!b.isEmpty()) b.append("; ");
                b.append(e.fluid() ? "fluid " : "item ").append(e.what().getString()).append(": ").append(d.quale()).append(' ').append(d.test()).append(' ').append(d.written());
                n++;
            }
        }
        final String encoded = index.notEncoded().isEmpty() ? "encoded" : "not encoded, items read directly";
        return answer(c.getSource(), what, id + (network ? " (network copy, " : " (") + encoded + "): " + (n == 0 ? "no demands" : n + " demand(s): " + b), n);
    }

    private int carryList(final CommandContext<CommandSourceStack> c) {
        final java.util.Collection<CarryRule> rules = core.carrying().rules().all();
        final StringBuilder b = new StringBuilder();
        for (final CarryRule r : rules) {
            if (!b.isEmpty()) b.append("; ");
            b.append(r.id()).append(" on ").append(r.target()).append(": ");
            if (!r.inputs().isEmpty()) b.append("inputs ").append(r.inputs()).append("; ");
            b.append(String.join(", ", r.entries().stream().map(e -> e.quale().id() + describeSource(e) + " to " + e.to()).toList()));
        }
        return answer(c.getSource(), "carry list", rules.size() + " carry rule(s)" + (b.isEmpty() ? "" : ": " + b), rules.size());
    }

    /** Where an entry's value comes from, for {@code carry list}: a fixed value, a formula, or inputs by an aggregate or a pick. */
    private static String describeSource(final CarryRule.Entry e) {
        if (e.value().isPresent()) return " set to " + e.quale().shape().written(e.value().getAsInt());
        if (e.number().isPresent()) return " computed by " + e.number().get().source();
        final String by = switch (e.pick()) {
            case BY_AMOUNT -> "pick";
            case EACH -> "pick_each";
            case NONE -> e.mean() ? "mean" : e.combining().map(x -> x.rule()).orElse("?");
        };
        return " from " + e.from() + " by " + by;
    }

    private int carryRefused(final CommandContext<CommandSourceStack> c) {
        final Map<ResourceLocation, String> r = core.carrying().rules().refused();
        return answer(c.getSource(), "carry refused", r.size() + " refused" + (r.isEmpty() ? "" : ": " + String.join(" | ", r.values())), r.size());
    }

    private int carryCheck(final CommandContext<CommandSourceStack> c) {
        final ResourceLocation name = ResourceLocationArgument.getId(c, "name");
        final String command = "carry check " + name;
        final JsonElement json;
        try {
            json = JsonParser.parseString(StringArgumentType.getString(c, "json"));
        } catch (final RuntimeException e) {
            return answer(c.getSource(), command, "refused: " + name + ": not JSON: " + e.getMessage(), 0);
        }
        final DataResult<CarryRule> r = new CarryReader(core.definitions().server().lookup(), Carrying::isRegistered,
                HeddleApi.rules(c.getSource().getServer().registryAccess())::quantity).read(name, CarryReader.fileOf(name), json);
        if (r.error().isPresent()) return answer(c.getSource(), command, "refused: " + r.error().get().message(), 0);
        return answer(c.getSource(), command, "accepted (nothing loaded)", 1);
    }

    /** Posts a made notice for the target, with the input consumed and the output as its one output; reads the quale after. */
    private int carryRun(final CommandContext<CommandSourceStack> c) {
        final String command = "carry run";
        try {
            final CommandSourceStack src = c.getSource();
            final ResourceLocation target = ResourceLocationArgument.getId(c, "target");
            final Object in = stack(c, "in_");
            final Object out = stack(c, "out_");
            if (in instanceof Entity || out instanceof Entity) return answer(src, command, "refused: a carry rule's inputs and outputs are item and fluid stacks, not entities", -1);
            final RuleContext.Builder b = RuleContext.of(src.getLevel()).position(BlockPos.containing(src.getPosition()));
            if (src.getPlayer() != null) b.actor(src.getPlayer());
            final Outputs outputs = out instanceof ItemStack i ? Outputs.of(List.of(i), List.of()) : Outputs.of(List.of(), List.of((FluidStack) out));
            final Outputs after = MadeEvent.post(target, in instanceof ItemStack i ? List.of(i) : List.of(), in instanceof FluidStack f ? List.of(f) : List.of(), outputs, b.build());
            final Object result = out instanceof ItemStack ? after.items().get(0) : after.fluids().get(0);
            final ResourceLocation id = ResourceLocationArgument.getId(c, "quale");
            final Optional<Quale> q = declared(c, command, id);
            if (q.isEmpty()) return -1;
            final int v = core.read(result, q.get());
            return answer(src, command + " " + target, "made notice posted; output " + describe(result) + "; " + id + " stored number " + v, v);
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), command, "error: " + e.getMessage(), -1);
        }
    }

    private int lines(final CommandContext<CommandSourceStack> c) {
        try {
            final Object stack = stack(c, "");
            final RuleContext.Builder b = RuleContext.of(stack instanceof Entity e ? e.level() : c.getSource().getLevel());
            if (stack instanceof ItemStack i) b.item(i);
            else if (stack instanceof Entity e) b.entity(e);
            else b.fluid((FluidStack) stack);
            final List<Component> l = core.lines(b.build(), kind(stack));
            return answer(c.getSource(), "lines", l.isEmpty() ? "no lines" : String.join(" | ", l.stream().map(Component::getString).toList()), l.size());
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), "lines", "error: " + e.getMessage(), -1);
        }
    }

    private int linesBlock(final CommandContext<CommandSourceStack> c) {
        try {
            final BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            final net.minecraft.server.level.ServerLevel level = c.getSource().getLevel();
            final List<Component> l = Tanks.lines(core, level, Tanks.graded(core, level, pos));
            return answer(c.getSource(), "lines block " + pos.toShortString(), l.isEmpty() ? "no lines" : String.join(" | ", l.stream().map(Component::getString).toList()), l.size());
        } catch (final CommandSyntaxException | RuntimeException e) {
            return answer(c.getSource(), "lines block", "error: " + e.getMessage(), -1);
        }
    }

    // ---- helpers

    /**
     * A value typed in a command as data would write it: a number when it reads as one; a list when it holds commas
     * (labels: {@code "a,b"} in quotes) or is empty quotes ({@code ""} for no labels); else text.
     */
    private static JsonElement written(final String text) {
        if (text.isEmpty()) return new com.google.gson.JsonArray();
        if (text.indexOf(',') >= 0) {
            final com.google.gson.JsonArray a = new com.google.gson.JsonArray();
            for (final String part : text.split(",")) if (!part.isBlank()) a.add(part.trim());
            return a;
        }
        try {
            return new JsonPrimitive(new BigDecimal(text));
        } catch (final NumberFormatException notNumber) {
            return new JsonPrimitive(text);
        }
    }

    private static String describe(final Object stack) {
        if (stack instanceof ItemStack i) return i.getCount() + " " + BuiltInRegistries.ITEM.getKey(i.getItem()) + (i.getComponentsPatch().isEmpty() ? " (plain)" : " " + i.getComponentsPatch());
        if (stack instanceof FluidStack f) return f.getAmount() + " mB " + BuiltInRegistries.FLUID.getKey(f.getFluid()) + (f.isComponentsPatchEmpty() ? " (plain)" : " " + f.getComponentsPatch());
        if (stack instanceof Entity e) {
            final QualiaValues v = e.getExistingDataOrNull(dev.acemagex.qualia.Qualia.entityValuesType());
            return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()) + " " + e.getStringUUID() + (v == null || v.isEmpty() ? " (plain)" : " " + v);
        }
        return String.valueOf(stack);
    }

    private static int answer(final CommandSourceStack src, final String command, final String text, final int result) {
        src.sendSuccess(() -> Component.literal(text), false);
        LOG.info("[qualia] {} -> {}", command, text);
        return result;
    }
}
