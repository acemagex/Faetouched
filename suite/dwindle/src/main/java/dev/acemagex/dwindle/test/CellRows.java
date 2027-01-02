package dev.acemagex.dwindle.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.cells.House;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyItem;
import dev.acemagex.dwindle.rules.Flood;
import dev.acemagex.dwindle.tiny.Rough;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.slf4j.Logger;

/** The rows about tiny blocks: the house and its small furniture, lived in. Test only. */
final class CellRows {

    private static final Logger LOG = LogUtils.getLogger();
    /** A tiny block, in the world. */
    static final double ONE = 1.0 / TinyCells.SIDE;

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
    static void ends(final Scene s) {
        s.later(60, s::ok);
    }

    // ---- lived in ---------------------------------------------------------------------------------------------------

    /** The house is set down by one word, and its furniture works for whoever is tiny; a large hand only breaks it. */
    private static void house(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos in = sets(s);
        s.near(p.getScale(), Scene.TINY, 1e-6, "the size");
        s.isAt(s.level, Vec3.atBottomCenterOf(s.at).add(0, ONE, 0), 1e-6, "in the garden before the house");
        s.near(s.level.getBlockState(in).getValue(TinyBlock.LIGHT), 4, 0, "the light that its lanterns give to the large world");
        door(s, in);
        lever(s, in);
        candle(s, in);
        ladder(s, in);
        chest(s, in);
        final int door = some(s, in, 2, lower())[0];
        final BlockState was = TinyBlock.in(s.level, in).state(door);
        // on the middle of a leaf, from the garden
        final BlockHitResult leaf = new BlockHitResult(world(in, door, was.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds().getCenter()), was.getValue(DoorBlock.FACING).getOpposite(), in, false);
        for (final boolean open : new boolean[] {true, false}) {
            p.gameMode.useItemOn(p, s.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, leaf);
            s.check(TinyBlock.in(s.level, in).state(door).getValue(DoorBlock.OPEN) == open, "the click that is tried with a large hand does nothing for a tiny one");
        }
        s.check(!p.gameMode.destroyBlock(in), "a tiny hand breaks a whole block of them");
        s.check(s.types("dwindle grow @") == 1, "they can't grow in a tiny house");
        s.bigAndFree();
        s.isAt(s.level, Vec3.atBottomCenterOf(s.at).add(0, ONE, 0), 1e-6, "back in the garden, grown");
        p.gameMode.useItemOn(p, s.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, leaf);
        s.check(TinyBlock.in(s.level, in).state(door) == was, "a large hand moves a tiny door");
        final List<ItemEntity> fell = falls(() -> {
            s.check(p.gameMode.destroyBlock(in), "a large hand can't break them");
        });
        s.check(fell.size() == 1 && fell.getFirst().getItem().is(TinyItem.ITEM) && new AABB(in).contains(fell.getFirst().position()), "of the house there fell " + fell);
        s.check(s.types("execute as @ run dwindle house away") == 1, "the garden isn't taken away");
        for (final BlockPos b : BlockPos.betweenClosed(s.at.offset(-2, 0, -2), s.at.offset(2, 1, 2))) s.check(s.level.getBlockState(b).isAir(), "something is left at " + b.toShortString());
        ends(s);
    }

    /** Sets the house down, and gives back where it stands. */
    static BlockPos sets(final Scene s) {
        final BlockPos in = s.at.relative(s.who.player().getDirection());
        s.check(s.types("execute as @ run dwindle house") == 1, "the command sets no house down");
        s.check(s.level.getBlockState(in).is(TinyBlockEntity.BLOCK.get()), "the house doesn't stand before them");
        return in;
    }

