package dev.acemagex.dwindle.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.Trial;
import dev.acemagex.dwindle.rules.Flood;
import dev.acemagex.dwindle.tiny.Rough;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.slf4j.Logger;

/** The rows about tiny blocks: the two houses of the trial, lived in. Test only. */
final class CellRows {

    private static final Logger LOG = LogUtils.getLogger();

    private CellRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("tiny-house", CellRows::house);
        rows.put("tiny-kept", CellRows::kept);
        rows.put("tiny-cost", CellRows::cost);
    }

    /**
     * These rows are done in the tick they begin in, while the game still makes the land round their plots. A server that is stopped then
     * never ends: it waits in a loop for a chunk that only the same thread could finish.
     */
    private static void ends(final Scene s) {
        s.later(60, s::ok);
    }

    // ---- lived in ---------------------------------------------------------------------------------------------------

    /** Both houses are set down by one word, and work for whoever is tiny; a large hand only breaks them. */
    private static void house(final Scene s) {
        final ServerPlayer p = s.who.player();
        sets(s);
        s.near(p.getScale(), Scene.TINY, 1e-6, "the size");
        s.isAt(s.level, Vec3.atBottomCenterOf(s.at).add(0, 1 / 16.0, 0), 1e-6, "on the lawn before the houses");
        // looking south, the left is east
        final BlockPos coarse = s.at.offset(1, 0, 1);
        final BlockPos fine = s.at.offset(-1, 0, 1);
        s.check(TinyBlock.in(s.level, coarse).side() == TinyCells.COARSE && TinyBlock.in(s.level, fine).side() == TinyCells.FINE, "the coarse house stands on the left and the fine one on the right");
        for (final BlockPos in : List.of(coarse, fine)) {
            door(s, in);
            lever(s, in);
            ladder(s, in);
            chest(s, in);
        }
        s.check(!p.gameMode.destroyBlock(coarse), "a tiny hand breaks a whole block of them");
        s.check(s.types("dwindle grow @") == 1, "they can't grow in a tiny house");
        s.bigAndFree();
        s.isAt(s.level, Vec3.atBottomCenterOf(s.at).add(0, 1 / 16.0, 0), 1e-6, "back on the lawn, grown");
        final int door = only(s, coarse, lower());
        final BlockState was = TinyBlock.in(s.level, coarse).state(door);
        p.gameMode.useItemOn(p, s.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(foot(TinyBlock.in(s.level, coarse), coarse, door), Direction.UP, coarse, false));
        s.check(TinyBlock.in(s.level, coarse).state(door) == was, "a large hand moves a tiny door");
        // so far from the spawn the game lists no entities, so they are counted as they come into the world
        final List<ItemEntity> fell = new ArrayList<>();
        final Consumer<EntityJoinLevelEvent> sees = e -> {
            if (e.getEntity() instanceof ItemEntity i && i.getItem().is(Items.DIAMOND)) fell.add(i);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, sees);
        try {
            s.check(p.gameMode.destroyBlock(coarse), "a large hand can't break them");
        } finally {
            NeoForge.EVENT_BUS.unregister(sees);
        }
        s.check(fell.size() == 1 && new AABB(coarse).contains(fell.getFirst().position()), "of what lay in the tiny chest there fell out " + fell);
        final int gone = s.types("execute as @ run dwindle trial away");
        s.check(gone == 5, gone + " of the other 5 are taken away");
        for (final BlockPos b : BlockPos.betweenClosed(s.at.offset(-2, 0, -1), s.at.offset(2, 1, 2))) s.check(s.level.getBlockState(b).isAir(), "something is left at " + b.toShortString());
        ends(s);
    }

    private static void sets(final Scene s) {
        s.check(s.types("execute as @ run dwindle trial") == 1, "the command sets the houses down");
    }

    /** Shut it stops them, and open it lets them in. */
    private static void door(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final TinyCells c = TinyBlock.in(s.level, in);
        final double one = 1.0 / c.side();
        final int door = only(s, in, lower());
        final Direction inward = c.state(door).getValue(DoorBlock.FACING);
        final Vec3 before = foot(c, in, door).relative(inward, -1.2 * one);
        final Vec3 inside = foot(c, in, door).relative(inward, 1.5 * one);
        s.stands(s.level, before);
        p.move(MoverType.SELF, inside.subtract(before));
        s.check(p.position().distanceTo(inside) > one, "a shut door of 1/" + c.side() + " stops nobody");
        s.stands(s.level, before);
        clicks(s, in, door);
        s.check(TinyBlock.in(s.level, in).state(door).getValue(DoorBlock.OPEN), "the door of 1/" + c.side() + " stays shut");
        p.move(MoverType.SELF, inside.subtract(before));
        s.isAt(s.level, inside, 0.1 * one, "through the open door of 1/" + c.side());
        s.check(s.level.noCollision(p), "they stand in something inside");
    }

    private static void lever(final Scene s, final BlockPos in) {
        final TinyCells c = TinyBlock.in(s.level, in);
        final int lever = only(s, in, b -> b.getBlock() instanceof LeverBlock);
        final int lamp = only(s, in, b -> b.getBlock() instanceof RedstoneLampBlock);
        final double one = 1.0 / c.side();
        s.check(!c.state(lamp).getValue(RedstoneLampBlock.LIT), "the lamp is lit before anybody comes");
        s.stands(s.level, foot(c, in, lever).add(0, -one, 0).relative(c.state(lever).getValue(LeverBlock.FACING), one));
        clicks(s, in, lever);
        s.check(TinyBlock.in(s.level, in).state(lamp).getValue(RedstoneLampBlock.LIT), "the lever of 1/" + c.side() + " lights no lamp");
        s.near(s.level.getBlockState(in).getValue(TinyBlock.LIGHT), 4, 0, "the light that it gives to the garden");
    }

    private static void ladder(final Scene s, final BlockPos in) {
        final TinyCells c = TinyBlock.in(s.level, in);
        final int ladder = c.where(b -> b.getBlock() instanceof LadderBlock)[0];
        final Vec3 foot = foot(c, in, ladder);
        s.stands(s.level, foot);
        s.check(Rough.hangs(s.who.player()), "they hold on to no ladder of 1/" + c.side());
        s.stands(s.level, foot.relative(c.state(ladder).getValue(LadderBlock.FACING), 1.0 / c.side()));
        s.check(!Rough.hangs(s.who.player()), "they hold on to a ladder of 1/" + c.side() + " from a step away");
        climbs(s, foot, c.state(ladder).getValue(LadderBlock.FACING).getOpposite(), 1.0 / c.side());
    }

    /**
     * With the key for forward held, and nothing else, one comes up the ladder and onto the loft. A player's own computer moves them, so
     * here each tick is worked out as it does it: a push ahead, a push up at the ladder, and the fall.
     */
    private static void climbs(final Scene s, final Vec3 foot, final Direction ahead, final double one) {
        final ServerPlayer p = s.who.player();
        final double loft = foot.y + 5 * one;
        s.stands(s.level, foot.relative(ahead, -one));
        double most = 0;
        double on = 0;
        double up = 0;
        int n = 0;
        while (n++ < 300 && !(p.onGround() && p.getY() > loft - 0.5 * one)) {
            on = (on + 0.02 * Body.push(p)) * 0.91;
            p.move(MoverType.SELF, Vec3.atLowerCornerOf(ahead.getNormal()).scale(on).add(0, up, 0));
            if (p.horizontalCollision) on = 0;
            if (p.verticalCollision) up = 0;
            if (p.horizontalCollision && Rough.hangs(p)) up = Body.climbs(p, 0.2);
            up = (up - p.getAttributeValue(Attributes.GRAVITY)) * 0.98;
            most = Math.max(most, p.getY());
        }
        s.near(p.getY(), loft, 0.01 * one, "on the loft of 1/" + Math.round(1 / one) + " after " + n + " ticks, " + (most - foot.y) / one + " blocks up at the most: the height");
    }

    private static void chest(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final TinyCells c = TinyBlock.in(s.level, in);
        final int chest = c.where(b -> b.getBlock() instanceof ChestBlock)[0];
        s.stands(s.level, foot(c, in, chest).relative(c.state(chest).getValue(ChestBlock.FACING), 1.2 / c.side()));
        clicks(s, in, chest);
        s.check(p.containerMenu instanceof ChestMenu, "the chest of 1/" + c.side() + " doesn't open");
        ((ChestMenu) p.containerMenu).getContainer().setItem(3, new ItemStack(Items.DIAMOND));
        p.closeContainer();
        clicks(s, in, chest);
        s.check(p.containerMenu instanceof ChestMenu again && again.getContainer().getItem(3).is(Items.DIAMOND), "the chest is empty when it is opened again");
        p.closeContainer();
    }

    private static Predicate<BlockState> lower() {
        return b -> b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
    }

    private static int only(final Scene s, final BlockPos in, final Predicate<BlockState> kind) {
        final int[] all = TinyBlock.in(s.level, in).where(kind);
        s.check(all.length == 1, "there are " + all.length + " of what there should be one of");
        return all[0];
    }

    /** The middle of a tiny block's underside, in the world. */
    private static Vec3 foot(final TinyCells c, final BlockPos in, final int cell) {
        return Vec3.atLowerCornerOf(in).add(Vec3.atBottomCenterOf(c.place(cell)).scale(1.0 / c.side()));
    }

    /** Aims at a tiny block as the crosshair does, and uses it. */
    private static void clicks(final Scene s, final BlockPos in, final int cell) {
        final ServerPlayer p = s.who.player();
        final TinyCells c = TinyBlock.in(s.level, in);
        final Vec3 middle = c.state(cell).getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds().getCenter();
        final Vec3 at = Vec3.atLowerCornerOf(in).add(Vec3.atLowerCornerOf(c.place(cell)).add(middle).scale(1.0 / c.side()));
        final Vec3 eye = p.getEyePosition();
        final BlockHitResult hit = s.level.clip(new ClipContext(eye, eye.add(at.subtract(eye).scale(1.5)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        s.check(hit.getBlockPos().equals(in) && TinyBlock.at(c, hit).equals(c.place(cell)), "they aim at " + c.state(cell) + " and meet " + hit.getType() + " " + hit.getBlockPos().toShortString()
                + (hit.getBlockPos().equals(in) ? " " + c.state(c.index(TinyBlock.at(c, hit).getX(), TinyBlock.at(c, hit).getY(), TinyBlock.at(c, hit).getZ())) : ""));
        final InteractionResult came = p.gameMode.useItemOn(p, s.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        s.check(came.consumesAction(), "nothing comes of a click on " + c.state(cell));
    }

    // ---- kept -------------------------------------------------------------------------------------------------------

    /** Saved and read again they are the same, what can't be read is nothing, and what lies in a chest is told to nobody. */
    private static void kept(final Scene s) {
        final HolderLookup.Provider all = s.level.registryAccess();
        sets(s);
        for (final BlockPos in : List.of(s.at.offset(1, 0, 1), s.at.offset(-1, 0, 1))) {
            chest(s, in);
            final TinyBlockEntity here = (TinyBlockEntity) s.level.getBlockEntity(in);
            final TinyCells c = here.cells();
            final CompoundTag tag = here.saveWithFullMetadata(all);
            final BlockEntity again = BlockEntity.loadStatic(in, s.level.getBlockState(in), tag.copy(), all);
            s.check(again instanceof TinyBlockEntity t && same(t.cells(), c), "other tiny blocks are read than were saved");
            s.check(again.saveWithFullMetadata(all).equals(tag) && tag.toString().contains("minecraft:diamond"), "what lies in the chest isn't saved");
            s.check(!here.getUpdateTag(all).toString().contains("minecraft:diamond"), "everybody is told what lies in the chest");
            s.check(same(c.turned(Rotation.CLOCKWISE_90).turned(Rotation.CLOCKWISE_180).turned(Rotation.CLOCKWISE_90), c), "turned all the way round they are others");
            c.save().getLongArray("cells")[0] ^= -1;
            s.check(same(t(again).cells(), c), "whoever writes into what was saved writes into the block");
            final CompoundTag odd = c.save();
            odd.getList("states", Tag.TAG_COMPOUND).getCompound(1).putString("Name", "No Such Name");
            s.check(TinyCells.load(odd, all).state(c.where(b -> b == c.states().get(1))[0]).isAir(), "a block with an odd name is read as something");
            final CompoundTag bad = c.save();
            bad.putLongArray("cells", new long[] {1, 2, 3});
            s.check(TinyCells.load(bad, all) == TinyCells.NONE, "cells of a wrong number are read");
            // as rain, water and creatures see it
            s.check(s.level.getBlockState(in).blocksMotion(), "water washes them away");
        }
        s.check(!TinyCells.NONE.outline().isEmpty(), "where nothing can be read nobody can break the block");
        looks(s);
        copied(s);
        s.check(s.types("execute as @ run dwindle trial away") == 5, "not all other five are taken away");
        s.bigAndFree();
        s.check(s.who.player().position().distanceTo(Vec3.atBottomCenterOf(s.at)) < 2, "grown where the house was they are at " + s.who.player().position());
        ends(s);
    }

    private static TinyBlockEntity t(final BlockEntity b) {
        return (TinyBlockEntity) b;
    }

    /** Out of the grass one stands in one sees what is behind it, and not back into what one has left. */
    private static void looks(final Scene s) {
        final BlockState[] all = new BlockState[16 * 16 * 16];
        all[0] = Blocks.SHORT_GRASS.defaultBlockState();
        all[3] = Blocks.STONE.defaultBlockState();
        all[5] = Blocks.POPPY.defaultBlockState();
        final TinyCells c = TinyCells.of(16, all);
        final double one = 1 / 16.0;
        final BlockHitResult past = c.outline().clip(new Vec3(0.5 * one, 0.5 * one, 0.5 * one), new Vec3(1, 0.5 * one, 0.5 * one), BlockPos.ZERO);
        s.check(past != null && !past.isInside() && Math.abs(past.getLocation().x - 3 * one) < 1e-9, "out of the grass one sees " + (past == null ? "nothing" : past.getLocation()));
        final BlockHitResult into = c.outline().clip(new Vec3(2 * one, 0.5 * one, 0.5 * one), new Vec3(0, 0.5 * one, 0.5 * one), BlockPos.ZERO);
        s.check(into != null && into.getLocation().x < one, "from without the grass can't be aimed at");
        s.check(c.outline().clip(new Vec3(3.5 * one, one, 0.5 * one), new Vec3(3.5 * one, 1, 0.5 * one), BlockPos.ZERO) == null, "a look up from the top meets what lies below");
        for (final int plant : new int[] {0, 5}) s.near(TinyCells.outline(all[plant]).bounds().getCenter().x, 0.5, 1e-9, "the middle of " + all[plant]);
    }

    /** Carried elsewhere by the game's own command, a chest keeps what lies in it, and nothing falls out as well. */
    private static void copied(final Scene s) {
        final BlockPos from = s.at.offset(1, 0, 1);
        final BlockPos to = s.at.offset(1, 3, 1);
        final List<ItemEntity> fell = new ArrayList<>();
        final Consumer<EntityJoinLevelEvent> sees = e -> {
            if (e.getEntity() instanceof ItemEntity i) fell.add(i);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, sees);
        try {
            final String at = from.getX() + " " + from.getY() + " " + from.getZ();
            s.check(s.types("clone " + at + " " + at + " " + to.getX() + " " + to.getY() + " " + to.getZ() + " replace move") == 1, "the command moves no block of them");
        } finally {
            NeoForge.EVENT_BUS.unregister(sees);
        }
        s.check(fell.isEmpty() && t(s.level.getBlockEntity(to)).saveWithFullMetadata(s.level.registryAccess()).toString().contains("minecraft:diamond"), "moved, there fell out " + fell);
        s.check(s.level.getBlockState(from).isAir(), "moved, it stands in both places");
        s.level.removeBlock(to, false);
    }

    private static boolean same(final TinyCells a, final TinyCells b) {
        if (a.side() != b.side()) return false;
        for (int i = 0; i < a.size(); i++) if (a.state(i) != b.state(i)) return false;
        return true;
    }

    // ---- what they cost ---------------------------------------------------------------------------------------------

    /** Writes down what a real block full of houses costs of either size: one of sixteenths, or four of thirty-seconds. */
    private static void cost(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos in = s.at.offset(2, 0, 2);
        s.types("dwindle @");
        for (final int side : new int[] {TinyCells.COARSE, TinyCells.FINE}) {
            Trial.village(s.level, in, side, 1);
            final TinyCells c = TinyBlock.in(s.level, in);
            final StringBuilder says = new StringBuilder("1/" + side + ": " + c.states().size() + " kinds, " + c.bytes() + " bytes, packed " + packed(c.save()));
            says.append("; shape us ").append(micros(20, () -> c.with(Map.of()).body()));
            says.append("; outline us ").append(micros(20, () -> c.with(Map.of()).outline()));
            says.append("; light us ").append(micros(50, () -> Flood.day(side, c.dark())));
            says.append("; one change us ").append(micros(50, () -> c.with(Map.of(0, c.state(0)))));
            final Vec3 lawn = Vec3.atLowerCornerOf(in).add(0.03, 1 / 16.0, 0.03);
            s.stands(s.level, lawn);
            says.append("; tiny step us ").append(micros(2000, () -> {
                p.setPos(lawn);
                p.move(MoverType.SELF, new Vec3(0.02, -0.01, 0.02));
            }));
            says.append("; tiny room us ").append(micros(2000, () -> s.level.noCollision(p, p.getBoundingBox())));
            final AABB big = new AABB(in.getX() + 0.2, in.getY() + 0.9, in.getZ() + 0.2, in.getX() + 0.8, in.getY() + 2.7, in.getZ() + 0.8);
            says.append("; large room us ").append(micros(200, () -> s.level.noCollision(null, big)));
            final Vec3 far = Vec3.atLowerCornerOf(in).add(-0.5, 0.35, 0.3);
            says.append("; look us ").append(micros(2000, () -> s.level.clip(new ClipContext(far, far.add(3, -0.1, 0.4), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p))));
            LOG.info("[dwindle-test] tiny-cost {}", says);
        }
        ends(s);
    }

    /** The middle one of so many times, after as many to warm up. */
    private static String micros(final int times, final Runnable what) {
        for (int i = 0; i < times; i++) what.run();
        final long[] took = new long[times];
        for (int i = 0; i < times; i++) {
            final long from = System.nanoTime();
            what.run();
            took[i] = System.nanoTime() - from;
        }
        Arrays.sort(took);
        return String.format(Locale.ROOT, "%.1f (worst %.1f)", took[times / 2] / 1000.0, took[times - 1] / 1000.0);
    }

    private static int packed(final CompoundTag tag) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            NbtIo.writeCompressed(tag, out);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.size();
    }
}
