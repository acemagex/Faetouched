package dev.acemagex.cantrip.staff;

import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.MakeSettings.Op;
import dev.acemagex.cantrip.station.Cutting;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Subject;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * The five outcomes that make magic things [contract 7.3], for a pack's own files: a stint's yield, a loot table, a machine.
 * Four work on the stacks about to be given, one on the acting player.
 *
 * <p>What is for good is never made over: a finished staff's frame and wood, a face's glyph, an enchantment, a cut. An outcome
 * that is refused changes nothing, hands back what it was to work on, and tells the acting player why. A mistake in the file
 * itself (a part no file defines, no staff to work on) is said in the log, once.
 */
public final class Making implements Outcome {

    private static final Logger LOG = LogUtils.getLogger();

    private final Op op;
    private final MakeSettings set;
    private final JsonObject source;
    private final Set<String> told = new HashSet<>();

    private Making(final Op op, final MakeSettings set, final JsonObject source) {
        this.op = op;
        this.set = set;
        this.source = source;
    }

    public static void registerHeddle(final RegisterHeddleEvent e) {
        e.outcome(Cantrip.id("make_staff"), (settings, reader) -> MakeSettings.read(Op.MAKE_STAFF, settings, reader).map(s -> new Making(Op.MAKE_STAFF, s, settings)));
        e.outcome(Cantrip.id("carve_glyph"), (settings, reader) -> MakeSettings.read(Op.CARVE_GLYPH, settings, reader).map(s -> new Making(Op.CARVE_GLYPH, s, settings)));
        e.outcome(Cantrip.id("enchant_staff"), (settings, reader) -> MakeSettings.read(Op.ENCHANT_STAFF, settings, reader).map(s -> new Making(Op.ENCHANT_STAFF, s, settings)));
        e.outcome(Cantrip.id("cut_gem"), (settings, reader) -> MakeSettings.read(Op.CUT_GEM, settings, reader).map(s -> new Making(Op.CUT_GEM, s, settings)));
        e.outcome(Cantrip.id("learn_spell"), (settings, reader) -> MakeSettings.read(Op.LEARN_SPELL, settings, reader).map(s -> new Making(Op.LEARN_SPELL, s, settings)));
    }

    @Override
    public JsonObject source() {
        return source;
    }

    @Override
    public void apply(final RuleContext ctx, final Outputs outputs) {
        final Definitions defs = Cantrip.definitions();
        switch (op) {
            case MAKE_STAFF -> {
                if (!there(defs.frames().containsKey(set.part()), "frame", set.part())) return;
                if (set.wood().isPresent() && !there(defs.woods().containsKey(set.wood().get()), "wood", set.wood().get())) return;
                final Optional<ResourceLocation> wood = set.log().isPresent() ? wood(defs, ctx, set.log().get()) : set.wood();
                staves(ctx, outputs, staff -> StaffEdits.make(staff, set.part(), wood));
            }
            case CARVE_GLYPH -> {
                if (there(defs.glyphs().containsKey(set.part()), "glyph", set.part())) staves(ctx, outputs, staff -> carve(ctx, staff));
            }
            case ENCHANT_STAFF -> {
                if (there(defs.enchantments().containsKey(set.part()), "enchantment", set.part())) staves(ctx, outputs, staff -> StaffEdits.enchant(staff, set.part()));
            }
            case CUT_GEM -> cut(defs, ctx, outputs);
            case LEARN_SPELL -> learn(defs, ctx);
        }
    }

    // ---- staves ----

    /** A change that is made or refused: the staff as it is then, or why not. */
    @FunctionalInterface
    private interface Change {
        Either<StaffData, Component> on(StaffData staff);
    }

    private Either<StaffData, Component> carve(final RuleContext ctx, final StaffData staff) {
        if (set.face().isEmpty()) return StaffEdits.carve(staff, OptionalInt.empty(), set.part());
        final double face = set.face().get().value(ctx);
        final OptionalInt slot = MakeSettings.slot(face);
        if (slot.isEmpty()) {
            warn("its \"face\" came to " + face + ", which is none of a staff's: nothing is carved");
            return Either.left(staff);
        }
        return StaffEdits.carve(staff, slot, set.part());
    }

    private void staves(final RuleContext ctx, final Outputs outputs, final Change change) {
        final List<ItemStack> items = outputs.items();
        final Predicate<ItemStack> staff = s -> s.getItem() instanceof StaffItem;
        if (set.from().isPresent()) {
            final Optional<ItemStack> worked = taken(ctx, set.from().get(), staff, "a staff");
            final OptionalInt at = first(items, staff, "a staff");
            if (worked.isEmpty() || at.isEmpty()) return;
            // the worked staff itself comes back, changed or not: refused, its gems and its charges are not lost with it
            final ItemStack out = worked.get().copy();
            changed(ctx, out, change).ifPresent(d -> out.set(CantripItems.STAFF.get(), d));
            items.set(at.getAsInt(), out);
            return;
        }
        if (first(items, staff, "a staff").isEmpty()) return;
        for (int i = 0; i < items.size(); i++) {
            if (!staff.test(items.get(i))) continue;
            final ItemStack out = items.get(i).copy();
            final Optional<StaffData> next = changed(ctx, out, change);
            if (next.isEmpty()) continue;
            out.set(CantripItems.STAFF.get(), next.get());
            items.set(i, out);
        }
    }

