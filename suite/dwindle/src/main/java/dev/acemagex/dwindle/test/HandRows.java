package dev.acemagex.dwindle.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.cells.Kind;
import dev.acemagex.dwindle.cells.Piece;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.hands.Hands;
import dev.acemagex.dwindle.hands.Heap;
import dev.acemagex.dwindle.hands.Pile;
import dev.acemagex.dwindle.hands.Pouch;
import dev.acemagex.dwindle.hands.Pouched;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** The rows about tiny hands: what they set down and take up, and that nothing of it is ever doubled or lost. Test only. */
final class HandRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final double ONE = 1.0 / TinyCells.SIDE;
    /** A tick of this row's own time does so many steps, or the server would stand still. */
    static final int AT_ONCE = 256;

    private HandRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("tiny-sets", HandRows::sets);
        rows.put("tiny-circle", HandRows::circle);
        rows.put("tiny-sum", s -> sum(s, new Item[] {Items.STONE, Items.DIRT, Items.OAK_SLAB, Items.OAK_FENCE, Items.POPPY}));
        rows.put("tiny-same", HandRows::same);
    }

    // ---- one by one -------------------------------------------------------------------------------------------------

    /** By the real click: each stands as a real one would, joins its neighbours, costs what it should, and is refused where it should be. */
    private static void sets(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(2, 0, 0);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        p.setYRot(Direction.SOUTH.toYRot());
        // in land that was only just loaded it lists nobody, and then nobody is in the way
        s.until(200, () -> !s.level.getEntitiesOfClass(Player.class, p.getBoundingBox()).isEmpty(), "the game to list who stands there", () -> {
            bag.clearContent();
            final ItemStack stone = hand(p, new ItemStack(Items.STONE, 64));
            s.check(click(s, floor(in, 8, 8)), "a tiny stone can't be set down");
            s.check(at(s, in, 8, 0, 8).is(Blocks.STONE) && TinyBlock.in(s.level, in).standing() == 1, "on the ground there stands " + at(s, in, 8, 0, 8));
            counts(s, p, Items.STONE, 63, 4095);
            s.check(click(s, face(in, 8, 0, 8, Direction.UP, 0.5)) && at(s, in, 8, 1, 8).is(Blocks.STONE), "no second one on top of it");
            counts(s, p, Items.STONE, 63, 4094);
            s.check(bag.getSelected() == stone, "the hand holds " + bag.getSelected());

            hand(p, new ItemStack(Items.OAK_STAIRS));
            s.check(click(s, face(in, 8, 1, 8, Direction.WEST, 0.8)), "no stairs beside it");
            final BlockState stairs = at(s, in, 7, 1, 8);
            s.check(stairs.is(Blocks.OAK_STAIRS) && stairs.getValue(StairBlock.FACING) == p.getDirection() && stairs.getValue(StairBlock.HALF) == Half.TOP, "the stairs stand as " + stairs);
            // the last of the real ones: its heap lies in the hand
            s.check(Heap.in(bag.getSelected()) != null && Heap.in(bag.getSelected()).count() == 4095, "after the last real one the hand holds " + bag.getSelected());

            bag.clearContent();
            hand(p, new ItemStack(Items.OAK_SLAB, 2));
            s.check(click(s, floor(in, 2, 2)) && click(s, face(in, 2, 0, 2, Direction.UP, 0.5)), "no slab on a slab");
            s.check(at(s, in, 2, 0, 2).getValue(SlabBlock.TYPE) == SlabType.DOUBLE && at(s, in, 2, 1, 2).isAir(), "two slabs are " + at(s, in, 2, 0, 2));
            counts(s, p, Items.OAK_SLAB, 1, 4094);
            takes(s, in, 2, 0, 2);
            // and as many as make a real one are one again
            counts(s, p, Items.OAK_SLAB, 2, 0);

            bag.clearContent();
            hand(p, new ItemStack(Items.OAK_FENCE));
            s.check(click(s, floor(in, 9, 8)) && at(s, in, 9, 0, 8).getValue(FenceBlock.WEST), "a fence doesn't join the stone beside it");
            takes(s, in, 8, 0, 8);
            s.check(!at(s, in, 9, 0, 8).getValue(FenceBlock.WEST), "a fence holds on to a stone that is gone");

            // what the game lets fall a tick later
            bag.clearContent();
            hand(p, new ItemStack(Items.SAND));
            s.check(click(s, floor(in, 5, 12)), "no sand");
            hand(p, new ItemStack(Items.CACTUS));
            s.check(click(s, face(in, 5, 0, 12, Direction.UP, 0.5)) && at(s, in, 5, 1, 12).is(Blocks.CACTUS), "no cactus on sand");
            takes(s, in, 5, 0, 12);
            s.check(at(s, in, 5, 1, 12).isAir(), "a cactus stands on nothing");
            counts(s, p, Items.CACTUS, 1, 0);

            bag.clearContent();
            hand(p, new ItemStack(Items.DIRT));
            s.check(click(s, floor(in, 12, 12)), "no earth");
            hand(p, new ItemStack(Items.POPPY));
            s.check(!click(s, face(in, 9, 0, 8, Direction.UP, 0.5)), "a flower grows on a fence");
            s.check(click(s, face(in, 12, 0, 12, Direction.UP, 0.5)) && at(s, in, 12, 1, 12).is(Blocks.POPPY), "no flower on earth");
            takes(s, in, 12, 0, 12);
            s.check(at(s, in, 12, 1, 12).isAir(), "a flower stands on nothing");
            counts(s, p, Items.DIRT, 1, 0);
            counts(s, p, Items.POPPY, 1, 0);

            // beside a real block a fence joins that, and a flower grows on real earth
            s.level.setBlock(in.east(), Blocks.STONE.defaultBlockState(), 2);
            s.level.setBlock(in.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            s.check(click(s, floor(in, 3, 12)) && at(s, in, 3, 0, 12).is(Blocks.POPPY), "no flower on real earth");
            hand(p, new ItemStack(Items.OAK_FENCE));
            s.check(click(s, floor(in, 15, 4)) && at(s, in, 15, 0, 4).getValue(FenceBlock.EAST), "a fence doesn't join a real wall");
            refused(s, in);
        });
    }

    private static void refused(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        bag.clearContent();
        hand(p, new ItemStack(Items.STONE, 2));
        final TinyCells was = TinyBlock.in(s.level, in);
        final Consumer<String> same = what -> {
            s.check(CellRows.same(TinyBlock.in(s.level, in), was), what + " changes what stands there");
            s.check(bag.countItem(Items.STONE) == 2 && count(p, Items.STONE) == 0, what + " costs something");
        };
        // where something real stands already
        final BlockPos grass = in.south();
        s.level.setBlock(grass, Blocks.SHORT_GRASS.defaultBlockState(), 2);
        s.check(!click(s, floor(grass, 8, 8)) && s.level.getBlockState(grass).is(Blocks.SHORT_GRASS), "a tiny stone takes the place of real grass");
        // where they stand themselves
        s.check(!click(s, floor(s.at, 8, 8)) && s.level.getBlockState(s.at).isAir(), "a tiny stone is set into whoever sets it");
        for (final Class<? extends Event> kind : List.<Class<? extends Event>>of(BlockEvent.EntityPlaceEvent.class, BlockEvent.BreakEvent.class)) {
            forbidden(kind, () -> {
                final boolean sets = kind == BlockEvent.EntityPlaceEvent.class;
                if (sets) s.check(!click(s, floor(in, 5, 5)) && !click(s, floor(s.at.offset(0, 0, 3), 8, 8)), "it is set down where that is forbidden");
                else s.check(Hands.take(p, in, Spot.whole(9, 0, 8)).isPresent(), "it is taken where that is forbidden");
            });
            same.accept("what is forbidden");
        }
        s.check(s.level.getBlockState(s.at.offset(0, 0, 3)).isAir(), "an empty block is left where it was forbidden");

        // a full bag: what is left of a real one has no place
        for (int i = 0; i < bag.items.size(); i++) if (bag.items.get(i).isEmpty()) bag.items.set(i, new ItemStack(Items.STICK, 64));
        s.check(!click(s, floor(in, 5, 5)), "what is left of a stone has no place");
        same.accept("a full bag");
        // and what is taken up then lies there, all of a kind together
        final List<ItemEntity> fell = CellRows.falls(() -> takes(s, in, 9, 0, 8));
        s.check(fell.size() == 1 && Heap.in(fell.getFirst().getItem()) != null && Heap.in(fell.getFirst().getItem()).count() == 1, "with a full bag there fell " + fell);

        // what does nothing yet stays, such as the small workbench of the trial house, and nothing is set down over a small piece
        bag.clearContent();
        final TinyBlockEntity here = (TinyBlockEntity) s.level.getBlockEntity(in);
        here.put(here.cells().with(Map.of(Spot.small(10, 0, 10), Blocks.CRAFTING_TABLE.defaultBlockState())));
        s.check(Hands.take(p, in, Spot.small(10, 0, 10)).isPresent(), "a small workbench is taken up");
        hand(p, new ItemStack(Items.STONE));
        s.check(!click(s, floor(in, 5, 5)) && count(p, Items.STONE) == 0, "a stone is set over a small workbench");
        here.put(here.cells().with(Map.of(Spot.small(10, 0, 10), Blocks.AIR.defaultBlockState())));

        // what their computer asks for is looked at here
        Hands.asked(p, in, Spot.whole(15, 0, 4));
        s.check(!at(s, in, 15, 0, 4).isAir(), "one far away is taken");
        s.stands(s.level, Vec3.atBottomCenterOf(in).add(2.5 * ONE, 0, -3.5 * ONE));
        Hands.asked(p, in, Spot.whole(7, 1, 8));
        Hands.asked(p, in, Spot.whole(8, 1, 8));
        s.check(at(s, in, 7, 1, 8).isAir() && !at(s, in, 8, 1, 8).isAir(), "of two asked for in one tick there are left " + at(s, in, 7, 1, 8) + " and " + at(s, in, 8, 1, 8));
        s.stands(s.level, Vec3.atBottomCenterOf(s.at));

        // in creative nothing is used up and nothing gained
        p.setGameMode(GameType.CREATIVE);
        bag.clearContent();
        hand(p, new ItemStack(Items.STONE));
        s.check(click(s, floor(in, 5, 5)) && at(s, in, 5, 0, 5).is(Blocks.STONE), "in creative nothing is set down");
        takes(s, in, 5, 0, 5);
        s.check(bag.countItem(Items.STONE) == 1 && count(p, Items.STONE) == 0, "in creative a stone costs or gives something");
        p.setGameMode(GameType.SURVIVAL);

        // the last one leaves air
        bag.clearContent();
        TinyBlock.in(s.level, in).forEach((spot, state) -> s.check(Hands.take(p, in, spot).isEmpty(), "it can't be taken up: " + state));
        s.check(s.level.getBlockState(in).isAir(), "an empty block is left");

        // grown, they keep what they have and set none of it down
        bag.clearContent();
        hand(p, Heap.of(new Pile(Kind.of(Items.STONE), 7)));
        s.check(s.types("dwindle grow @") == 1, "they can't grow");
        s.later(2, () -> {
            s.check(!click(s, floor(in, 8, 8)) && s.level.getBlockState(in).isAir(), "a large hand sets a tiny stone down");
            counts(s, p, Items.STONE, 0, 7);
            s.ok();
        });
    }

    // ---- the whole circle -------------------------------------------------------------------------------------------

    enum Way { HEAP, POUCH, POUCH_THROWN_AWAY }

    /**
     * One real stone is set down as all its tiny ones, and with the last one it is a real stone again. Opened, they are taken up, and are one
     * real stone in the bag: after every step all of it is there.
     */
    private static void circle(final Scene s) {
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> circle(s, 0));
    }

    private static void circle(final Scene s, final int way) {
        if (way == Way.values().length) {
            s.ok();
            return;
        }
        final Way how = Way.values()[way];
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(3, 0, 0);
        bag.clearContent();
        hand(p, new ItemStack(Items.STONE));
        if (how != Way.HEAP) bag.setItem(9, new ItemStack(Pouch.ITEM.get()));
        final Lying lying = new Lying(s);
        circle(s, 0, in, lying, how, () -> {
            lying.close();
            s.check(s.level.getBlockState(in).isAir(), how + ": something is left where the stone was");
            s.check(bag.countItem(Items.STONE) == 1 && count(p, Items.STONE) == 0, how + ": in the end there are " + bag.countItem(Items.STONE) + " stones and " + count(p, Items.STONE) + " tiny ones");
            circle(s, way + 1);
        });
    }

    private static void circle(final Scene s, final int from, final BlockPos in, final Lying lying, final Way how, final Runnable then) {
        final ServerPlayer p = s.who.player();
        for (int i = from; i < from + AT_ONCE; i++) {
            final int spot = i % TinyCells.SIZE;
            final BlockPos c = Spot.place(spot);
            if (i < TinyCells.SIZE) {
                final ItemStack real = p.getInventory().getSelected().is(Items.STONE) ? p.getInventory().getSelected() : ItemStack.EMPTY;
                final BlockHitResult on = c.getY() == 0 ? floor(in, c.getX(), c.getZ()) : face(in, c.getX(), c.getY() - 1, c.getZ(), Direction.UP, 0.5);
                final String why = Hands.set(p, InteractionHand.MAIN_HAND, Kind.of(Items.STONE), real, on).map(Component::getString).orElse("");
                s.check(why.isEmpty(), how + ": stone " + i + " can't be set down: " + why);
            } else {
                s.check(Hands.take(p, in, spot).isEmpty(), how + ": stone " + spot + " can't be taken up");
                if (how == Way.POUCH_THROWN_AWAY && spot == TinyCells.SIZE / 2) throwsAway(p, 9);
            }
            final boolean whole = s.level.getBlockState(in).is(Blocks.STONE);
            s.check(whole == (i == TinyCells.SIZE - 1), how + ", step " + i + ": there is " + s.level.getBlockState(in));
            final long all = all(s, p, lying, List.of(in)).getOrDefault(Kind.of(Items.STONE), 0L) + (whole ? TinyCells.SIZE : 0);
            if (whole) GradeRows.puts(s, in, GradeRows.full(Piece.of(Blocks.STONE.defaultBlockState())));
            s.check(all == TinyCells.SIZE, how + ", step " + i + ": there are " + all + " tiny stones");
        }
        if (from + AT_ONCE < 2 * TinyCells.SIZE) {
            s.later(1, () -> circle(s, from + AT_ONCE, in, lying, how, then));
            return;
        }
        lying.picks(p);
        final long all = all(s, p, lying, List.of(in)).getOrDefault(Kind.of(Items.STONE), 0L);
        s.check(all == TinyCells.SIZE, how + ", with all picked up: there are " + all + " tiny stones");
        then.run();
    }

    static void throwsAway(final ServerPlayer p, final int slot) {
        p.drop(p.getInventory().removeItemNoUpdate(slot), false, true);
    }

    // ---- what comes back --------------------------------------------------------------------------------------------

    /** What comes back is what went in, and nobody else gets it a second time. */
    private static void same(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(2, 0, 0);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            bag.clearContent();
            picked(s, p);

            // its bucket would be gone
            bag.clearContent();
            hand(p, new ItemStack(Items.POWDER_SNOW_BUCKET));
            s.check(!click(s, floor(in, 8, 8)) && bag.countItem(Items.POWDER_SNOW_BUCKET) == 1 && s.level.getBlockState(in).isAir(), "a tiny hand empties a bucket of powder snow");

            // powder that would be stone in water: it is refused there, and where it stands already it stays what it is
            bag.clearContent();
            hand(p, new ItemStack(Items.WHITE_CONCRETE_POWDER));
            s.check(click(s, floor(in, 15, 8)), "no powder");
            s.level.setBlock(in.east(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.WATERLOGGED, true), 2);
            s.check(!click(s, floor(in, 15, 4)) && at(s, in, 15, 0, 4).isAir(), "beside water there stands " + at(s, in, 15, 0, 4));
            counts(s, p, Items.WHITE_CONCRETE_POWDER, 0, 4095);
            hand(p, new ItemStack(Items.STONE));
            s.check(click(s, floor(in, 14, 8)) && at(s, in, 15, 0, 8).is(Blocks.WHITE_CONCRETE_POWDER), "powder beside water became " + at(s, in, 15, 0, 8));
            takes(s, in, 15, 0, 8);
            counts(s, p, Items.WHITE_CONCRETE_POWDER, 1, 0);

            takes(s, in, 14, 0, 8);
            bag.clearContent();
            hand(p, Heap.of(new Pile(Kind.of(Items.STONE), 1)));
            s.check(click(s, floor(in, 5, 5)) && count(p, Items.STONE) == 0, "the last tiny stone of a heap isn't set down");

            // somebody takes the whole block while they are asked
            final Consumer<BlockEvent.BreakEvent> miner = e -> s.level.removeBlock(in, false);
            NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, miner);
            final List<ItemEntity> fell;
            try {
                fell = CellRows.falls(() -> Hands.take(p, in, Spot.whole(5, 0, 5)));
            } finally {
                NeoForge.EVENT_BUS.unregister(miner);
            }
            s.check(fell.size() == 1 && count(p, Items.STONE) == 0, "a stone that went with its block is in the bag too: there fell " + fell);
            s.check(new Pouched(List.of(new Pile(Kind.of(Items.STONE), 3), new Pile(Kind.of(Items.STONE), 4)), 0).count(Kind.of(Items.STONE)) == 7, "a pouch that names a kind twice loses some");
            s.ok();
        });
    }

    /** Heaps and pouches on the ground. */
    private static void picked(final Scene s, final ServerPlayer p) {
        final Inventory bag = p.getInventory();
        final ItemEntity heap = lies(s, p.position().add(0.5, 0, 0), Heap.of(new Pile(Kind.of(Items.STONE), 5)));
        heap.playerTouch(p);
        s.check(!heap.isRemoved() && count(p, Items.STONE) == 0, "a heap flies to a tiny player over half a block");
        heap.setPos(p.position());
        heap.setTarget(UUID.randomUUID());
        heap.playerTouch(p);
        s.check(!heap.isRemoved() && count(p, Items.STONE) == 0, "a heap that lies there for somebody else is taken");
        heap.setTarget(null);
        // as a backpack that picks up does it: it looks whether something is there, and takes it
        final List<ItemStack> twice = new ArrayList<>();
        final Consumer<ItemEntityPickupEvent.Pre> backpack = e -> {
            if (!e.getItemEntity().getItem().isEmpty()) twice.add(e.getItemEntity().getItem().copy());
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ItemEntityPickupEvent.Pre.class, backpack);
        try {
            heap.playerTouch(p);
        } finally {
            NeoForge.EVENT_BUS.unregister(backpack);
        }
        s.check(heap.isRemoved() && count(p, Items.STONE) == 5, "of a heap of 5 there are " + count(p, Items.STONE) + " in the bag");
        s.check(twice.isEmpty(), "a backpack gets a second time what is in the bag: " + twice);

        p.setGameMode(GameType.CREATIVE);
        for (int i = 0; i < bag.items.size(); i++) if (bag.items.get(i).isEmpty()) bag.items.set(i, new ItemStack(Items.STICK));
        for (final ItemStack one : List.of(Heap.of(new Pile(Kind.of(Items.DIRT), 5)), new ItemStack(Pouch.ITEM.get()))) {
            final ItemEntity there = lies(s, p.position(), one.copy());
            there.playerTouch(p);
            s.check(!there.isRemoved() && ItemStack.matches(there.getItem(), one), "in creative a full bag swallows " + one);
            there.discard();
        }
        p.setGameMode(GameType.SURVIVAL);
    }

    private static ItemEntity lies(final Scene s, final Vec3 at, final ItemStack what) {
        final ItemEntity out = new ItemEntity(s.level, at.x, at.y, at.z, what, 0, 0, 0);
        out.setNoPickUpDelay();
        s.level.addFreshEntity(out);
        return out;
    }

    // ---- whatever happens -------------------------------------------------------------------------------------------

    private static final int EACH = 6;
    private static final int STEPS = 8000;

    /** Thousands of steps at random, by a hand that builds, clears away, sorts its bag, loses the pouch and dies: of every kind all is there after each. */
    static void sum(final Scene s, final Item[] kinds) {
        sum(s, Arrays.stream(kinds).map(ItemStack::new).toList());
    }

    static void sum(final Scene s, final List<ItemStack> kinds) {
        s.level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(false, s.server);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            final Inventory bag = s.who.player().getInventory();
            bag.clearContent();
            for (int i = 0; i < kinds.size(); i++) bag.setItem(i, kinds.get(i).copyWithCount(EACH));
            bag.setItem(kinds.size(), new ItemStack(Pouch.ITEM.get()));
            sum(s, kinds.stream().map(k -> GradeRows.kind(s, k)).toList(), 0, RandomSource.create(20270101), new Lying(s), new int[8]);
        });
    }

    private static void sum(final Scene s, final List<Kind> kinds, final int from, final RandomSource random, final Lying lying, final int[] did) {
        final List<BlockPos> ground = new ArrayList<>();
        for (final BlockPos b : BlockPos.betweenClosed(s.at.offset(2, 0, 2), s.at.offset(3, 1, 3))) ground.add(b.immutable());
        for (int i = from; i < from + AT_ONCE / 2; i++) {
            final ServerPlayer p = s.who.player();
            final String what = step(s, p, ground, random, lying, did);
            final Map<Kind, Long> all = all(s, s.who.player(), lying, ground);
            for (final Kind kind : kinds) {
                final long are = all.getOrDefault(kind, 0L);
                s.check(are == (long) EACH * kind.whole(), "step " + i + ", " + what + ": of " + kind + " there are " + are);
            }
            // the last thing of all needs something that stands
            if (i >= STEPS && ground.stream().anyMatch(in -> TinyBlock.in(s.level, in).standing() > 0)) {
                ends(s, ground, lying, did);
                return;
            }
            // the last thing of all needs something that stands
            if (i >= STEPS && ground.stream().anyMatch(in -> TinyBlock.in(s.level, in).standing() > 0)) {
                ends(s, ground, lying, did);
                return;
            }
        }
        s.later(1, () -> sum(s, kinds, from + AT_ONCE / 2, random, lying, did));
    }

    private static void ends(final Scene s, final List<BlockPos> ground, final Lying lying, final int[] did) {
        full(s, ground, lying, did);
        lying.close();
        LOG.info("[dwindle-test] {} {} set down, {} refused, {} taken up, {} clicks in the bag, {} times thrown away, {} picked up, {} deaths, {} heaps on the ground", s.row, did[0], did[1], did[2], did[3], did[4], did[5], did[6], did[7]);
        for (int i = 0; i < did.length; i++) s.check(did[i] > 0, "the row never did thing " + i);
        s.ok();
    }

    /** With no room at all in the bag, what is taken up lies on the ground. Chance alone doesn't bring that about in every row. */
    private static void full(final Scene s, final List<BlockPos> ground, final Lying lying, final int[] did) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        for (int i = 0; i < bag.items.size(); i++) {
            if (!bag.items.get(i).isEmpty() && !bag.items.get(i).is(Items.STICK)) throwsAway(p, i);
            bag.items.set(i, new ItemStack(Items.STICK));
        }
        for (final BlockPos in : ground) {
            final List<Integer> there = new ArrayList<>();
            TinyBlock.in(s.level, in).forEach((spot, state) -> there.add(spot));
            if (there.isEmpty()) continue;
            final Map<?, Long> before = all(s, p, lying, ground);
            final int spot = there.getFirst();
            s.check(Hands.take(p, in, spot).isEmpty() && TinyBlock.in(s.level, in).state(spot).isAir(), "with a full bag it stays where it is");
            s.check(bag.items.stream().allMatch(i -> i.is(Items.STICK)), "a full bag still takes something in");
            final Map<?, Long> now = all(s, p, lying, ground);
            s.check(now.equals(before), "taken up with a full bag, " + before + " are " + now);
            did[7]++;
            return;
        }
        s.check(false, "in the end nothing stands that could be taken up");
    }

    private static String step(final Scene s, final ServerPlayer p, final List<BlockPos> ground, final RandomSource random, final Lying lying, final int[] did) {
        final Inventory bag = p.getInventory();
        final int dice = random.nextInt(1000);
        if (dice < 480) {
            bag.selected = random.nextInt(9);
            final ItemStack held = bag.getSelected();
            final Pile pile = held.is(Heap.ITEM) ? Heap.in(held) : Pouch.chosen(held);
            final Kind kind = pile != null ? pile.kind() : Kind.of(held, s.level.registryAccess()).orElseThrow();
            final BlockHitResult at = anywhere(s, ground, random);
            if (at == null) return "nothing to aim at";
            final boolean stands = Hands.set(p, InteractionHand.MAIN_HAND, kind, pile != null ? ItemStack.EMPTY : held, at).isEmpty();
            did[stands ? 0 : 1]++;
            return (stands ? "set down " : "refused ") + kind;
        }
        if (dice < 800) {
            final BlockPos in = ground.get(random.nextInt(ground.size()));
            final List<Integer> there = new ArrayList<>();
            TinyBlock.in(s.level, in).forEach((spot, state) -> there.add(spot));
            if (there.isEmpty()) return "nothing to take";
            final int before = lying.all.size();
            Hands.take(p, in, there.get(random.nextInt(there.size())));
            did[2]++;
            did[7] += lying.all.size() - before;
            return "taken up";
        }
        if (dice < 940) {
            // as with the mouse in the open bag: pick up, lay down, both buttons
            p.inventoryMenu.clicked(9 + random.nextInt(36), random.nextInt(2), ClickType.PICKUP, p);
            did[3]++;
            return "clicked";
        }
        if (dice < 950) {
            final int slot = random.nextInt(bag.items.size());
            if (bag.items.get(slot).isEmpty()) return "nothing to throw";
            throwsAway(p, slot);
            did[4]++;
            return "thrown away";
        }
        if (dice < 965) {
            did[5] += lying.picks(p);
            return "picked up";
        }
        if (dice < 980) {
            // a bag that is full, and one that has room again
            final boolean fill = random.nextBoolean();
            for (int i = 0; i < bag.items.size(); i++) {
                if (fill && bag.items.get(i).isEmpty()) bag.items.set(i, new ItemStack(Items.STICK));
                else if (!fill && bag.items.get(i).is(Items.STICK)) bag.items.set(i, ItemStack.EMPTY);
            }
            return fill ? "filled the bag" : "emptied the bag";
        }
        if (dice < 998) {
            Hands.chooses(p, random.nextBoolean() ? 1 : -1);
            return "turned the wheel";
        }
        if (did[6] >= 3) return "lived on";
        did[6]++;
        // what the hand of the open bag holds falls too, as the game does it when somebody leaves
        p.kill();
        s.who.wakes(false);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        return "died";
    }

    /** A face of something that stands there, or of the ground. */
    private static BlockHitResult anywhere(final Scene s, final List<BlockPos> ground, final RandomSource random) {
        final BlockPos in = ground.get(random.nextInt(ground.size()));
        final List<Integer> there = new ArrayList<>();
        final TinyCells cells = TinyBlock.in(s.level, in);
        cells.forEach((spot, state) -> there.add(spot));
        if (there.isEmpty() || random.nextInt(4) == 0) return s.level.getBlockState(in.below()).is(Blocks.STONE) ? floor(in, random.nextInt(TinyCells.SIDE), random.nextInt(TinyCells.SIDE)) : null;
        final int spot = there.get(random.nextInt(there.size()));
        final BlockPos c = Spot.place(spot);
        final Direction d = Direction.getRandom(random);
        final int side = Spot.small(spot) ? 2 * TinyCells.SIDE : TinyCells.SIDE;
        // not out of the ground that is counted
        final BlockPos to = in.offset(Math.floorDiv(c.getX() + d.getStepX(), side), Math.floorDiv(c.getY() + d.getStepY(), side), Math.floorDiv(c.getZ() + d.getStepZ(), side));
        if (!ground.contains(to)) return null;
        final AABB box = cells.state(spot).getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
        final Vec3 half = new Vec3(d.getStepX() * box.getXsize() / 2, d.getStepY() * box.getYsize() / 2, d.getStepZ() * box.getZsize() / 2);
        return new BlockHitResult(Vec3.atLowerCornerOf(in).add(Vec3.atLowerCornerOf(c).add(box.getCenter()).add(half).scale(1.0 / side)), d, in, false);
    }

    // ---- what there is ----------------------------------------------------------------------------------------------

    /** What fell to the ground, and still lies there: so far from the spawn the game lists no entities. */
    static final class Lying implements AutoCloseable {
        private final List<ItemEntity> all = new ArrayList<>();
        private final Consumer<EntityJoinLevelEvent> sees;

        Lying(final Scene s) {
            sees = e -> {
                if (e.getEntity() instanceof ItemEntity i && i.level() == s.level && i.distanceToSqr(Vec3.atCenterOf(s.at)) < 24 * 24) all.add(i);
            };
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, sees);
        }

        int picks(final ServerPlayer p) {
            int out = 0;
            for (final ItemEntity i : List.copyOf(all)) {
                if (i.isRemoved()) continue;
                i.setNoPickUpDelay();
                // somebody tiny goes there: nothing flies to them
                i.setPos(p.position());
                i.playerTouch(p);
                if (i.isRemoved()) out++;
            }
            all.removeIf(ItemEntity::isRemoved);
            return out;
        }

        @Override
        public void close() {
            NeoForge.EVENT_BUS.unregister(sees);
        }
    }

    /** All there is of each kind, in tiny ones: in the world, in the bag and in the hand of the open bag, and on the ground. */
    static Map<Kind, Long> all(final Scene s, final ServerPlayer p, @Nullable final Lying lying, final List<BlockPos> ground) {
        final Map<Kind, Long> out = new HashMap<>();
        for (final BlockPos in : ground) TinyBlock.in(s.level, in).pieces((spot, piece) -> adds(out, piece));
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) adds(s, out, p.getInventory().getItem(i));
        adds(s, out, p.inventoryMenu.getCarried());
        if (lying != null) for (final ItemEntity i : lying.all) if (!i.isRemoved()) adds(s, out, i.getItem());
        return out;
    }

    /** Counted here by itself: what the hands think it is worth is what is tried. */
    private static void adds(final Map<Kind, Long> out, final Piece piece) {
        final BlockState s = piece.state();
        if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) return;
        if (s.is(Blocks.POTTED_POPPY)) {
            out.merge(new Kind(Kind.of(Items.FLOWER_POT).id(), piece.own()), 1L, Long::sum);
            out.merge(Kind.of(Items.POPPY), 1L, Long::sum);
            return;
        }
        final long n = s.is(Blocks.OAK_SLAB) && s.getValue(SlabBlock.TYPE) == SlabType.DOUBLE ? 2 : s.is(Blocks.CANDLE) ? s.getValue(CandleBlock.CANDLES) : 1;
        out.merge(new Kind(Kind.of(s.is(Blocks.WALL_TORCH) ? Blocks.TORCH : s.getBlock()).id(), piece.own()), n, Long::sum);
    }

    private static void adds(final Scene s, final Map<Kind, Long> out, final ItemStack stack) {
        final Pile heap = Heap.in(stack);
        final Pouched pouch = Pouch.in(stack);
        if (heap != null) out.merge(heap.kind(), (long) heap.count(), Long::sum);
        else if (pouch != null) pouch.kinds().forEach(k -> out.merge(k.kind(), (long) k.count(), Long::sum));
        else if (!stack.isEmpty()) Kind.of(stack, s.level.registryAccess()).ifPresent(k -> out.merge(k, (long) stack.getCount() * k.whole(), Long::sum));
    }

    /** Tiny ones of a kind in the bag. */
    static long count(final ServerPlayer p, final Item kind) {
        return count(p, Kind.of(kind));
    }

    static long count(final ServerPlayer p, final Kind kind) {
        long out = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            final Pile heap = Heap.in(p.getInventory().getItem(i));
            if (heap != null && heap.kind().equals(kind)) out += heap.count();
            final Pouched pouch = Pouch.in(p.getInventory().getItem(i));
            if (pouch != null) out += pouch.count(kind);
        }
        return out;
    }

    private static void counts(final Scene s, final ServerPlayer p, final Item kind, final int real, final int tiny) {
        final int is = p.getInventory().countItem(kind);
        s.check(is == real && count(p, kind) == tiny, "of " + kind + " there are " + is + " and " + count(p, kind) + " tiny ones, and should be " + real + " and " + tiny);
    }

    // ---- the hand ---------------------------------------------------------------------------------------------------

    /** In a free place of the hotbar, which the hand then holds. */
    static ItemStack hand(final ServerPlayer p, final ItemStack with) {
        final Inventory bag = p.getInventory();
        bag.selected = bag.getFreeSlot();
        bag.setItem(bag.selected, with);
        return with;
    }

    /** As the game does it when somebody clicks with what the hand holds. */
    static boolean click(final Scene s, final BlockHitResult at) {
        final ServerPlayer p = s.who.player();
        return p.gameMode.useItemOn(p, s.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, at).consumesAction();
    }

    static void takes(final Scene s, final BlockPos in, final int x, final int y, final int z) {
        s.check(Hands.take(s.who.player(), in, Spot.whole(x, y, z)).isEmpty() && at(s, in, x, y, z).isAir(), "it can't be taken up: " + at(s, in, x, y, z));
    }

    static BlockState at(final Scene s, final BlockPos in, final int x, final int y, final int z) {
        return TinyBlock.in(s.level, in).state(Spot.whole(x, y, z));
    }

    /** The real ground below a real block, where this tiny one would stand. */
    static BlockHitResult floor(final BlockPos in, final int x, final int z) {
        return new BlockHitResult(Vec3.atLowerCornerOf(in).add((x + 0.5) * ONE, 0, (z + 0.5) * ONE), Direction.UP, in.below(), false);
    }

    /** A side of a tiny block, so high up on it. */
    static BlockHitResult face(final BlockPos in, final int x, final int y, final int z, final Direction side, final double up) {
        final Vec3 on = new Vec3(x + 0.5 + side.getStepX() * 0.5, y + (side.getAxis() == Direction.Axis.Y ? 0.5 + side.getStepY() * 0.5 : up), z + 0.5 + side.getStepZ() * 0.5);
        return new BlockHitResult(Vec3.atLowerCornerOf(in).add(on.scale(ONE)), side, in, false);
    }

    /** Something else says no while this is done. */
    static void forbidden(final Class<? extends Event> kind, final Runnable what) {
        final Consumer<Event> says = e -> {
            if (kind.isInstance(e)) ((ICancellableEvent) e).setCanceled(true);
        };
        listens(kind, says);
        try {
            what.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(says);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Event> void listens(final Class<T> kind, final Consumer<Event> says) {
        NeoForge.EVENT_BUS.addListener(kind, (Consumer<T>) (Consumer<?>) says);
    }
}
