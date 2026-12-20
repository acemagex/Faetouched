package dev.acemagex.cantrip.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.CutGem;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.StaffEdits;
import dev.acemagex.cantrip.staff.StaffLines;
import dev.acemagex.cantrip.staff.Staves;
import dev.acemagex.cantrip.test.Rows;
import dev.acemagex.cantrip.world.Aim;
import dev.acemagex.cantrip.world.Worlds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /cantrip}: a staff set up and looked at by command, until the workstation (the sketch of 0.4.0, section 11). Each
 * returns a number a script can read; 0 says it did nothing, with why. Looking needs no permission, changing needs 2.
 */
public final class CantripCommands {

    private final Staves staves;
    private final Worlds worlds;

    private CantripCommands(final Staves staves, final Worlds worlds) {
        this.staves = staves;
        this.worlds = worlds;
    }

    /** @param rows the server rows, or null without the test switch */
    public static void register(final CommandDispatcher<CommandSourceStack> d, final Staves staves, final Worlds worlds, @Nullable final Rows rows) {
        final CantripCommands on = new CantripCommands(staves, worlds);
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("cantrip");
        root.then(Commands.literal("staff").executes(c -> on.staff(c, c.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2)).executes(c -> on.staff(c, EntityArgument.getPlayer(c, "player")))));
        root.then(Commands.literal("attune").requires(s -> s.hasPermission(2)).executes(on::attune));
        root.then(Commands.literal("set").requires(s -> s.hasPermission(2))
                .then(on.part("frame", x -> x.frames().keySet(), StaffData::withFrame))
                .then(on.part("wood", x -> x.woods().keySet(), StaffData::withWood))
                .then(on.part("enchantment", x -> x.enchantments().keySet(), StaffData::withEnchantment))
                .then(Commands.literal("glyph").then(on.face(x -> x.glyphs().keySet(), (staff, at) -> StaffEdits.glyph(staff, at.slot, at.id))))
                .then(Commands.literal("gem").then(on.face(x -> x.spells().keySet(), (staff, at) -> gem(at.id).flatMap(g -> StaffEdits.gem(staff, at.slot, g, s -> CantripItems.spellOf(s.stack())))))));
        root.then(Commands.literal("charges").requires(s -> s.hasPermission(2))
                .then(Commands.literal("full").executes(c -> on.charges(c, true)))
                .then(Commands.literal("empty").executes(c -> on.charges(c, false))));
        root.then(Commands.literal("gem").requires(s -> s.hasPermission(2)).then(Commands.argument("spell", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(Cantrip.definitions().spells().keySet(), b)).executes(CantripCommands::giveGem)));
        root.then(Commands.literal("learn").requires(s -> s.hasPermission(2)).then(Commands.literal("all").executes(c -> know(c, Optional.empty(), true)))
                .then(Commands.argument("spell", ResourceLocationArgument.id()).suggests((c, b) -> SharedSuggestionProvider.suggestResource(cuts(), b))
                        .executes(c -> know(c, Optional.of(ResourceLocationArgument.getId(c, "spell")), true))));
        root.then(Commands.literal("forget").requires(s -> s.hasPermission(2)).then(Commands.literal("all").executes(c -> know(c, Optional.empty(), false)))
                .then(Commands.argument("spell", ResourceLocationArgument.id()).suggests((c, b) -> SharedSuggestionProvider.suggestResource(cuts(), b))
                        .executes(c -> know(c, Optional.of(ResourceLocationArgument.getId(c, "spell")), false))));
        root.then(Commands.literal("target").executes(on::target));
        root.then(Commands.literal("last").executes(CantripCommands::last));
        root.then(Commands.literal("budget").requires(s -> s.hasPermission(2)).executes(c -> on.budget(c, false))
                .then(Commands.literal("reset").executes(c -> on.budget(c, true))));
        if (rows != null) {
            root.then(Commands.literal("test").requires(s -> s.hasPermission(2)).then(Commands.literal("row").then(Commands.argument("name", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Rows.names(), b))
                    .executes(c -> rows.start(c.getSource().getServer(), StringArgumentType.getString(c, "name")) ? 1 : fail(c, "no such row")))));
        }
        d.register(root);
    }

    private record At(int slot, Optional<ResourceLocation> id) { }

    private LiteralArgumentBuilder<CommandSourceStack> part(final String name, final Function<Definitions, Iterable<ResourceLocation>> known,
            final BiFunction<StaffData, Optional<ResourceLocation>, StaffData> with) {
        return Commands.literal(name)
                .then(Commands.literal("none").executes(c -> edit(c, s -> s.readable() ? DataResult.success(with.apply(s, Optional.empty())) : newer())))
                .then(Commands.argument("id", ResourceLocationArgument.id()).suggests((c, b) -> SharedSuggestionProvider.suggestResource(known.apply(Cantrip.definitions()), b))
                        .executes(c -> {
                            final ResourceLocation id = ResourceLocationArgument.getId(c, "id");
                            if (!has(known, id)) return fail(c, "no " + name + " " + id);
                            return edit(c, s -> s.readable() ? DataResult.success(with.apply(s, Optional.of(id))) : newer());
                        }));
    }

    private com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> face(final Function<Definitions, Iterable<ResourceLocation>> known,
            final BiFunction<StaffData, At, DataResult<StaffData>> with) {
        return Commands.argument("face", IntegerArgumentType.integer(1, Loadout.FACES))
                .then(Commands.literal("none").executes(c -> edit(c, s -> with.apply(s, new At(IntegerArgumentType.getInteger(c, "face") - 1, Optional.empty())))))
                .then(Commands.argument("id", ResourceLocationArgument.id()).suggests((c, b) -> SharedSuggestionProvider.suggestResource(known.apply(Cantrip.definitions()), b))
                        .executes(c -> {
                            final ResourceLocation id = ResourceLocationArgument.getId(c, "id");
                            if (!has(known, id)) return fail(c, "nothing is loaded under " + id);
                            return edit(c, s -> with.apply(s, new At(IntegerArgumentType.getInteger(c, "face") - 1, Optional.of(id))));
                        }));
    }

    private static boolean has(final Function<Definitions, Iterable<ResourceLocation>> known, final ResourceLocation id) {
        for (final ResourceLocation x : known.apply(Cantrip.definitions())) if (x.equals(id)) return true;
        return false;
    }

    private static <T> DataResult<T> newer() {
        return DataResult.error(() -> "this staff was written by a later Cantrip: it is left as it is");
    }

    private static int fail(final CommandContext<CommandSourceStack> c, final String why) {
        c.getSource().sendFailure(Component.literal("Cantrip: " + why));
        return 0;
    }

    /** Changes the staff in the caller's main hand. */
    private int edit(final CommandContext<CommandSourceStack> c, final Function<StaffData, DataResult<StaffData>> change) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        final ItemStack held = p.getItemInHand(InteractionHand.MAIN_HAND);
        if (!(held.getItem() instanceof StaffItem)) return fail(c, "hold a staff in your main hand");
        staves.write(p);                                                                  // what was spent this tick is not lost under the change
        final DataResult<StaffData> next = change.apply(held.getOrDefault(CantripItems.STAFF.get(), StaffData.BARE));
        if (next.error().isPresent()) return fail(c, next.error().get().message());
        held.set(CantripItems.STAFF.get(), next.getOrThrow());
        staves.look(p);
        tell(c, StaffLines.of(next.getOrThrow(), PartsValue.of(Cantrip.definitions())));
        return 1;
    }

    private static void tell(final CommandContext<CommandSourceStack> c, final List<Component> lines) {
        for (final Component l : lines) c.getSource().sendSuccess(() -> l, false);
    }

    /** A spell's cut gem: its gem type's own item, cut into it. No gem at all for none. */
    private static DataResult<GemStack> gem(final Optional<ResourceLocation> spell) {
        return spell.isEmpty() ? DataResult.success(GemStack.EMPTY) : cut(spell.get()).map(GemStack::of);
    }

    private static DataResult<ItemStack> cut(final ResourceLocation spell) {
        final Optional<Defs.Gem> type = Optional.ofNullable(Cantrip.definitions().spells().get(spell)).flatMap(Defs.Spell::gem).map(Cantrip.definitions().gems()::get);
        if (type.isEmpty()) return DataResult.error(() -> spell + " is no gem's cut");
        final ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(type.get().cut()));
        stack.set(CantripItems.CUT_GEM.get(), CutGem.of(spell));
        return DataResult.success(stack);
    }

    private static int giveGem(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        final DataResult<ItemStack> gem = cut(ResourceLocationArgument.getId(c, "spell"));
        if (gem.error().isPresent()) return fail(c, gem.error().get().message());
        final ItemStack stack = gem.getOrThrow();
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        return 1;
    }

    /** Every spell some gem can be cut into. */
    private static java.util.Set<ResourceLocation> cuts() {
        return Cantrip.definitions().spells().values().stream().filter(s -> s.gem().isPresent()).map(Defs.Spell::id).collect(Collectors.toCollection(java.util.TreeSet::new));
    }

    /** The caller learns or forgets a cut, or every one; how many they know then. Forgetting takes one whose file is gone too. */
    private static int know(final CommandContext<CommandSourceStack> c, final Optional<ResourceLocation> spell, final boolean learn) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        if (learn && spell.isPresent() && !cuts().contains(spell.get())) return fail(c, spell.get() + " is no gem's cut");
        final java.util.Set<ResourceLocation> known = new java.util.TreeSet<>(CantripItems.CASTER.get(p).known());
        if (learn) known.addAll(spell.map(java.util.Set::of).orElseGet(CantripCommands::cuts));
        else if (spell.isPresent()) known.remove(spell.get());
        else known.clear();
        CantripItems.CASTER.update(p, x -> x.withKnown(known));
        c.getSource().sendSuccess(() -> Component.translatable("cantrip.known", known.size(), cuts().size()), false);
        return known.size();
    }

    private int attune(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        if (!CantripItems.attune(p, p.getItemInHand(InteractionHand.MAIN_HAND))) return fail(c, "hold a staff this Cantrip can read in your main hand");
        staves.look(p);
        c.getSource().sendSuccess(() -> Component.translatable("cantrip.attuned"), false);
        return 1;
    }

    /** The staff a player bears, or else the one in their main hand. */
    private Optional<StaffData> borne(final ServerPlayer p) {
        staves.look(p);
        staves.write(p);
        return staves.data(p).or(() -> Optional.ofNullable(p.getItemInHand(InteractionHand.MAIN_HAND).get(CantripItems.STAFF.get())));
    }

    private int staff(final CommandContext<CommandSourceStack> c, final ServerPlayer p) {
        final Optional<StaffData> staff = borne(p);
        if (staff.isEmpty()) return fail(c, p.getGameProfile().getName() + " bears no staff and holds none");
        final List<Component> lines = new ArrayList<>(StaffLines.of(staff.get(), PartsValue.of(Cantrip.definitions())));
        final boolean attuned = staves.data(p).isPresent();
        lines.add(0, Component.translatable(attuned ? "cantrip.staff.yours" : "cantrip.staff.not_attuned"));
        if (attuned) for (int i = 0; i < Loadout.FACES; i++) {
            worlds.at(p.serverLevel()).battle().resolve(p.getUUID(), i).ifPresent(r -> lines.add(Component.literal((r.slot() + 1) + " " + stats(r)).withStyle(ChatFormatting.DARK_GRAY)));
        }
        staff.get().charges().spells().forEach((spell, s) -> lines.add(Component.translatable("cantrip.staff.spent", StaffLines.name("spell", spell), s.spent())));
        tell(c, lines);
        return (int) staff.get().faces().stream().filter(f -> !f.gem().isEmpty()).count();
    }

    /** Every number of a face's spell as the staff makes it, in the order of their names. */
    private static String stats(final ResolvedSpell r) {
        return r.stats().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e -> e.getKey().getPath() + " " + e.getValue().stripTrailingZeros().toPlainString())
                .collect(Collectors.joining(", "));
    }

    /** The creature looked at, as the server has it: what it is, what each element does to it now, its meter, its statuses. */
    private int target(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        final Aim.Ray ray = Aim.ray(p.level(), p, p.getEyePosition(), p.getLookAngle(), 64, Aim.ASSIST);
        if (ray.met().isEmpty()) return fail(c, "look at a creature within 64 blocks");
        final List<Component> lines = new ArrayList<>();
        for (final String l : worlds.at(p.serverLevel()).describe(ray.met().get().creature())) lines.add(Component.literal(l));
        lines.add(0, ray.met().get().creature().getDisplayName());
        tell(c, lines);
        return 1;
    }

    /** What the caller's last press came to on the server. */
    private static int last(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Optional<dev.acemagex.cantrip.cast.Casting.Last> l = Cantrip.casting().last(c.getSource().getPlayerOrException());
        if (l.isEmpty()) return fail(c, "no press of yours has come in yet");
        c.getSource().sendSuccess(() -> Component.literal("Face " + (l.get().asked().slot() + 1) + (l.get().asked().use() ? ", by right-click: " : ", by key: ")
                + l.get().answer().name().toLowerCase(java.util.Locale.ROOT) + (l.get().waits() > 0 ? ", " + l.get().waits() + " ticks to wait" : "") + ", " + l.get().hits()
                + " hits in it, " + l.get().micros() + " microseconds"), false);
        return 1;
    }

    /** What the engine's guards dropped in this level since it opened, or since the last reset. */
    private int budget(final CommandContext<CommandSourceStack> c, final boolean reset) {
        if (reset) worlds.at(c.getSource().getLevel()).battle().instruments().reset();
        c.getSource().sendSuccess(() -> Component.literal("Cantrip, this level: " + worlds.at(c.getSource().getLevel()).battle().instruments()), false);
        return 1;
    }

    private int charges(final CommandContext<CommandSourceStack> c, final boolean full) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        final Optional<StaffData> staff = borne(p);
        if (staff.isEmpty() || staves.data(p).isEmpty()) return fail(c, "you bear no attuned staff");
        if (full) {
            for (final ResourceLocation s : staves.of(p.getUUID()).state().keySet()) staves.of(p.getUUID()).respawn(s, 0, Defs.Respawn.ALL);
            staves.write(p);
            return 1;
        }
        // As dying does by an "empty" profile: each face's most is spent, and nothing more, so the first comes back in its time.
        for (int i = 0; i < Loadout.FACES; i++) {
            worlds.at(p.serverLevel()).battle().resolve(p.getUUID(), i).ifPresent(r -> staves.of(p.getUUID()).respawn(r.spell(), r.whole(StatDef.MAX_CHARGES, 0), Defs.Respawn.EMPTY));
        }
        staves.write(p);
        return 1;
    }
}
