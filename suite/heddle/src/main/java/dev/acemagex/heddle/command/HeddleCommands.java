package dev.acemagex.heddle.command;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.HeldPortion;
import dev.acemagex.heddle.api.HoldView;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergeResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Subject;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.api.Emission;
import dev.acemagex.heddle.api.MediumReading;
import dev.acemagex.heddle.hold.ChunkHoldsImpl;
import dev.acemagex.heddle.medium.MediumService;
import dev.acemagex.heddle.merge.MergersImpl;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.heddle.sync.SyncService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * {@code /heddle}: debug and test commands, operator only (level 2). Each answers in chat and logs the same line as
 * {@code [heddle] <command> -> <answer>}, and returns a number a script can read (documented per command in
 * suite/heddle/docs/commands.md).
 */
public final class HeddleCommands {

    private static final Logger LOG = LogUtils.getLogger();
    private static final SimpleCommandExceptionType NOT_JSON = new SimpleCommandExceptionType(Component.literal("not valid JSON"));

    private final TypeLookup lookup;
    private final MergersImpl mergers;
    private final SyncService sync;
    private final MediumService medium;
    private final ChunkHoldsImpl holds;
    private final Function<CommandSourceStack, Reader> readers;

    public HeddleCommands(final TypeLookup lookup, final MergersImpl mergers, final SyncService sync, final MediumService medium,
            final ChunkHoldsImpl holds, final Function<CommandSourceStack, Reader> readers) {
        this.lookup = lookup;
        this.mergers = mergers;
        this.sync = sync;
        this.medium = medium;
        this.holds = holds;
        this.readers = readers;
    }

