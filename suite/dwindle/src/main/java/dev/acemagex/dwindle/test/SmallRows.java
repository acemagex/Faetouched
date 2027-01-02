package dev.acemagex.dwindle.test;

import static dev.acemagex.dwindle.test.HandRows.click;
import static dev.acemagex.dwindle.test.HandRows.count;
import static dev.acemagex.dwindle.test.HandRows.hand;

import dev.acemagex.dwindle.cells.House;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.hands.Hands;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;

/** The rows about small furniture in tiny hands: how it stands, what it holds to, and that none of it is ever doubled or lost. Test only. */
final class SmallRows {

    private static final int SIDE = 2 * TinyCells.SIDE;
    /** So many small pieces one real block makes. */
    private static final int WHOLE = 8 * TinyCells.SIZE;

    private SmallRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("small-sets", SmallRows::sets);
        rows.put("small-takes", SmallRows::takes);
        rows.put("small-falls", SmallRows::falls);
        rows.put("small-sum", s -> HandRows.sum(s, new Item[] {Items.OAK_DOOR, Items.TORCH, Items.CANDLE, Items.LADDER, Items.CHEST, Items.FLOWER_POT, Items.POPPY, Items.STONE}));
    }

    /** Tiny, in the middle of the floor and looking south, once the game lists them there. */
    private static void begins(final Scene s, final Runnable then) {
        final ServerPlayer p = s.who.player();
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        p.setYRot(Direction.SOUTH.toYRot());
        s.until(200, () -> !s.level.getEntitiesOfClass(Player.class, p.getBoundingBox()).isEmpty(), "the game to list who stands there", () -> {
            p.getInventory().clearContent();
            then.run();
        });
    }

    // ---- set down ---------------------------------------------------------------------------------------------------

    /** By the real click: each stands as a real one would, at half the size of a tiny block, and costs what it should. */
    private static void sets(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(2, 0, 0);
        begins(s, () -> {
            final ItemStack torch = hand(p, new ItemStack(Items.TORCH, 64));
            s.check(click(s, floor(in, 9, 5)) && at(s, in, 9, 0, 5).is(Blocks.TORCH), "on the ground there stands " + at(s, in, 9, 0, 5));
            counts(s, p, Items.TORCH, 63, WHOLE - 1);

            // on a wall of tiny stone: the torch, a ladder, a lever, and a lantern under what juts out
            put(s, in, Map.of(Spot.whole(8, 0, 8), Blocks.STONE.defaultBlockState(), Spot.whole(8, 1, 8), Blocks.STONE.defaultBlockState(), Spot.whole(9, 1, 8), Blocks.STONE.defaultBlockState(),
                    Spot.whole(3, 0, 3), Blocks.OAK_SLAB.defaultBlockState(), Spot.whole(5, 0, 12), Blocks.OAK_FENCE.defaultBlockState()));
            bag.selected = bag.findSlotMatchingItem(torch);
            s.check(click(s, side(in, 16, 1, 17, Direction.WEST)), "no torch on a tiny wall");
            s.check(at(s, in, 15, 1, 17).is(Blocks.WALL_TORCH) && at(s, in, 15, 1, 17).getValue(WallTorchBlock.FACING) == Direction.WEST, "on a tiny wall there hangs " + at(s, in, 15, 1, 17));
            counts(s, p, Items.TORCH, 63, WHOLE - 2);
            s.check(!click(s, side(in, 11, 1, 24, Direction.UP)) && at(s, in, 11, 2, 24).isAir(), "a torch stands on a fence, whose post is not in its middle");
            // soul sand is lower than it holds
            put(s, in, Map.of(Spot.whole(14, 0, 14), Blocks.SOUL_SAND.defaultBlockState()));
            s.check(click(s, side(in, 28, 1, 28, Direction.UP, 0.25, 0)) && at(s, in, 28, 2, 28).is(Blocks.TORCH), "on tiny soul sand there stands " + at(s, in, 28, 2, 28));
            s.check(Hands.take(p, in, Spot.small(28, 2, 28)).isEmpty() && Hands.take(p, in, Spot.whole(14, 0, 14)).isEmpty(), "soul sand and its torch stay");
            hand(p, new ItemStack(Items.LADDER));
            s.check(click(s, side(in, 16, 0, 16, Direction.WEST)) && at(s, in, 15, 0, 16).is(Blocks.LADDER) && at(s, in, 15, 0, 16).getValue(LadderBlock.FACING) == Direction.WEST, "the ladder is " + at(s, in, 15, 0, 16));
            hand(p, new ItemStack(Items.LEVER));
            s.check(click(s, side(in, 16, 0, 16, Direction.NORTH)), "no lever on a tiny wall");
            final BlockState lever = at(s, in, 16, 0, 15);
            s.check(lever.is(Blocks.LEVER) && lever.getValue(LeverBlock.FACE) == AttachFace.WALL && lever.getValue(LeverBlock.FACING) == Direction.NORTH, "the lever is " + lever);
            hand(p, new ItemStack(Items.LANTERN));
            s.check(click(s, side(in, 18, 2, 16, Direction.DOWN)) && at(s, in, 18, 1, 16).is(Blocks.LANTERN) && at(s, in, 18, 1, 16).getValue(LanternBlock.HANGING), "the lantern is " + at(s, in, 18, 1, 16));

            bag.clearContent();
            candles(s, in);
            bag.clearContent();
            pots(s, in);
            bag.clearContent();
            hand(p, new ItemStack(Items.CHEST, 2));
            s.check(click(s, floor(in, 24, 2)) && click(s, floor(in, 25, 2)), "no chests");
            for (final int x : new int[] {24, 25}) s.check(at(s, in, x, 0, 2).is(Blocks.CHEST) && at(s, in, x, 0, 2).getValue(ChestBlock.TYPE) == ChestType.SINGLE, "a chest beside another is " + at(s, in, x, 0, 2));
            bag.clearContent();
            doors(s, in);
            bag.clearContent();
            real(s);
            s.ok();
        });
    }

    /** A candle stands on a tiny slab, in the upper half of the same tiny block; one more goes beside it, and any other click lights them. */
    private static void candles(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        hand(p, new ItemStack(Items.CANDLE));
        s.check(click(s, side(in, 6, 0, 6, Direction.UP)) && at(s, in, 6, 1, 6).is(Blocks.CANDLE), "on a tiny slab there stands " + at(s, in, 6, 1, 6));
        final BlockHitResult wax = new BlockHitResult(Vec3.atLowerCornerOf(in).add(6.5 / SIDE, (1 + 6 / 16.0) / SIDE, 6.5 / SIDE), Direction.UP, in, false);
        s.check(click(s, wax) && at(s, in, 6, 1, 6).getValue(CandleBlock.CANDLES) == 2 && !at(s, in, 6, 1, 6).getValue(CandleBlock.LIT), "with one more there are " + at(s, in, 6, 1, 6));
        counts(s, p, Items.CANDLE, 0, WHOLE - 2);
        hand(p, new ItemStack(Items.STICK));
        s.check(click(s, wax) && at(s, in, 6, 1, 6).getValue(CandleBlock.LIT), "a stick lights no candle");
        // the slab is no place for a whole tiny block any more
        hand(p, new ItemStack(Items.OAK_SLAB));
        s.check(!click(s, side(in, 7, 0, 7, Direction.UP)) && TinyBlock.in(s.level, in).state(Spot.whole(3, 0, 3)).equals(Blocks.OAK_SLAB.defaultBlockState()), "a slab is laid over a candle");
    }

    /** A flower goes into a pot, and costs one of its own size. */
    private static void pots(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        hand(p, new ItemStack(Items.FLOWER_POT));
        s.check(click(s, floor(in, 28, 28)) && at(s, in, 28, 0, 28).is(Blocks.FLOWER_POT), "no pot");
        hand(p, new ItemStack(Items.POPPY));
        final BlockHitResult rim = new BlockHitResult(Vec3.atLowerCornerOf(in).add(28.5 / SIDE, 6 / 16.0 / SIDE, 28.5 / SIDE), Direction.UP, in, false);
        s.check(click(s, rim) && at(s, in, 28, 0, 28).is(Blocks.POTTED_POPPY), "with a poppy the pot is " + at(s, in, 28, 0, 28));
        counts(s, p, Items.POPPY, 0, TinyCells.SIZE - 1);
        counts(s, p, Items.FLOWER_POT, 0, WHOLE - 1);
    }

    private static void doors(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        hand(p, new ItemStack(Items.OAK_DOOR));
        // the second to the right of the first, as somebody looking south has it
        s.check(click(s, floor(in, 20, 24)) && click(s, floor(in, 19, 24)), "no doors");
        for (final int x : new int[] {20, 19}) {
            s.check(door(at(s, in, x, 0, 24), DoubleBlockHalf.LOWER) && door(at(s, in, x, 1, 24), DoubleBlockHalf.UPPER), "a door is " + at(s, in, x, 0, 24) + " and " + at(s, in, x, 1, 24));
            s.check(at(s, in, x, 0, 24).getValue(DoorBlock.FACING) == p.getDirection() && !at(s, in, x, 0, 24).getValue(DoorBlock.OPEN), "a door looks another way: " + at(s, in, x, 0, 24));
        }
        s.check(at(s, in, 20, 0, 24).getValue(DoorBlock.HINGE) != at(s, in, 19, 0, 24).getValue(DoorBlock.HINGE), "two doors side by side are no double door");
        counts(s, p, Items.OAK_DOOR, 0, WHOLE - 2);
        // with no room for its upper half
        put(s, in, Map.of(Spot.whole(13, 0, 6), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP)));
        s.check(click(s, floor(in, 26, 10)) && !click(s, floor(in, 26, 13)) && at(s, in, 26, 0, 13).isAir(), "a door stands with its upper half in a slab");
        counts(s, p, Items.OAK_DOOR, 0, WHOLE - 3);

        // one that stands in two real blocks: both of them are asked about, and both stay as they were
        put(s, in, Map.of(Spot.whole(12, 15, 8), Blocks.OAK_SLAB.defaultBlockState()));
        final BlockHitResult high = side(in, 24, 30, 16, Direction.UP);
        final TinyCells was = TinyBlock.in(s.level, in);
        HandRows.forbidden(BlockEvent.EntityMultiPlaceEvent.class, () -> s.check(!click(s, high), "a door is set down where that is forbidden"));
        s.check(CellRows.same(TinyBlock.in(s.level, in), was) && s.level.getBlockState(in.above()).isAir(), "a forbidden door leaves something behind");
        counts(s, p, Items.OAK_DOOR, 0, WHOLE - 3);
        s.level.setBlock(in.above(), Blocks.STONE.defaultBlockState(), 2);
        s.check(!click(s, high) && at(s, in, 24, 31, 16).isAir(), "a door stands with its upper half in a real stone");
        // nothing of a real torch is in the way of a door, and its block is taken all the same
        s.level.setBlock(in.above(), Blocks.TORCH.defaultBlockState(), 2);
        s.check(!click(s, high) && at(s, in, 24, 31, 16).isAir() && s.level.getBlockState(in.above()).is(Blocks.TORCH), "a door is set down with its upper half where a real torch stands");
        counts(s, p, Items.OAK_DOOR, 0, WHOLE - 3);
        s.level.setBlock(in.above(), Blocks.AIR.defaultBlockState(), 2);
        s.check(click(s, high) && door(at(s, in, 24, 31, 16), DoubleBlockHalf.LOWER) && door(at(s, in.above(), 24, 0, 16), DoubleBlockHalf.UPPER), "over the edge a door is " + at(s, in, 24, 31, 16) + " and " + at(s, in.above(), 24, 0, 16));
        // a click opens both halves, from either
        hand(p, new ItemStack(Items.STICK));
        s.check(click(s, leaf(in.above(), 24, 0, 16, p)) && at(s, in, 24, 31, 16).getValue(DoorBlock.OPEN) && at(s, in.above(), 24, 0, 16).getValue(DoorBlock.OPEN), "over the edge a door opens by half");
        s.check(click(s, leaf(in, 20, 1, 24, p)), "a click on a door does nothing");
        for (final int x : new int[] {20, 19}) for (final int y : new int[] {0, 1}) s.check(at(s, in, x, y, 24).getValue(DoorBlock.OPEN), "of a double door this stays shut: " + at(s, in, x, y, 24));
    }

    /** The side of a shut leaf that whoever set it down looks at, in the middle of its height. */
    private static BlockHitResult leaf(final BlockPos in, final int x, final int y, final int z, final Player who) {
        final Direction to = who.getDirection();
        // it lies at the near edge of its place, and is as thick as three pixels
        return new BlockHitResult(Vec3.atLowerCornerOf(in).add(new Vec3(x + 0.5, y + 0.5, z + 0.5).relative(to, -0.5).scale(1.0 / SIDE)), to.getOpposite(), in, false);
    }

    private static boolean door(final BlockState s, final DoubleBlockHalf half) {
        return s.is(Blocks.OAK_DOOR) && s.getValue(DoorBlock.HALF) == half;
    }

    /** On a real wall, and in a hole that was carved into one. */
    private static void real(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos in = s.at.offset(0, 0, 2);
        final BlockPos wall = in.east();
        s.level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
        hand(p, new ItemStack(Items.TORCH));
        s.check(click(s, new BlockHitResult(Vec3.atLowerCornerOf(wall).add(0, 8.5 / SIDE, 8.5 / SIDE), Direction.WEST, wall, false)) && at(s, in, SIDE - 1, 8, 8).is(Blocks.WALL_TORCH), "on a real wall there hangs " + at(s, in, SIDE - 1, 8, 8));
        final int torches = p.getInventory().selected;
        hand(p, new ItemStack(Items.DIAMOND_PICKAXE));
        for (final int y : new int[] {3, 4}) s.check(Hands.take(p, wall, Spot.whole(0, y, 2)).isEmpty(), "no hole is carved into the wall");
        p.getInventory().selected = torches;
        s.check(click(s, side(wall, 1, 5, 4, Direction.UP)) && at(s, wall, 1, 6, 4).is(Blocks.TORCH), "in a carved hole there stands " + at(s, wall, 1, 6, 4));
        s.check(TinyBlock.in(s.level, wall).left() == TinyCells.SIZE - 2, "a torch takes something from the wall it stands in");
    }

    // ---- taken up ---------------------------------------------------------------------------------------------------

    /** Each comes back once: a door by either half, a pot with its flower, a chest with what lies in it, and all of the trial house. */
    private static void takes(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(2, 0, 0);
        begins(s, () -> {
            for (final int y : new int[] {0, 1}) {
                bag.clearContent();
                hand(p, new ItemStack(Items.OAK_DOOR));
                s.check(click(s, floor(in, 20, 24)), "no door");
                counts(s, p, Items.OAK_DOOR, 0, WHOLE - 1);
                s.check(Hands.take(p, in, Spot.small(20, y, 24)).isEmpty() && s.level.getBlockState(in).isAir(), "a door taken by its half " + y + " leaves " + at(s, in, 20, 1 - y, 24));
                // and as many as make a real one are one again
                counts(s, p, Items.OAK_DOOR, 1, 0);
            }
            chests(s, in);

            bag.clearContent();
            House.village(s.level, in, 1);
            final Map<Item, Integer> parts = Map.of(Items.OAK_DOOR, 2, Items.LADDER, 8, Items.CHEST, 2, Items.LEVER, 1, Items.CANDLE, 1, Items.LANTERN, 2, Items.FLOWER_POT, 1, Items.POPPY, 1);
            final List<Integer> small = new ArrayList<>();
            TinyBlock.in(s.level, in).forEach((spot, state) -> {
                if (Spot.small(spot)) small.add(spot);
            });
            for (final int spot : small) {
                final TinyCells cells = TinyBlock.in(s.level, in);
                final BlockState was = cells.state(spot);
                if (was.isAir()) continue; // the other half of a door
                final boolean stays = was.is(Blocks.CRAFTING_TABLE);
                s.check(Hands.take(p, in, spot).isPresent() == stays, "of the house " + was + (stays ? " is taken up, and does nothing yet" : " can't be taken up"));
                final int fewer = stays ? 0 : was.getBlock() instanceof DoorBlock ? 2 : 1;
                s.check(TinyBlock.in(s.level, in).standing() == cells.standing() - fewer, "with " + was + " there fell from the house " + (cells.standing() - TinyBlock.in(s.level, in).standing() - fewer) + " more");
            }
            parts.forEach((kind, n) -> counts(s, p, kind, 0, n));
            s.ok();
        });
    }

    private static void chests(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        for (final boolean creative : new boolean[] {false, true}) {
            bag.clearContent();
            hand(p, new ItemStack(Items.CHEST));
            s.check(click(s, floor(in, 10, 10)), "no chest");
            hand(p, ItemStack.EMPTY);
            s.check(click(s, side(in, 10, 0, 10, Direction.NORTH, 1 / 16.0, 0.3)) && p.containerMenu instanceof ChestMenu, "a small chest doesn't open");
            final ChestMenu menu = (ChestMenu) p.containerMenu;
            final Item[] goods = {Items.DIAMOND, Items.EMERALD, Items.APPLE};
            for (int i = 0; i < goods.length; i++) menu.getContainer().setItem(i * 5, new ItemStack(goods[i], 10 + i));
            p.closeContainer();
            if (creative) p.setGameMode(GameType.CREATIVE);
            // room for one stack beside the chest's own heap
            for (int i = 0; i < bag.items.size(); i++) if (bag.items.get(i).isEmpty()) bag.items.set(i, new ItemStack(Items.STICK, 64));
            bag.items.set(20, ItemStack.EMPTY);
            final List<ItemEntity> fell = CellRows.falls(() -> s.check(Hands.take(p, in, Spot.small(10, 0, 10)).isEmpty(), "a full chest can't be taken up"));
            for (int i = 0; i < goods.length; i++) {
                final Item kind = goods[i];
                final int lie = fell.stream().filter(e -> e.getItem().is(kind)).mapToInt(e -> e.getItem().getCount()).sum();
                s.check(lie + bag.countItem(kind) == 10 + i, "of " + (10 + i) + " " + kind + " in a chest " + bag.countItem(kind) + " are in the bag and " + lie + " on the ground" + (creative ? ", in creative" : ""));
            }
            s.check(bag.countItem(goods[0]) == (creative ? 0 : 10), "what lay in a chest doesn't come into the bag while there is room");
            s.check(s.level.getBlockState(in).isAir(), "a chest that was taken up still stands there");
            fell.forEach(ItemEntity::discard);
            p.setGameMode(GameType.SURVIVAL);
        }
    }

    // ---- what it holds to -------------------------------------------------------------------------------------------

    /** What hung on a tiny wall, stood on a tiny floor or in the corner of a stair comes into the bag of whoever changed that, over the edge of the real block too. */
    private static void falls(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(2, 0, 0);
        begins(s, () -> {
            put(s, in, Map.of(Spot.whole(15, 0, 8), Blocks.STONE.defaultBlockState(), Spot.whole(12, 15, 8), Blocks.OAK_SLAB.defaultBlockState()));
            for (final Item kind : new Item[] {Items.TORCH, Items.LADDER, Items.LEVER, Items.OAK_DOOR, Items.LANTERN}) hand(p, new ItemStack(kind));
            final Map<Item, BlockHitResult> where = Map.of(Items.TORCH, side(in, SIDE - 1, 1, 16, Direction.EAST), Items.LADDER, side(in, 30, 0, 16, Direction.WEST), Items.LEVER, side(in, 30, 1, 17, Direction.WEST), Items.OAK_DOOR, side(in, 24, 30, 16, Direction.UP),
                    Items.LANTERN, side(in, 30, 1, 16, Direction.UP));
            where.forEach((kind, at) -> {
                bag.selected = bag.findSlotMatchingItem(new ItemStack(kind));
                s.check(click(s, at), "it can't be set down: " + kind);
                counts(s, p, kind, 0, WHOLE - 1);
            });
            s.check(at(s, in.east(), 0, 1, 16).is(Blocks.WALL_TORCH), "beyond the edge there hangs " + at(s, in.east(), 0, 1, 16));
            HandRows.takes(s, in, 15, 0, 8);
            for (final Item kind : new Item[] {Items.TORCH, Items.LADDER, Items.LEVER}) counts(s, p, kind, 1, 0);
            s.check(s.level.getBlockState(in.east()).isAir(), "without its wall there hangs " + at(s, in.east(), 0, 1, 16));
            // a lantern falls with what it stands on, as a real one does
            counts(s, p, Items.LANTERN, 1, 0);
            s.check(s.level.getBlockState(in.above()).is(TinyBlockEntity.BLOCK.get()), "no door over the edge");
            HandRows.takes(s, in, 12, 15, 8);
            counts(s, p, Items.OAK_DOOR, 1, 0);
            s.check(s.level.getBlockState(in).isAir() && s.level.getBlockState(in.above()).isAir(), "without its floor there stands " + at(s, in, 24, 31, 16) + " and " + at(s, in.above(), 24, 0, 16));

            // two torches on the tread of a stair: as it turns a corner, its step grows over one of them
            bag.clearContent();
            put(s, in, Map.of(Spot.whole(4, 0, 4), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH)));
            hand(p, new ItemStack(Items.TORCH));
            s.check(click(s, side(in, 8, 0, 9, Direction.UP)) && click(s, side(in, 9, 0, 9, Direction.UP)), "no torches on the tread of a stair");
            s.check(at(s, in, 8, 1, 9).is(Blocks.TORCH) && at(s, in, 9, 1, 9).is(Blocks.TORCH), "on the tread there stand " + at(s, in, 8, 1, 9) + " and " + at(s, in, 9, 1, 9));
            p.setYRot(Direction.EAST.toYRot());
            hand(p, new ItemStack(Items.OAK_STAIRS));
            s.check(click(s, HandRows.floor(in, 4, 5)), "no second stair");
            s.check(at(s, in, 8, 1, 9).isAir() != at(s, in, 9, 1, 9).isAir(), "round the corner there stand " + at(s, in, 8, 1, 9) + " and " + at(s, in, 9, 1, 9) + " on " + TinyBlock.in(s.level, in).state(Spot.whole(4, 0, 4)));
            counts(s, p, Items.TORCH, 0, WHOLE - 1);
            opens(s, in);
            s.ok();
        });
    }

    /** A trapdoor that is opened takes the ground from a torch, and the place from a chest: what lay in that one is on the ground. */
    private static void opens(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        bag.clearContent();
        final BlockState trapdoor = Blocks.OAK_TRAPDOOR.defaultBlockState();
        put(s, in, Map.of(Spot.whole(10, 0, 12), trapdoor.setValue(TrapDoorBlock.HALF, Half.TOP), Spot.whole(5, 0, 12), trapdoor.setValue(TrapDoorBlock.FACING, Direction.NORTH)));
        hand(p, new ItemStack(Items.TORCH));
        // a click alone would open it
        s.check(sneaks(s, side(in, 20, 1, 24, Direction.UP)) && at(s, in, 20, 2, 24).is(Blocks.TORCH), "on a shut trapdoor there stands " + at(s, in, 20, 2, 24));
        hand(p, new ItemStack(Items.CHEST));
        s.check(sneaks(s, side(in, 10, 0, 25, Direction.UP, 0.625, 0)) && at(s, in, 10, 1, 25).is(Blocks.CHEST), "over a shut trapdoor there stands " + at(s, in, 10, 1, 25));
        hand(p, new ItemStack(Items.STICK));
        s.check(click(s, side(in, 10, 1, 25, Direction.SOUTH, 1 / 16.0, 0.3)) && p.containerMenu instanceof ChestMenu, "a chest over a trapdoor doesn't open");
        ((ChestMenu) p.containerMenu).getContainer().setItem(3, new ItemStack(Items.DIAMOND, 7));
        p.closeContainer();

        s.check(click(s, side(in, 20, 1, 24, Direction.NORTH, 0, 0.8)) && TinyBlock.in(s.level, in).state(Spot.whole(10, 0, 12)).getValue(TrapDoorBlock.OPEN), "a tiny trapdoor doesn't open");
        s.check(at(s, in, 20, 2, 24).isAir(), "over an open trapdoor there hangs " + at(s, in, 20, 2, 24));
        counts(s, p, Items.TORCH, 1, 0);
        final List<ItemEntity> fell = CellRows.falls(() -> s.check(click(s, side(in, 10, 0, 24, Direction.NORTH, 0, 0.2)), "the other trapdoor doesn't open"));
        s.check(at(s, in, 10, 1, 25).isAir(), "in an open trapdoor there stands " + at(s, in, 10, 1, 25));
        counts(s, p, Items.CHEST, 1, 0);
        final int lie = fell.stream().filter(e -> e.getItem().is(Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum();
        s.check(lie + bag.countItem(Items.DIAMOND) == 7, "of 7 diamonds in a chest that lost its place there are " + bag.countItem(Items.DIAMOND) + " in the bag and " + lie + " on the ground");
        fell.forEach(ItemEntity::discard);
    }

    // ---- what there is, by halves of tiny blocks --------------------------------------------------------------------

    private static void put(final Scene s, final BlockPos in, final Map<Integer, BlockState> more) {
        if (!(s.level.getBlockEntity(in) instanceof TinyBlockEntity)) s.level.setBlock(in, TinyBlockEntity.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        final TinyBlockEntity here = (TinyBlockEntity) s.level.getBlockEntity(in);
        here.put(here.cells().with(more));
    }

    private static BlockState at(final Scene s, final BlockPos in, final int x, final int y, final int z) {
        return TinyBlock.in(s.level, in).state(Spot.small(x, y, z));
    }

    /** The real ground below, where a small piece would stand. */
    private static BlockHitResult floor(final BlockPos in, final int x, final int z) {
        return new BlockHitResult(Vec3.atLowerCornerOf(in).add((x + 0.5) / SIDE, 0, (z + 0.5) / SIDE), Direction.UP, in.below(), false);
    }

    private static boolean sneaks(final Scene s, final BlockHitResult at) {
        final ServerPlayer p = s.who.player();
        p.setShiftKeyDown(true);
        try {
            return click(s, at);
        } finally {
            p.setShiftKeyDown(false);
        }
    }

    /** The middle of a side of one place. */
    private static BlockHitResult side(final BlockPos in, final int x, final int y, final int z, final Direction side) {
        return side(in, x, y, z, side, 0, 0.5);
    }

    /**
     * @param deep how far inside that side
     * @param up   how high on it
     */
    private static BlockHitResult side(final BlockPos in, final int x, final int y, final int z, final Direction side, final double deep, final double up) {
        final Vec3 middle = new Vec3(x + 0.5, y + (side.getAxis() == Direction.Axis.Y ? 0.5 : up), z + 0.5);
        return new BlockHitResult(Vec3.atLowerCornerOf(in).add(middle.relative(side, 0.5 - deep).scale(1.0 / SIDE)), side, in, false);
    }

    private static void counts(final Scene s, final ServerPlayer p, final Item kind, final int real, final int tiny) {
        final int is = p.getInventory().countItem(kind);
        s.check(is == real && count(p, kind) == tiny, "of " + kind + " there are " + is + " and " + count(p, kind) + " tiny ones, and should be " + real + " and " + tiny);
    }
}
