package dev.acemagex.cantrip.test;

import static dev.acemagex.cantrip.test.StaffRows.slice;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.test.Rows.Row;
import dev.acemagex.cantrip.workshop.CuttingEntity;
import dev.acemagex.cantrip.workshop.CuttingMarks;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;

/** The cutting block on a real server: what lies on it, whose arc shows what, and what a cut costs. */
final class CutRows {

    private CutRows() {
    }

    static void add(final Map<String, Consumer<Row>> rows) {
        rows.put("cutting-raw", CutRows::raw);
        rows.put("cutting-gem", CutRows::gem);
        rows.put("cutting-two-players", CutRows::twoPlayers);
        rows.put("cutting-unknown", CutRows::unknown);
        rows.put("cutting-near", CutRows::near);
        rows.put("cutting-closed", CutRows::closed);
        rows.put("cutting-keep", CutRows::keep);
    }

    private static BlockPos place(final Row r) {
        final BlockPos at = r.floor.offset(0, 1, 2);
        r.level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.get(Cantrip.id("test_cutting_block")).defaultBlockState());
        return at;
    }

    private static CuttingEntity at(final Row r, final BlockPos at) {
        return (CuttingEntity) r.level.getBlockEntity(at);
    }

    /** Raw gems with something on them that another mod might have put there. */
    private static ItemStack gems(final int count, final String name) {
        final ItemStack s = new ItemStack(Items.AMETHYST_SHARD, count);
        if (!name.isEmpty()) s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return s;
    }

    private static Use use(final CuttingEntity block, final ServerPlayer p, final String part) {
        return new Use(p, new SurfaceId(Cantrip.id("cutting_block"), block.getBlockPos()), part, Use.Phase.PRESS);
    }

    private static Answer press(final SurfaceOwner owner, final Use use) {
        final Answer may = owner.mayUse(use);
        if (may.yes()) owner.used(use);
        owner.used(use.at(Use.Phase.END));
        return may;
    }

    /** A press on the mark of a cut, held to its end as Helve does it: asked again before it is done. */
    private static Answer cut(final Row r, final CuttingEntity block, final ServerPlayer p, final String spell) {
        final CuttingMarks arc = block.arc(p).orElseThrow(() -> new IllegalStateException("no arc for " + p.getScoreboardName()));
        final Use use = use(block, p, arc.part(slice(spell)).orElseThrow(() -> new IllegalStateException("no mark for " + spell)));
        final Answer may = arc.mayUse(use);
        if (!may.yes()) return may;
        r.check(arc.hold(use).ticks() >= 10, "a cut, which is final, is not held for");
        final int raw = block.raw().getCount();
        arc.used(use);
        r.equal(raw, block.raw().getCount(), "raw gems after a press that isn't held");
        final Answer still = arc.mayUse(use);
        if (still.yes()) arc.used(use.at(Use.Phase.HELD));
        arc.used(use.at(Use.Phase.END));
        return still;
    }

    private static void click(final Row r, final ServerPlayer p, final BlockPos at) {
        WorldRows.look(p, at.getCenter());
        p.gameMode.useItemOn(p, r.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
    }

    private static void hold(final ServerPlayer p, final ItemStack what) {
        p.setItemInHand(InteractionHand.MAIN_HAND, what);
    }

    // ---- the rows ------------------------------------------------------------------------------------------------------------

    private static void raw(final Row r) {
        final ServerPlayer p = r.player("cuttingraw").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r)).then(5, () -> {
            final CuttingEntity block = at(r, pos[0]);
            hold(p, new ItemStack(Items.STICK));
            click(r, p, pos[0]);
            r.check(block.raw().isEmpty() && !press(block.hands(), use(block, p, "raw")).yes(), "a stick is a raw gem");
            hold(p, gems(40, ""));
            click(r, p, pos[0]);
            r.equal(40, block.raw().getCount(), "raw gems laid with one click");
            r.check(p.getMainHandItem().isEmpty(), "raw gems left in the hand");
            hold(p, gems(30, ""));
            r.check(press(block.hands(), use(block, p, "raw")).yes(), "more of the same can't be added");
            r.equal(List.of(64, 6), List.of(block.raw().getCount(), p.getMainHandItem().getCount()), "a full stack there, and the rest in the hand");
            r.check(!press(block.hands(), use(block, p, "raw")).yes(), "a full stack takes more");
            hold(p, gems(3, "other"));
            click(r, p, pos[0]);
            r.equal(64, block.raw().getCount(), "raw gems after a click on the block with others in the hand");
            r.check(press(block.hands(), use(block, p, "raw")).yes(), "others can't be traded for them");
            r.equal(List.of(3, 64), List.of(block.raw().getCount(), p.getInventory().countItem(Items.AMETHYST_SHARD)), "those that were traded");
            p.getInventory().clearContent();
            r.check(press(block.hands(), use(block, p, "raw")).yes(), "an empty hand takes nothing back");
            r.equal(List.of(0, 3), List.of(block.raw().getCount(), p.getMainHandItem().getCount()), "the raw gems taken back");
        });
    }

    private static void gem(final Row r) {
        final ServerPlayer p = r.player("cuttinggem").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> {
            StationRows.know(p, "s1", "s7");
            pos[0] = place(r);
        }).then(5, () -> at(r, pos[0]).lay(gems(3, "flawed"))).then(6, () -> {
            final CuttingEntity block = at(r, pos[0]);
            r.check(cut(r, block, p, "s1").yes(), "a cut they know is refused");
            r.equal(List.of(2, 1), List.of(block.raw().getCount(), block.tray().getCount()), "raw gems and cut gems after one cut");
            r.equal(Optional.of(slice("s1")), CantripItems.spellOf(block.tray()), "the cut gem");
            r.check(block.tray().getItem() == StaffRows.gem("s1").getItem(), "the item is not its gem type's cut one");
            r.equal("flawed", block.tray().getHoverName().getString(), "what the raw gem had on it");
            final Answer other = cut(r, block, p, "s7");
            r.check(!other.yes() && other.reason().isPresent(), "another cut goes onto a tray that isn't free, or no reason is given");
            r.equal(2, block.raw().getCount(), "raw gems after a refusal");
            r.check(cut(r, block, p, "s1").yes(), "a second of the same cut is refused");
            r.equal(List.of(1, 2), List.of(block.raw().getCount(), block.tray().getCount()), "raw gems and cut gems after two cuts");
            hold(p, new ItemStack(Items.STICK));
            r.check(press(block.hands(), use(block, p, "tray")).yes(), "the cut gems can't be taken");
            r.equal(List.of(0, 2), List.of(block.tray().getCount(), p.getInventory().items.stream().filter(s -> CantripItems.spellOf(s).isPresent()).mapToInt(ItemStack::getCount).sum()), "the cut gems, taken");
            r.check(!press(block.hands(), use(block, p, "tray")).yes(), "an empty tray gives something");
            r.check(cut(r, block, p, "s7").yes(), "the other cut is refused though the tray is free");
            r.check(block.raw().isEmpty() && block.arc(p).isEmpty(), "an arc over no raw gems");
        });
    }

    private static void twoPlayers(final Row r) {
        final ServerPlayer a = r.player("cuttingone").player;
        final ServerPlayer b = r.player("cuttingtwo", 2, 0).player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> {
            StationRows.know(a, "s1");
            StationRows.know(b, "s1");
            pos[0] = place(r);
        }).then(5, () -> at(r, pos[0]).lay(gems(1, ""))).then(6, () -> {
            final CuttingEntity block = at(r, pos[0]);
            final CuttingMarks one = block.arc(a).orElseThrow();
            final CuttingMarks two = block.arc(b).orElseThrow();
            final Use ua = use(block, a, one.part(slice("s1")).orElseThrow());
            final Use ub = use(block, b, two.part(slice("s1")).orElseThrow());
            r.check(one.mayUse(ua).yes() && two.mayUse(ub).yes(), "one of them may not begin");
            one.used(ua);
            two.used(ub);
            one.used(ua.at(Use.Phase.HELD));
            two.used(ub.at(Use.Phase.HELD));
            r.equal(List.of(0, 1), List.of(block.raw().getCount(), block.tray().getCount()), "raw gems and cut gems after two cuts of the last one");
            r.check(!two.mayUse(ub).yes(), "a cut of nothing is allowed");
        });
    }

    private static void unknown(final Row r) {
        final ServerPlayer p = r.player("cuttingunknown").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> {
            StationRows.know(p, "s7");
            pos[0] = place(r);
        }).then(5, () -> at(r, pos[0]).lay(gems(2, ""))).then(6, () -> {
            final CuttingEntity block = at(r, pos[0]);
            final CuttingMarks arc = block.arc(p).orElseThrow();
            r.check(arc.part(slice("s1")).isEmpty(), "a cut they don't know stands there");
            r.equal(2, arc.size(), "marks: the cut they know, and one for what they don't");
            final String said = StandRows.say(arc.look(p, "mark_1").words().getFirst());
            r.equal("cantrip.codex.unknown(" + (Cantrip.definitions().cuts(slice("j1")).size() - 1) + ")", said, "the last mark, for one who knows one of the gem's cuts");
            r.check(!press(arc, use(block, p, "mark_1")).yes(), "the last mark does something");
            r.check(!block.cut(p, slice("s1")) && block.raw().getCount() == 2, "a cut they don't know, asked for past the arc");
            StationRows.know(p, "s1", "s7");
        }).then(6, () -> {
            r.check(at(r, pos[0]).arc(p).orElseThrow().part(slice("s1")).isPresent(), "a cut learned beside the block doesn't come up");
            StationRows.know(p);
        }).then(6, () -> r.equal(1, at(r, pos[0]).arc(p).orElseThrow().size(), "marks for one who knows none"));
    }

    private static void near(final Row r) {
        final ServerPlayer p = r.player("cuttingnear").player;
        final ServerPlayer far = r.player("cuttingfar", 12, 0).player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> pos[0] = place(r)).then(5, () -> at(r, pos[0]).lay(gems(2, ""))).then(6, () -> {
            r.check(at(r, pos[0]).arc(p).isPresent(), "one who stands there has no arc");
            r.check(at(r, pos[0]).arc(far).isEmpty(), "one twelve blocks off has an arc");
            p.teleportTo(p.getX() + 14, p.getY(), p.getZ());
            far.teleportTo(pos[0].getX() + 0.5, far.getY(), pos[0].getZ() + 2.5);
        }).then(6, () -> {
            r.check(at(r, pos[0]).arc(p).isEmpty(), "the arc stays for one who has gone");
            r.check(at(r, pos[0]).arc(far).isPresent(), "one who has come has no arc");
        });
    }

    private static void closed(final Row r) {
        final ServerPlayer p = r.player("cuttingclosed").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> {
            StationRows.know(p, "s1");
            pos[0] = place(r);
        }).then(5, () -> at(r, pos[0]).lay(gems(3, ""))).then(6, () -> {
            final CuttingEntity block = at(r, pos[0]);
            r.check(cut(r, block, p, "s1").yes(), "a cut they know is refused");
            StandRows.guarded = pos[0];
            try {
                r.check(!cut(r, block, p, "s1").yes() && !block.cut(p, slice("s1")), "a gem is cut where somebody guards the land");
                hold(p, gems(5, ""));
                click(r, p, pos[0]);
                r.check(!press(block.hands(), use(block, p, "raw")).yes(), "raw gems are laid where somebody guards the land");
                hold(p, ItemStack.EMPTY);
                for (final String part : List.of("raw", "tray")) r.check(!press(block.hands(), use(block, p, part)).yes(), "the gems at " + part + " are taken where somebody guards the land");
            } finally {
                StandRows.guarded = null;
            }
            r.equal(List.of(2, 1), List.of(block.raw().getCount(), block.tray().getCount()), "the gems nobody could touch");
            r.check(cut(r, block, p, "s1").yes(), "a gem can't be cut where it is allowed");
        });
    }

    private static void keep(final Row r) {
        final ServerPlayer p = r.player("cuttingkeep").player;
        final BlockPos[] pos = new BlockPos[1];
        r.then(5, () -> {
            StationRows.know(p, "s1");
            pos[0] = place(r);
        }).then(5, () -> at(r, pos[0]).lay(gems(4, "flawed"))).then(6, () -> {
            final BlockPos at = pos[0];
            final CuttingEntity block = at(r, at);
            r.check(cut(r, block, p, "s1").yes(), "a cut they know is refused");
            for (final Direction side : Direction.values()) r.check(r.level.getCapability(Capabilities.ItemHandler.BLOCK, at, side) == null, "a hopper reaches it");
            final CuttingEntity other = new CuttingEntity(at, r.level.getBlockState(at));
            other.loadWithComponents(block.saveWithoutMetadata(r.level.registryAccess()), r.level.registryAccess());
            r.check(ItemStack.matches(block.raw(), other.raw()) && other.raw().getCount() == 3, "the raw gems are not the same, saved and read");
            r.check(ItemStack.matches(block.tray(), other.tray()) && !other.tray().isEmpty(), "the cut gem is not the same, saved and read");
            r.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            final List<ItemEntity> ground = r.level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(5));
            r.equal(4, ground.stream().mapToInt(e -> e.getItem().getCount()).sum(), "gems on the ground when it is broken");
            ground.forEach(Entity::discard);
            r.check(HelveApi.surfaces().get(r.level, new SurfaceId(Cantrip.id("cutting_block"), at)).isEmpty(), "its parts are there still");
        });
    }
}