    public void register(final CommandDispatcher<CommandSourceStack> dispatcher, final CommandBuildContext build) {
        final LiteralArgumentBuilder<CommandSourceStack> eval = Commands.literal("eval");
        for (final RuleKind kind : RuleKind.values()) eval.then(evalBranch(kind, build));

        final LiteralArgumentBuilder<CommandSourceStack> types = Commands.literal("types").executes(c -> types(c, null));
        for (final RuleKind kind : RuleKind.values()) types.then(Commands.literal(kind.word).executes(c -> types(c, kind)));

        dispatcher.register(Commands.literal("heddle")
                .requires(s -> s.hasPermission(2))
                .then(eval)
                .then(types)
                .then(Commands.literal("merge")
                        .then(Commands.argument("a", ItemArgument.item(build))
                                .then(Commands.argument("b", ItemArgument.item(build)).executes(this::merge))))
                .then(Commands.literal("made")
                        .then(Commands.argument("process", ResourceLocationArgument.id())
                                .then(Commands.literal("with")
                                        .then(Commands.argument("item", ItemArgument.item(build)).executes(this::made)))))
                .then(Commands.literal("sync").executes(this::sync))
                .then(Commands.literal("holds").executes(this::holds))
                .then(Commands.literal("medium")
                        .then(Commands.literal("emit")
                                .then(Commands.argument("fluid", ResourceLocationArgument.id())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                                .executes(c -> emit(c, false))
                                                .then(Commands.literal("simulate").executes(c -> emit(c, true))))))
                        .then(Commands.literal("read").executes(this::read))
                        .then(Commands.literal("simulating").executes(this::simulating))
                        .then(Commands.literal("engine").executes(this::engine))));
    }

    // ---------- /heddle holds ----------

    /** What one chat line can carry with room to spare. */
    private static final int HOLDS_LISTED = 40;

    /** The chunk holds in line order, and how many chunks they force; returns how many are held. */
    private int holds(final CommandContext<CommandSourceStack> c) {
        final List<HoldView> all = holds.all();
        final long now = c.getSource().getServer().overworld().getGameTime();
        final List<String> lines = new ArrayList<>();
        int held = 0;
        for (final HoldView h : all) {
            if (h.held()) held++;
            if (lines.size() == HOLDS_LISTED) continue;
            lines.add(h.service() + " at " + h.at().toShortString() + " in " + h.dimension().location() + ", margin " + h.margin() + ": "
                    + (h.held() ? "held" : "frozen by the " + h.limit().name().toLowerCase(java.util.Locale.ROOT) + " cap") + " for " + (now - h.since()) + " ticks"
                    + h.player().map(p -> ", for player " + p).orElse(""));
        }
        return answer(c.getSource(), "holds", held + " of " + all.size() + " held, " + holds.forcedChunks() + " chunks forced"
                + (lines.isEmpty() ? "" : "; " + String.join("; ", lines)) + (all.size() > lines.size() ? "; and " + (all.size() - lines.size()) + " more" : ""), held);
    }

    // ---------- /heddle medium ... ----------

    private int emit(final CommandContext<CommandSourceStack> c, final boolean simulate) {
        final CommandSourceStack src = c.getSource();
        final ResourceLocation id = ResourceLocationArgument.getId(c, "fluid");
        final String command = "medium emit " + id;
        final Fluid fluid = BuiltInRegistries.FLUID.getOptional(id).orElse(null);
        if (fluid == null || fluid == Fluids.EMPTY) return error(src, command, "no fluid " + id);
        final FluidStack stack = new FluidStack(fluid, IntegerArgumentType.getInteger(c, "amount"));
        final Emission e = medium.emit(src.getLevel(), BlockPos.containing(src.getPosition()), stack, simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE);
        return answer(src, command, "accepted " + e.accepted() + ", vented " + e.vented() + (simulate ? " (simulated)" : "") + " (engine " + engineName() + ")", e.accepted());
    }

    private int read(final CommandContext<CommandSourceStack> c) {
        final CommandSourceStack src = c.getSource();
        final MediumReading r = medium.read(src.getLevel(), BlockPos.containing(src.getPosition()));
        final List<String> parts = new ArrayList<>();
        for (final FluidStack s : r.contents()) parts.add(s.getAmount() + " " + s.getFluidHolder().getRegisteredName() + (s.getComponentsPatch().isEmpty() ? "" : " " + s.getComponentsPatch()));
        return answer(src, "medium read", parts + ", " + (r.stored() ? "stored" : "default") + " (engine " + engineName() + ")", r.total());
    }

    private int simulating(final CommandContext<CommandSourceStack> c) {
        final CommandSourceStack src = c.getSource();
        final boolean s = medium.simulating(src.getLevel(), BlockPos.containing(src.getPosition()));
        return answer(src, "medium simulating", (s ? "yes" : "no") + " (engine " + engineName() + ")", s ? 1 : 0);
    }

    private int engine(final CommandContext<CommandSourceStack> c) {
        final MediumService.Slot s = medium.active();
        return answer(c.getSource(), "medium engine", engineName(), s == null ? 0 : "java".equals(s.kind()) ? 2 : 1);
    }

    private String engineName() {
        final MediumService.Slot s = medium.active();
        return s == null ? "none" : s.id() + " (" + s.kind() + ")";
    }

    // ---------- /heddle eval <kind> [with <item>] [score <0-1>] [seed <n>] [subject <name> item|fluid|entity|block ...]... <json> ----------

    /**
     * One greedy argument, parsed here: the options (in any order, each repeatable) come before the JSON, which starts at
     * the first {@code {} or {@code [}. Brigadier's redirects cannot carry the earlier options' arguments to the command
     * (it is handed only the last context of the chain), so the options are read with vanilla's own argument parsers.
     */
    private LiteralArgumentBuilder<CommandSourceStack> evalBranch(final RuleKind kind, final CommandBuildContext build) {
        return Commands.literal(kind.word).then(Commands.argument("args", StringArgumentType.greedyString()).executes(c -> eval(c, kind, build)));
    }

    /** What an eval's options give. */
    private static final class EvalOptions {
        @Nullable ItemStack with;
        boolean withGiven;
        double score = -1.0;
        boolean seeded;
        long seed;
        final LinkedHashMap<String, Object> subjects = new LinkedHashMap<>();
        String json = "";
    }

    private static final Set<String> OPTIONS = Set.of("with", "score", "seed", "subject");
    private static final SimpleCommandExceptionType NO_JSON = new SimpleCommandExceptionType(Component.literal("expected the rule's JSON after the options"));

    private static EvalOptions options(final CommandSourceStack src, final String text, final CommandBuildContext build) throws CommandSyntaxException {
        final EvalOptions o = new EvalOptions();
        final StringReader r = new StringReader(text);
        while (true) {
            r.skipWhitespace();
            if (!r.canRead()) throw NO_JSON.createWithContext(r);
            final int start = r.getCursor();
            final String word = r.readUnquotedString();
            if (!OPTIONS.contains(word)) {
                // Not an option: the rest is the rule's JSON (an object, a list, or a bare number as 0.3.0 took it).
                r.setCursor(start);
                o.json = r.getRemaining();
                return o;
            }
            r.skipWhitespace();
            switch (word) {
                case "with" -> {
                    o.with = ItemArgument.item(build).parse(r).createItemStack(1, true);
                    o.withGiven = true;
                }
                case "score" -> {
                    final double s = r.readDouble();
                    if (!(s >= 0.0 && s <= 1.0)) throw new SimpleCommandExceptionType(Component.literal("a score is from 0 to 1, not " + s)).createWithContext(r);
                    o.score = s;
                }
                case "seed" -> {
                    o.seed = r.readLong();
                    o.seeded = true;
                }
                case "subject" -> {
                    final String name = r.readUnquotedString();
                    if (!Subject.isValidName(name)) throw new SimpleCommandExceptionType(Component.literal("a subject's name is 1 to 64 characters of a-z, 0-9 and _, not \"" + name + "\"")).createWithContext(r);
                    r.skipWhitespace();
                    final String kind = r.readUnquotedString();
                    r.skipWhitespace();
                    switch (kind) {
                        case "item" -> o.subjects.put(name, ItemArgument.item(build).parse(r).createItemStack(1, true));
                        case "fluid" -> {
                            final ResourceLocation id = ResourceLocation.read(r);
                            final Fluid fluid = BuiltInRegistries.FLUID.getOptional(id).orElse(null);
                            if (fluid == null || fluid == Fluids.EMPTY) throw new SimpleCommandExceptionType(Component.literal("no fluid " + id)).createWithContext(r);
                            o.subjects.put(name, new FluidStack(fluid, amount(r)));
                        }
                        case "entity" -> o.subjects.put(name, EntityArgument.entity().parse(r).findSingleEntity(src));
                        // 0.5.0: a live block subject at a position (never loads its chunk)
                        case "block" -> o.subjects.put(name, BlockPosArgument.blockPos().parse(r).getBlockPos(src));
                        default -> throw new SimpleCommandExceptionType(Component.literal("a subject is an item, a fluid, an entity or a block, not \"" + kind + "\"")).createWithContext(r);
                    }
                }
                default -> throw new IllegalStateException("not an option: " + word);
            }
        }
    }

    /**
     * A fluid subject's amount, 1000 mB unless one follows: the next word is the amount only when it is all digits and
     * more input follows it, so in "fluid minecraft:water 5" at the end (or "... 0.5") the number is the rule, a bare
     * quantity. Brigadier's readInt is not used: it reads dots too, and threw on "0.5" (the second review of B-099).
     */
    private static int amount(final StringReader r) throws CommandSyntaxException {
        final int before = r.getCursor();
        r.skipWhitespace();
        final int start = r.getCursor();
        while (r.canRead() && !Character.isWhitespace(r.peek())) r.skip();
        final String word = r.getString().substring(start, r.getCursor());
        r.skipWhitespace();
        if (word.isEmpty() || !r.canRead() || !word.chars().allMatch(Character::isDigit)) {
            r.setCursor(before);
            return 1000;
        }
        final long n = word.length() > 10 ? Long.MAX_VALUE : Long.parseLong(word);
        if (n < 1 || n > Integer.MAX_VALUE) {
            r.setCursor(start);
            throw new SimpleCommandExceptionType(Component.literal("a fluid's amount is a whole number of mB from 1, not " + word)).createWithContext(r);
        }
        return (int) n;
    }

    private int eval(final CommandContext<CommandSourceStack> c, final RuleKind kind, final CommandBuildContext build) throws CommandSyntaxException {
        final CommandSourceStack src = c.getSource();
        final EvalOptions o = options(src, StringArgumentType.getString(c, "args"), build);
        final JsonElement json = parse(o.json);
        final ItemStack item = o.withGiven ? o.with : heldItem(src);
        final RuleContext.Builder b = RuleContext.of(src.getLevel()).position(BlockPos.containing(src.getPosition())).actor(src.getPlayer());
        if (item != null && !item.isEmpty()) b.item(item);
        if (o.score >= 0.0) b.score(o.score);
        if (o.seeded) b.seed(o.seed);
        for (final Map.Entry<String, Object> e : o.subjects.entrySet()) {
            if (e.getValue() instanceof final ItemStack s) b.itemSubject(e.getKey(), s);
            else if (e.getValue() instanceof final FluidStack s) b.fluidSubject(e.getKey(), s);
            else if (e.getValue() instanceof final BlockPos p) b.blockSubject(e.getKey(), p);
            else b.entitySubject(e.getKey(), (Entity) e.getValue());
        }
        final RuleContext ctx = b.build();
        final Reader reader = readers.apply(src);
        final String command = "eval " + kind.word;
        switch (kind) {
            case CONDITION -> {
                final DataResult<Condition> r = reader.condition(json);
                if (r.error().isPresent()) return error(src, command, r.error().get().message());
                final Condition rule = r.result().orElseThrow();
                final Verdict v = rule.test(ctx);
                return answer(src, command, (v.passed() ? "yes" : "no: " + v.reason().orElseThrow().getString()) + " (asks: " + rule.says().getString() + ")", v.passed() ? 2 : 1);
            }
            case QUANTITY -> {
                final DataResult<Quantity> r = reader.quantity(json);
                if (r.error().isPresent()) return error(src, command, r.error().get().message());
                final Quantity rule = r.result().orElseThrow();
                final double value = rule.value(ctx);
                return answer(src, command, Builtins.number(value) + " (" + rule.says().getString() + ")", (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, Math.round(value))));
            }
            case OUTCOME -> {
                final DataResult<Outcome> r = reader.outcome(json);
                if (r.error().isPresent()) return error(src, command, r.error().get().message());
                // Positional: the with item, if any. Named slots: every item and fluid subject, under its name.
                final Outputs.Builder ob = Outputs.builder();
                if (item != null && !item.isEmpty()) ob.item(item.copy());
                for (final Map.Entry<String, Object> e : o.subjects.entrySet()) {
                    if (e.getValue() instanceof final ItemStack s) ob.item(e.getKey(), s.copy());
                    else if (e.getValue() instanceof final FluidStack s) ob.fluid(e.getKey(), s.copy());
                }
                final Outputs out = ob.build();
                r.result().orElseThrow().apply(ctx, out);
                int named = 0;
                final List<String> slots = new ArrayList<>();
                for (final String n : out.names()) {
                    final ItemStack s = out.item(n).orElse(null);
                    if (s != null) {
                        named += s.getCount();
                        slots.add(n + ": " + describe(List.of(s)));
                    } else {
                        final FluidStack f = out.fluid(n).orElseThrow();
                        slots.add(n + ": " + f.getAmount() + " " + f.getFluidHolder().getRegisteredName() + (f.getComponentsPatch().isEmpty() ? "" : " " + f.getComponentsPatch()));
                    }
                }
                return answer(src, command, "ran; outputs " + describe(out.items()) + (slots.isEmpty() ? "" : "; named " + slots), 1 + count(out.items()) + named);
            }
        }
        return 0;
    }

    // ---------- /heddle types [kind] ----------

    private int types(final CommandContext<CommandSourceStack> c, @Nullable final RuleKind only) {
        final List<String> lines = new ArrayList<>();
        int n = 0;
        for (final RuleKind kind : RuleKind.values()) {
            if (only != null && kind != only) continue;
            for (final ResourceLocation id : lookup.ids(kind)) {
                lines.add(kind.word + " " + id + " (" + lookup.sourceOf(kind, id) + ")");
                n++;
            }
        }
        final String head = n + " types, generation " + lookup.generation() + ", sources " + lookup.sourceNames() + ", " + mergers.count() + " mergers";
        c.getSource().sendSuccess(() -> Component.literal(head), false);
        for (final String l : lines) c.getSource().sendSuccess(() -> Component.literal("  " + l), false);
        LOG.info("[heddle] types -> {}: {}", head, String.join("; ", lines));
        return n;
    }

    // ---------- /heddle merge <a> <b> ----------

    private int merge(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ItemStack a = ItemArgument.getItem(c, "a").createItemStack(1, true);
        final ItemStack b = ItemArgument.getItem(c, "b").createItemStack(1, true);
        if (!ItemStack.isSameItem(a, b)) return answer(c.getSource(), "merge", "refused: not the same item", 1);
        final MergeResult r = mergers.merge(a.getPrototype(), MergeContext.of(c.getSource().getLevel(), MergeKind.ITEM),
                List.of(new HeldPortion(a.getComponentsPatch(), a.getCount()), new HeldPortion(b.getComponentsPatch(), b.getCount())));
        if (r instanceof MergeResult.Joined j) return answer(c.getSource(), "merge", "joined: " + j.patch(), 2);
        final MergeResult.Refused f = (MergeResult.Refused) r;
        return answer(c.getSource(), "merge", "refused: " + f.type() + ": " + f.reason().getString(), 1);
    }

    // ---------- /heddle made <process> with <item> ----------

    /** Posts a test made notice with the item as its one output; answers with the output after the listeners. */
    private int made(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final CommandSourceStack src = c.getSource();
        final ResourceLocation process = ResourceLocationArgument.getId(c, "process");
        final ItemStack item = ItemArgument.getItem(c, "item").createItemStack(1, true);
        final RuleContext ctx = RuleContext.of(src.getLevel()).position(BlockPos.containing(src.getPosition())).actor(src.getPlayer()).build();
        final Outputs out = MadeEvent.post(process, List.of(), List.of(), Outputs.ofItems(List.of(item)), ctx);
        return answer(src, "made " + process, "outputs " + describe(out.items()), count(out.items()));
    }

    // ---------- /heddle sync ----------

    private int sync(final CommandContext<CommandSourceStack> c) {
        return answer(c.getSource(), "sync", sync.channelIds().size() + " channels " + sync.channelIds() + ", last round " + sync.round(), sync.channelIds().size());
    }

    // ---------- helpers ----------

    private static JsonElement parse(final String text) throws CommandSyntaxException {
        try {
            return JsonParser.parseString(text);
        } catch (final RuntimeException e) {
            throw NOT_JSON.create();
        }
    }

    @Nullable
    private static ItemStack heldItem(final CommandSourceStack src) {
        final ServerPlayer p = src.getPlayer();
        return p == null ? null : p.getItemInHand(InteractionHand.MAIN_HAND);
    }

    private static int count(final List<ItemStack> items) {
        int n = 0;
        for (final ItemStack s : items) n += s.getCount();
        return n;
    }

    private static String describe(final List<ItemStack> items) {
        final List<String> out = new ArrayList<>();
        for (final ItemStack s : items) out.add(s.getCount() + " " + s.getItemHolder().getRegisteredName() + (s.getComponentsPatch().isEmpty() ? "" : " " + s.getComponentsPatch()));
        return out.toString();
    }

    private static int answer(final CommandSourceStack src, final String command, final String text, final int result) {
        src.sendSuccess(() -> Component.literal(text), false);
        LOG.info("[heddle] {} -> {}", command, text);
        return result;
    }

    private static int error(final CommandSourceStack src, final String command, final String message) {
        src.sendFailure(Component.literal("error: " + message));
        LOG.info("[heddle] {} -> error: {}", command, message);
        return 0;
    }
}