    /** Shut it stops them, and open it lets them in. A hand on one leaf moves both. */
    private static void door(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final int[] leaves = some(s, in, 2, lower());
        final Direction inward = TinyBlock.in(s.level, in).state(leaves[0]).getValue(DoorBlock.FACING);
        // the two fill one tiny block
        s.check(Spot.cell(leaves[0]) == Spot.cell(leaves[1]), "the leaves stand in two tiny blocks");
        final Vec3 middle = foot(in, Spot.cell(leaves[0]));
        final Vec3 before = middle.relative(inward, -1.2 * ONE);
        final Vec3 inside = middle.relative(inward, 1.5 * ONE);
        s.stands(s.level, before);
        p.move(MoverType.SELF, inside.subtract(before));
        s.check(p.position().distanceTo(inside) > ONE, "a shut door stops nobody");
        s.stands(s.level, before);
        clicks(s, in, leaves[0]);
        s.check(opens(s, in) == 4, opens(s, in) + " of the door's four pieces are open");
        p.move(MoverType.SELF, inside.subtract(before));
        s.isAt(s.level, inside, 0.1 * ONE, "through the open door");
        s.check(s.level.noCollision(p), "they stand in something inside");
        clicks(s, in, leaves[1]);
        s.check(opens(s, in) == 0, opens(s, in) + " of the door's four pieces stay open");
    }