    private Optional<StaffData> changed(final RuleContext ctx, final ItemStack stack, final Change change) {
        final StaffData was = stack.getOrDefault(CantripItems.STAFF.get(), StaffData.BARE);
        final Either<StaffData, Component> to = change.on(was);
        to.ifRight(why -> tell(ctx, why));
        return to.left().filter(d -> d != was);                                          // the same one: nothing was done, so nothing is written
    }

    /** The wood whose file names this subject's log; none for a log no wood has, as a staff of plain wood is one too. */
    private Optional<ResourceLocation> wood(final Definitions defs, final RuleContext ctx, final String name) {
        final Optional<Subject> s = ctx.subject(name);
        final Optional<Block> log = s.flatMap(Subject::blockState).map(BlockState::getBlock)
                .or(() -> s.flatMap(Subject::item).map(ItemStack::getItem).filter(i -> i instanceof BlockItem).map(i -> ((BlockItem) i).getBlock()));
        if (log.isEmpty()) {
            warn("there is no log named \"" + name + "\" in what it was asked about: the staff is of plain wood");
            return Optional.empty();
        }
        final ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.get());
        return defs.woods().values().stream().filter(w -> w.logs().ids().contains(id)
                || w.logs().tag().filter(t -> log.get().builtInRegistryHolder().is(TagKey.create(Registries.BLOCK, t))).isPresent()).map(Defs.Wood::id).findFirst();
    }

    // ---- gems and cuts ----

    private void cut(final Definitions defs, final RuleContext ctx, final Outputs outputs) {
        final Optional<Defs.Gem> type = gem(defs);
        if (type.isEmpty()) return;
        final List<ItemStack> items = outputs.items();
        final Predicate<ItemStack> raw = s -> WornCurios.names(type.get().raw(), s);
        final boolean may = !set.known() || ctx.actor().filter(p -> CantripItems.CASTER.get(p).known().contains(set.part())).isPresent();
        if (set.from().isPresent()) {
            final Predicate<ItemStack> cut = s -> type.get().cut().equals(BuiltInRegistries.ITEM.getKey(s.getItem()));
            final Optional<ItemStack> worked = taken(ctx, set.from().get(), raw, "a raw gem of " + type.get().id());
            final OptionalInt at = first(items, cut, type.get().cut().toString());
            if (worked.isEmpty() || at.isEmpty()) return;
            final int count = items.get(at.getAsInt()).getCount();
            items.set(at.getAsInt(), (may ? Cutting.cut(defs, worked.get(), set.part()) : worked.get()).copyWithCount(count));
        } else {
            if (first(items, raw, "a raw gem of " + type.get().id()).isEmpty()) return;
            for (int i = 0; may && i < items.size(); i++) {
                if (raw.test(items.get(i))) items.set(i, Cutting.cut(defs, items.get(i), set.part()).copyWithCount(items.get(i).getCount()));
            }
        }
        if (!may) tell(ctx, Component.translatable("cantrip.make.unknown_cut", StaffLines.name("spell", set.part())));
    }

    private void learn(final Definitions defs, final RuleContext ctx) {
        if (gem(defs).isEmpty() || !(ctx.actor().orElse(null) instanceof ServerPlayer p)) return;
        final Set<ResourceLocation> known = new TreeSet<>(CantripItems.CASTER.get(p).known());
        final boolean fresh = known.add(set.part());
        if (fresh) CantripItems.CASTER.update(p, c -> c.withKnown(known));
        tell(ctx, Component.translatable(fresh ? "cantrip.learned" : "cantrip.learned.already", StaffLines.name("spell", set.part())));
    }

    /** The gem type the spell is a cut of. */
    private Optional<Defs.Gem> gem(final Definitions defs) {
        final Optional<Defs.Gem> type = Optional.ofNullable(defs.spells().get(set.part())).flatMap(Defs.Spell::gem).map(defs.gems()::get);
        there(type.isPresent(), "gem's cut", set.part());
        return type;
    }

    // ---- what goes wrong ----

    private Optional<ItemStack> taken(final RuleContext ctx, final String name, final Predicate<ItemStack> fits, final String what) {
        final Optional<ItemStack> s = ctx.subject(name).flatMap(Subject::item).filter(fits);
        if (s.isEmpty()) warn("\"" + name + "\" is not " + what + " in what it was asked about: nothing is done");
        return s;
    }

    private OptionalInt first(final List<ItemStack> items, final Predicate<ItemStack> fits, final String what) {
        for (int i = 0; i < items.size(); i++) if (fits.test(items.get(i))) return OptionalInt.of(i);
        warn("nothing that is given is " + what + ": nothing is done");
        return OptionalInt.empty();
    }

    /** Parts are read after rules may be, so a name no file has is told where it is used. */
    private boolean there(final boolean known, final String kind, final ResourceLocation id) {
        if (!known) warn(id + " is no " + kind + ": nothing is done");
        return known;
    }

    private void warn(final String why) {
        if (told.add(why)) LOG.warn("Cantrip: cantrip:{}: {}", op.path, why);
    }

    private static void tell(final RuleContext ctx, final Component what) {
        if (ctx.actor().orElse(null) instanceof ServerPlayer p) p.displayClientMessage(what, true);
    }
}