    private static int opens(final Scene s, final BlockPos in) {
        return TinyBlock.in(s.level, in).where(b -> b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.OPEN)).length;
    }

    private static void lever(final Scene s, final BlockPos in) {
        final int lever = some(s, in, 1, b -> b.getBlock() instanceof LeverBlock)[0];
        final int lamp = some(s, in, 1, b -> b.getBlock() instanceof RedstoneLampBlock)[0];
        final TinyCells c = TinyBlock.in(s.level, in);
        s.check(!c.state(lamp).getValue(RedstoneLampBlock.LIT), "the lamp is lit before anybody comes");
        // it hangs in the upper half
        s.stands(s.level, foot(in, lever).add(0, -0.5 * ONE, 0).relative(c.state(lever).getValue(LeverBlock.FACING), ONE));
        clicks(s, in, lever);
        s.check(TinyBlock.in(s.level, in).state(lamp).getValue(RedstoneLampBlock.LIT), "the lever lights no lamp");
    }

    /** It stands on a table, in the same tiny block: a hand finds the one and the other. */
    private static void candle(final Scene s, final BlockPos in) {
        final int candle = some(s, in, 1, b -> b.getBlock() instanceof CandleBlock)[0];
        final int table = Spot.cell(candle);
        // from the room's middle: the door is in the south wall, and the table stands at the east one
        final Direction inward = TinyBlock.in(s.level, in).state(some(s, in, 2, lower())[0]).getValue(DoorBlock.FACING);
        s.stands(s.level, foot(in, table).relative(inward.getCounterClockWise(), 1.3 * ONE));
        clicks(s, in, candle);
        s.check(TinyBlock.in(s.level, in).state(candle).getValue(CandleBlock.LIT), "the candle stays dark");
        final BlockHitResult top = aims(s, in, table);
        s.check(s.who.player().gameMode.useItemOn(s.who.player(), s.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, top) == InteractionResult.PASS, "a table does something");
        clicks(s, in, candle);
        s.check(!TinyBlock.in(s.level, in).state(candle).getValue(CandleBlock.LIT), "the candle burns on");
    }

    private static void ladder(final Scene s, final BlockPos in) {
        final TinyCells c = TinyBlock.in(s.level, in);
        final int ladder = c.where(b -> b.getBlock() instanceof LadderBlock)[0];
        final Direction out = c.state(ladder).getValue(LadderBlock.FACING);
        final Vec3 foot = foot(in, ladder);
        s.stands(s.level, foot);
        s.check(Rough.hangs(s.who.player()), "they hold on to no small ladder");
        s.stands(s.level, foot.relative(out, ONE));
        s.check(!Rough.hangs(s.who.player()), "they hold on to a small ladder from a step away");
        climbs(s, foot, out.getOpposite());
    }

    /**
     * With the key for forward held, and nothing else, one comes up the ladder and onto the loft. A player's own computer moves them, so
     * here each tick is worked out as it does it: a push ahead, a push up at the ladder, and the fall.
     */
    private static void climbs(final Scene s, final Vec3 foot, final Direction ahead) {
        final ServerPlayer p = s.who.player();
        final double loft = foot.y + 4 * ONE;
        s.stands(s.level, foot.relative(ahead, -ONE));
        double most = 0;
        double on = 0;
        double up = 0;
        int n = 0;
        while (n++ < 300 && !(p.onGround() && p.getY() > loft - 0.5 * ONE)) {
            on = (on + 0.02 * Body.push(p)) * 0.91;
            p.move(MoverType.SELF, Vec3.atLowerCornerOf(ahead.getNormal()).scale(on).add(0, up, 0));
            if (p.horizontalCollision) on = 0;
            if (p.verticalCollision) up = 0;
            if (p.horizontalCollision && Rough.hangs(p)) up = Body.climbs(p, 0.2);
            up = (up - p.getAttributeValue(Attributes.GRAVITY)) * 0.98;
            most = Math.max(most, p.getY());
        }
        s.near(p.getY(), loft, 0.01 * ONE, "on the loft after " + n + " ticks, " + (most - foot.y) / ONE + " blocks up at the most: the height");
    }

    /** What is put in stays there, whatever else changes in the house. Gives back which chest it was. */
    static int chest(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final TinyCells c = TinyBlock.in(s.level, in);
        final int chest = c.where(b -> b.getBlock() instanceof ChestBlock)[0];
        s.check(Spot.small(chest), "the chest is as large as a tiny block");
        s.stands(s.level, foot(in, chest).relative(c.state(chest).getValue(ChestBlock.FACING), 1.2 * ONE));
        clicks(s, in, chest);
        s.check(p.containerMenu instanceof ChestMenu, "the chest doesn't open");
        ((ChestMenu) p.containerMenu).getContainer().setItem(3, new ItemStack(Items.DIAMOND));
        p.closeContainer();
        t(s.level.getBlockEntity(in)).put(TinyBlock.in(s.level, in).with(Map.of(Spot.whole(8, 2, 8), Blocks.COBWEB.defaultBlockState())));
        finds(s, in, chest);
        return chest;
    }

    static void finds(final Scene s, final BlockPos in, final int chest) {
        final ServerPlayer p = s.who.player();
        clicks(s, in, chest);
        s.check(p.containerMenu instanceof ChestMenu m && m.getContainer().getItem(3).is(Items.DIAMOND), "the chest is empty when it is opened again");
        p.closeContainer();
    }

    private static Predicate<BlockState> lower() {
        return b -> b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
    }

    /** Where those of one kind stand, of which there should be so many. */
    private static int[] some(final Scene s, final BlockPos in, final int many, final Predicate<BlockState> kind) {
        final int[] all = TinyBlock.in(s.level, in).where(kind);
        s.check(all.length == many, "there are " + all.length + " of what there should be " + many + " of");
        return all;
    }

    /** The middle of the underside of what stands at a spot, in the world. */
    static Vec3 foot(final BlockPos in, final int spot) {
        return world(in, spot, new Vec3(0.5, 0, 0.5));
    }

    /**
     * @param within a place in it, as if it were a real block
     */
    private static Vec3 world(final BlockPos in, final int spot, final Vec3 within) {
        return Vec3.atLowerCornerOf(in).add(Spot.corner(spot).add(within.scale(Spot.size(spot))).scale(ONE));
    }

    /** Aims at the middle of what stands at a spot, as the crosshair does, and must meet it. */
    private static BlockHitResult aims(final Scene s, final BlockPos in, final int spot) {
        final ServerPlayer p = s.who.player();
        final TinyCells c = TinyBlock.in(s.level, in);
        final Vec3 eye = p.getEyePosition();
        final Vec3 to = world(in, spot, TinyCells.outline(c.state(spot)).bounds().getCenter()).subtract(eye);
        final BlockHitResult hit = s.level.clip(new ClipContext(eye, eye.add(to.scale(1.5)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        s.check(hit.getBlockPos().equals(in) && TinyBlock.at(c, hit) == spot, "they aim at " + c.state(spot) + " and meet " + hit.getType() + " " + hit.getBlockPos().toShortString()
                + (hit.getBlockPos().equals(in) ? " " + c.state(TinyBlock.at(c, hit)) : ""));
        return hit;
    }

    static void clicks(final Scene s, final BlockPos in, final int spot) {
        final ServerPlayer p = s.who.player();
        final BlockHitResult hit = aims(s, in, spot);
        final BlockState on = TinyBlock.in(s.level, in).state(spot);
        s.check(p.gameMode.useItemOn(p, s.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit).consumesAction(), "nothing comes of a click on " + on);
    }

    // ---- kept -------------------------------------------------------------------------------------------------------

    /** Saved and read again they are the same, what can't be read is nothing, and what lies in a chest is told to nobody. */
    private static void kept(final Scene s) {
        final HolderLookup.Provider all = s.level.registryAccess();
        final BlockPos in = sets(s);
        final int chest = chest(s, in);
        final TinyBlockEntity here = t(s.level.getBlockEntity(in));
        final TinyCells c = here.cells();
        final CompoundTag tag = here.saveWithFullMetadata(all);
        final BlockEntity again = BlockEntity.loadStatic(in, s.level.getBlockState(in), tag.copy(), all);
        s.check(again instanceof TinyBlockEntity t && same(t.cells(), c), "other tiny blocks are read than were saved");
        s.check(again.saveWithFullMetadata(all).equals(tag) && tag.toString().contains("minecraft:diamond"), "what lies in the chest isn't saved");
        // as after the world was left: in the same chest, small as it is
        here.loadWithComponents(tag.copy(), all);
        finds(s, in, chest);
        s.check(!here.getUpdateTag(all).toString().contains("minecraft:diamond"), "everybody is told what lies in the chest");
        final TinyCells once = c.turned(Rotation.CLOCKWISE_90);
        s.check(!same(once, c) && same(once.turned(Rotation.CLOCKWISE_180).turned(Rotation.CLOCKWISE_90), c) && same(once.turned(Rotation.COUNTERCLOCKWISE_90), c), "turned all the way round they are others");
        c.save().getLongArray("cells")[0] ^= -1;
        s.check(same(t(again).cells(), c), "whoever writes into what was saved writes into the block");
        // where there is no room for another house, the one that stands there stays: in the garden, below a pile of stones
        s.stands(s.level, Vec3.atBottomCenterOf(s.at).add(0, ONE, 0));
        for (int up = 1; up < 9; up++) s.level.setBlock(s.at.above(up), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        s.check(s.types("execute as @ run dwindle house") == 0 && TinyBlock.in(s.level, in) == here.cells(), "a house for which there is no room takes the old one's place");
        for (int up = 1; up < 9; up++) s.level.removeBlock(s.at.above(up), false);
        // as rain, water and creatures see it
        s.check(s.level.getBlockState(in).blocksMotion(), "water washes them away");
        unread(s, all);
        looks(s);
        crowded(s);
        copied(s, in);
        s.check(s.types("execute as @ run dwindle house away") == 1, "the garden isn't taken away");
        s.bigAndFree();
        s.check(s.who.player().position().distanceTo(Vec3.atBottomCenterOf(s.at)) < 2, "grown where the house was they are at " + s.who.player().position());
        ends(s);
    }

    private static TinyBlockEntity t(final BlockEntity b) {
        return (TinyBlockEntity) b;
    }

    /**
     * What was saved and can't be read is nothing, and what lay in its chests isn't lost with it. Before 0.7.0 a house said how many tiny blocks
     * it has to an edge: one of 16 is read as it is, and one of 32 is such a thing.
     */
    private static void unread(final Scene s, final HolderLookup.Provider all) {
        final CompoundTag odd = TinyCells.of(Map.of(5, Blocks.STONE.defaultBlockState(), Spot.small(20, 0, 0), Blocks.CHEST.defaultBlockState())).save();
        s.check(TinyCells.load(odd, all).state(5).is(Blocks.STONE) && TinyCells.load(odd, all).state(Spot.small(20, 0, 0)).is(Blocks.CHEST), "two simple things are not read");
        odd.getList("states", Tag.TAG_COMPOUND).getCompound(1).putString("Name", "No Such Name");
        odd.getList("states", Tag.TAG_COMPOUND).getCompound(2).getList("small", Tag.TAG_COMPOUND).getCompound(0).putString("Name", "No Such Name");
        final int[] left = {0};
        TinyCells.load(odd, all).forEach((spot, state) -> left[0]++);
        s.check(left[0] == 0, "blocks with an odd name are read as something");
        final CompoundTag fine = TinyCells.of(Map.of(5, Blocks.STONE.defaultBlockState())).save();
        fine.putInt("side", 32);
        fine.putLongArray("cells", new long[32 * 32 * 32 / 64]);
        s.check(TinyCells.load(fine, all) == TinyCells.NONE, "cells of a wrong number are read");
        s.check(!TinyCells.NONE.outline().isEmpty(), "where nothing can be read nobody can break the block");

        final CompoundTag coarse = TinyCells.of(Map.of(20, Blocks.CHEST.defaultBlockState())).save();
        coarse.putInt("side", 16);
        final TinyBlockEntity read = old(s, all, coarse, 20);
        s.check(read.cells().state(20).is(Blocks.CHEST), "a house of 1/16 from before is read as " + all(read.cells()));
        // another change in it: only what lies in a chest that is gone falls out
        s.check(falls(() -> read.put(read.cells().with(Map.of(7, Blocks.STONE.defaultBlockState())))).isEmpty(), "its chest is empty after a change");
        final List<ItemEntity> fell = falls(() -> s.level.destroyBlock(s.at.offset(3, 0, 0), false));
        s.check(fell.size() == 1 && TinyItem.in(fell.getFirst().getItem()).map(c -> c.lies(all)).filter(l -> l.size() == 1 && l.getFirst().is(Items.EMERALD)).isPresent(), "of a house of 1/16 from before there fell " + fell);
        s.check(old(s, all, fine, 32_000).cells() == TinyCells.NONE, "a house of 1/32 is read");
        // nothing is left of it that could be carried
        final List<ItemEntity> lay = falls(() -> s.level.destroyBlock(s.at.offset(3, 0, 0), false));
        s.check(lay.size() == 1 && lay.getFirst().getItem().is(Items.EMERALD), "of what lay in an old chest of 1/32 there fell out " + lay);
    }

    /** A block of tiny ones as it was saved before 0.7.0, with an emerald in the chest of this number. */
    private static TinyBlockEntity old(final Scene s, final HolderLookup.Provider all, final CompoundTag tiny, final int chest) {
        final CompoundTag lies = ContainerHelper.saveAllItems(new CompoundTag(), NonNullList.of(ItemStack.EMPTY, new ItemStack(Items.EMERALD)), all);
        lies.putInt("cell", chest);
        final ListTag chests = new ListTag();
        chests.add(lies);
        final CompoundTag tag = new CompoundTag();
        tag.put("tiny", tiny);
        tag.put("chests", chests);
        House.set(s.level, s.at.offset(3, 0, 0), TinyCells.NONE);
        final TinyBlockEntity out = t(s.level.getBlockEntity(s.at.offset(3, 0, 0)));
        out.loadWithComponents(tag, all);
        return out;
    }

    /** What falls into the world while something is done: so far from the spawn the game lists no entities. */
    static List<ItemEntity> falls(final Runnable what) {
        final List<ItemEntity> fell = new ArrayList<>();
        final Consumer<EntityJoinLevelEvent> sees = e -> {
            if (e.getEntity() instanceof ItemEntity i) fell.add(i);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, sees);
        try {
            what.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(sees);
        }
        return fell;
    }

    /** Out of the grass one stands in one sees what is behind it, and not back into what one has left. */
    private static void looks(final Scene s) {
        final BlockState grass = Blocks.SHORT_GRASS.defaultBlockState();
        final BlockState poppy = Blocks.POPPY.defaultBlockState();
        final TinyCells c = TinyCells.of(Map.of(0, grass, 3, Blocks.STONE.defaultBlockState(), 5, poppy));
        final BlockHitResult past = c.outline().clip(new Vec3(0.5 * ONE, 0.5 * ONE, 0.5 * ONE), new Vec3(1, 0.5 * ONE, 0.5 * ONE), BlockPos.ZERO);
        s.check(past != null && !past.isInside() && Math.abs(past.getLocation().x - 3 * ONE) < 1e-9, "out of the grass one sees " + (past == null ? "nothing" : past.getLocation()));
        final BlockHitResult into = c.outline().clip(new Vec3(2 * ONE, 0.5 * ONE, 0.5 * ONE), new Vec3(0, 0.5 * ONE, 0.5 * ONE), BlockPos.ZERO);
        s.check(into != null && into.getLocation().x < ONE, "from without the grass can't be aimed at");
        s.check(c.outline().clip(new Vec3(3.5 * ONE, ONE, 0.5 * ONE), new Vec3(3.5 * ONE, 1, 0.5 * ONE), BlockPos.ZERO) == null, "a look up from the top meets what lies below");
        for (final BlockState plant : List.of(grass, poppy)) s.near(TinyCells.outline(plant).bounds().getCenter().x, 0.5, 1e-9, "the middle of " + plant);
    }

    /** With so many odd shapes that the exact grid would be too large, an open door still lets one in and a shut one doesn't. */
    private static void crowded(final Scene s) {
        final Map<Integer, BlockState> all = new HashMap<>();
        final BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 2; x++) {
                final BlockState leaf = door.setValue(DoorBlock.HALF, y == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, x == 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
                all.put(Spot.small(8 + x, y, 1), leaf.setValue(DoorBlock.OPEN, true));
                all.put(Spot.small(12 + x, y, 1), leaf);
            }
        }
        all.put(Spot.whole(2, 0, 0), Blocks.RED_CARPET.defaultBlockState());
        final TinyCells few = TinyCells.of(all);
        crowd(all);
        final TinyCells many = TinyCells.of(all);
        // the control: a carpet is a sixteenth of a tiny block high, and in the rounded shape an eighth
        final Map<TinyCells, Double> high = Map.of(few, 1 / 16.0, many, 1 / 8.0);
        high.forEach((c, h) -> {
            final BlockHitResult carpet = c.body().clip(new Vec3(2.5 * ONE, 0.9 * ONE, 0.5 * ONE), new Vec3(2.5 * ONE, 0, 0.5 * ONE), BlockPos.ZERO);
            s.near(carpet == null ? -1 : carpet.getLocation().y / ONE, h, 1e-9, "a carpet's height among " + c.count() + " kinds");
            s.check(!meets(c, 4.2, 4.8), "nobody gets through an open door among " + c.count() + " kinds");
            s.check(meets(c, 6.2, 6.8), "a shut door stops nobody among " + c.count() + " kinds");
        });
    }

    /** Whether something as wide as this stands in the body of the first row of tiny blocks, from front to back. */
    private static boolean meets(final TinyCells c, final double from, final double to) {
        return Shapes.joinIsNotEmpty(c.body(), Shapes.create(from * ONE, 0.2 * ONE, 0, to * ONE, 0.8 * ONE, ONE), BooleanOp.AND);
    }

    /** Fills all but the first row with things of every measure. */
    private static void crowd(final Map<Integer, BlockState> all) {
        final List<BlockState> odd = new ArrayList<>();
        for (final int n : CakeBlock.BITES.getPossibleValues()) odd.add(Blocks.CAKE.defaultBlockState().setValue(CakeBlock.BITES, n));
        for (final int n : SnowLayerBlock.LAYERS.getPossibleValues()) odd.add(Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, n));
        for (final Block b : List.of(Blocks.ANVIL, Blocks.LANTERN, Blocks.CANDLE, Blocks.FLOWER_POT, Blocks.CHEST, Blocks.ENCHANTING_TABLE, Blocks.HOPPER, Blocks.CAULDRON, Blocks.BREWING_STAND, Blocks.LECTERN, Blocks.STONECUTTER, Blocks.CHAIN)) {
            odd.add(b.defaultBlockState());
            odd.add(b.defaultBlockState().rotate(Rotation.CLOCKWISE_90));
        }
        final RandomSource random = RandomSource.create(7);
        for (int i = 16; i < TinyCells.SIZE; i++) {
            if (random.nextInt(4) > 0) all.put(i, odd.get(random.nextInt(odd.size())));
            else for (int p = 1; p < 9; p++) if (i % 7 == 0) all.put(i + TinyCells.SIZE * p, odd.get((i + p) % 11));
        }
    }

    /** Carried elsewhere by the game's own command, a chest keeps what lies in it, and nothing falls out as well. */
    private static void copied(final Scene s, final BlockPos from) {
        final BlockPos to = from.above(3);
        final String at = from.getX() + " " + from.getY() + " " + from.getZ();
        final List<ItemEntity> fell = falls(() -> s.check(s.types("clone " + at + " " + at + " " + to.getX() + " " + to.getY() + " " + to.getZ() + " replace move") == 1, "the command moves no block of them"));
        s.check(fell.isEmpty() && t(s.level.getBlockEntity(to)).saveWithFullMetadata(s.level.registryAccess()).toString().contains("minecraft:diamond"), "moved, there fell out " + fell);
        s.check(s.level.getBlockState(from).isAir(), "moved, it stands in both places");
        s.level.removeBlock(to, false);
    }

    static boolean same(final TinyCells a, final TinyCells b) {
        return all(a).equals(all(b));
    }

    private static Map<Integer, BlockState> all(final TinyCells c) {
        final Map<Integer, BlockState> out = new HashMap<>();
        c.forEach(out::put);
        return out;
    }

    // ---- what they cost ---------------------------------------------------------------------------------------------

    /** Writes down what a house with its furniture costs, and what a real block full of every measure does. */
    private static void cost(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos in = s.at.offset(2, 0, 2);
        s.types("dwindle @");
        final Map<Integer, BlockState> odd = new HashMap<>();
        crowd(odd);
        for (final boolean crowded : new boolean[] {false, true}) {
            if (crowded) House.set(s.level, in, TinyCells.of(odd));
            else House.village(s.level, in, 1);
            final TinyCells c = TinyBlock.in(s.level, in);
            final StringBuilder says = new StringBuilder((crowded ? "crowded: " : "a house: ") + c.count() + " kinds, " + c.bytes() + " bytes, packed " + packed(c.save()) + ", a shape of " + c.rooms() + " rooms");
            says.append("; shape us ").append(micros(20, () -> c.with(Map.of()).body()));
            says.append("; outline us ").append(micros(20, () -> c.with(Map.of()).outline()));
            says.append("; light us ").append(micros(50, () -> Flood.of(Flood.Around.open(c.dark(), c.lamps()))));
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
