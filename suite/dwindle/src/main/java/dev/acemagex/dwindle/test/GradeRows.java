package dev.acemagex.dwindle.test;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.dwindle.cells.Keeper;
import dev.acemagex.dwindle.cells.Kind;
import dev.acemagex.dwindle.cells.Piece;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyItem;
import dev.acemagex.dwindle.hands.Hands;
import dev.acemagex.dwindle.hands.Heap;
import dev.acemagex.dwindle.hands.Pile;
import dev.acemagex.dwindle.hands.Pouch;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * The rows about what tiny blocks carry, and about what they make again together. The {@code own} ones take a name for it, and the
 * {@code grade} ones a grade: those need Qualia with its test pack beside this mod (testing/world-qualia.json). Test only.
 */
final class GradeRows {

    private static final int LAST = TinyCells.SIDE - 1;
    /** So far off that no start of the world has loaded it. */
    private static final int FAR = 4096;

    private GradeRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("own-opens", GradeRows::opens);
        rows.put("own-whole", s -> whole(s, named(Items.OAK_PLANKS, "Fine"), false));
        rows.put("own-sum", s -> HandRows.sum(s, List.of(new ItemStack(Items.STONE), named(Items.STONE, "Fine"), new ItemStack(Items.OAK_SLAB), named(Items.OAK_SLAB, "Fine"), named(Items.OAK_SLAB, "Poor"), named(Items.FLOWER_POT, "Fine"),
                new ItemStack(Items.POPPY))));
        rows.put("grade-carves", GradeRows::carves);
        rows.put("grade-whole", s -> whole(s, graded(s, Items.OAK_PLANKS, 90), true));
        rows.put("grade-circle", s -> CarveRows.circle(s, graded(s, Items.STONE, 90)));
        rows.put("grade-sum", s -> CarveRows.sum(s, List.of(List.of(graded(s, Items.OAK_PLANKS, 90)), List.of(graded(s, Items.OAK_PLANKS, 40)), List.of(new ItemStack(Items.OAK_PLANKS)))));
    }

    static ItemStack named(final Item what, final String name) {
        final ItemStack out = new ItemStack(what);
        out.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return out;
    }

    /** As a command would write it: no row names Qualia. */
    private static ItemStack graded(final Scene s, final Item what, final int percent) {
        try {
            final var read = new ItemParser(s.level.registryAccess()).parse(new StringReader(what + "[qualia:values={format:1,values:{\"qualia_test:purity\":" + percent + "}}]"));
            return new ItemStack(read.item(), 1, read.components());
        } catch (final CommandSyntaxException ex) {
            throw new IllegalStateException("Qualia isn't here, or writes its values in another way", ex);
        }
    }

    static Kind kind(final Scene s, final ItemStack real) {
        return Kind.of(real, s.level.registryAccess()).orElseThrow();
    }

    /** What the real block there would be as an item, by who keeps that. */
    static Kind standing(final Scene s, final BlockPos at) {
        final ItemStack one = new ItemStack(s.level.getBlockState(at).getBlock());
        Keeper.now().lifts(s.level, at, one);
        Keeper.now().lays(s.level, at, one);
        return kind(s, one);
    }

    private static long count(final ServerPlayer p, final Kind kind) {
        return HandRows.count(p, kind);
    }

    /** Real ones in the bag that are just like this. */
    private static int real(final ServerPlayer p, final ItemStack like) {
        int out = 0;
        for (final ItemStack i : p.getInventory().items) if (ItemStack.isSameItemSameComponents(i, like)) out += i.getCount();
        return out;
    }

    // ---- off the world ----------------------------------------------------------------------------------------------

    private static boolean tooMuch(final Map<Integer, Piece> all) {
        try {
            TinyCells.NONE.set(all);
            return false;
        } catch (final IllegalArgumentException e) {
            return true;
        }
    }

    /** A block with a name is opened, its tiny ones carry it wherever they go, and they never become one number with plain ones. */
    private static void opens(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(2, 0, 0);
        final ItemStack stone = named(Items.STONE, "Fine");
        final Kind fine = kind(s, stone);
        final Kind plain = Kind.of(Items.STONE);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            for (final boolean pouch : new boolean[] {false, true}) {
                bag.clearContent();
                if (pouch) bag.setItem(20, new ItemStack(Pouch.ITEM.get()));
                HandRows.hand(p, stone.copyWithCount(2));
                s.check(HandRows.click(s, HandRows.floor(in, 5, 5)) && count(p, fine) == TinyCells.SIZE - 1 && count(p, plain) == 0 && real(p, stone) == 1, "a stone with a name isn't opened, or its tiny ones have none");
                HandRows.hand(p, new ItemStack(Items.STONE));
                s.check(HandRows.click(s, HandRows.floor(in, 7, 5)) && count(p, fine) == TinyCells.SIZE - 1 && count(p, plain) == TinyCells.SIZE - 1, "there are " + count(p, fine) + " with a name and " + count(p, plain) + " plain ones");
                s.check(TinyBlock.in(s.level, in).piece(Spot.whole(5, 0, 5)).equals(new Piece(Blocks.STONE.defaultBlockState(), fine.own())), "it stands there without its name");
                HandRows.takes(s, in, 5, 0, 5);
                s.check(real(p, stone) == 2 && count(p, fine) == 0 && real(p, new ItemStack(Items.STONE)) == 0, "4096 with a name are " + real(p, stone) + " real ones more");
                HandRows.takes(s, in, 7, 0, 5);
                s.check(real(p, new ItemStack(Items.STONE)) == 1 && count(p, plain) == 0, "4096 plain ones are no plain stone");
            }
            s.check(fine.lines(s.level).getFirst().getString().equals("Fine") && plain.lines(s.level).isEmpty(), "a tiny stone with a name says " + fine.lines(s.level));
            two(s, p, in);

            // in one real block they may carry as much as eight long names, and the same name counts once
            final Map<Integer, Piece> long8 = new HashMap<>();
            for (int i = 0; i < 16; i++) long8.put(i, new Piece(Blocks.STONE.defaultBlockState(), kind(s, named(Items.STONE, i % 8 + "a".repeat(900))).own()));
            s.check(TinyCells.NONE.set(long8).standing() == 16, "eight long names are too much for a real block");
            long8.put(16, new Piece(Blocks.STONE.defaultBlockState(), kind(s, named(Items.STONE, 8 + "a".repeat(900))).own()));
            s.check(tooMuch(long8), "nine long names fit into a real block");
            // little on the disk, and far more when it is read
            final ListTag parts = new ListTag();
            for (int i = 0; i < 900; i++) parts.add(new CompoundTag());
            final CompoundTag many = new CompoundTag();
            many.put("parts", parts);
            final ItemStack heavy = new ItemStack(Items.STONE);
            heavy.set(DataComponents.CUSTOM_DATA, CustomData.of(many));
            s.check(Kind.of(heavy, s.level.registryAccess()).isEmpty(), "a stone with 900 empty parts can be opened");

            // far more than any name or grade: it stays whole
            bag.clearContent();
            final ItemStack story = new ItemStack(Items.STONE);
            story.set(DataComponents.LORE, new ItemLore(Collections.nCopies(30, Component.literal("once there was a stone that had been a mountain"))));
            HandRows.hand(p, story);
            s.check(!HandRows.click(s, HandRows.floor(in, 9, 9)) && real(p, story) == 1 && s.level.getBlockState(in).isAir(), "a stone with a whole story is opened");
            s.ok();
        });
    }

    /** What stands together in one place is alike, or it would come back as something else. */
    private static void two(final Scene s, final ServerPlayer p, final BlockPos in) {
        final Inventory bag = p.getInventory();
        final ItemStack slab = named(Items.OAK_SLAB, "Fine");
        bag.clearContent();
        HandRows.hand(p, Heap.of(new Pile(kind(s, slab), 2)));
        s.check(HandRows.click(s, HandRows.floor(in, 2, 2)), "no slab with a name");
        final int with = bag.selected;
        HandRows.hand(p, Heap.of(new Pile(Kind.of(Items.OAK_SLAB), 2)));
        s.check(!HandRows.click(s, HandRows.face(in, 2, 0, 2, Direction.UP, 0.5)) && count(p, Kind.of(Items.OAK_SLAB)) == 2, "a plain slab goes onto one with a name");
        bag.selected = with;
        s.check(HandRows.click(s, HandRows.face(in, 2, 0, 2, Direction.UP, 0.5)) && count(p, kind(s, slab)) == 0, "two slabs with the same name don't go together");
        HandRows.takes(s, in, 2, 0, 2);
        s.check(count(p, kind(s, slab)) == 2 && count(p, Kind.of(Items.OAK_SLAB)) == 2, "of two slabs with a name there come back " + count(p, kind(s, slab)));

        final ItemStack pot = named(Items.FLOWER_POT, "Fine");
        final ItemStack flower = named(Items.POPPY, "Fine");
        bag.clearContent();
        HandRows.hand(p, Heap.of(new Pile(kind(s, pot), 1)));
        s.check(HandRows.click(s, HandRows.floor(in, 4, 4)), "no pot with a name");
        final int[] pots = {-1};
        TinyBlock.in(s.level, in).forEach((spot, b) -> pots[0] = b.is(Blocks.FLOWER_POT) ? spot : pots[0]);
        final int there = pots[0];
        final Vec3 on = Vec3.atLowerCornerOf(in).add(Spot.corner(there).add(0.25, 0.1, 0.25).scale(1.0 / TinyCells.SIDE));
        final BlockHitResult look = new BlockHitResult(on, Direction.UP, in, false);
        HandRows.hand(p, Heap.of(new Pile(kind(s, flower), 1)));
        s.check(!HandRows.click(s, look) && count(p, kind(s, flower)) == 1, "a flower with a name goes into a pot, which can't keep it");
        HandRows.hand(p, Heap.of(new Pile(Kind.of(Items.POPPY), 1)));
        s.check(HandRows.click(s, look) && count(p, Kind.of(Items.POPPY)) == 0, "no flower in a pot with a name");
        s.check(Hands.take(p, in, there).isEmpty() && count(p, kind(s, pot)) == 1 && count(p, Kind.of(Items.POPPY)) == 1, "the pot comes back without its name, or its flower with it");
    }

    // ---- a real block again -----------------------------------------------------------------------------------------

    static Map<Integer, Piece> full(final Piece of) {
        final Map<Integer, Piece> out = new HashMap<>();
        for (int i = 0; i < TinyCells.SIZE; i++) out.put(i, of);
        return out;
    }

    static TinyBlockEntity puts(final Scene s, final BlockPos in, final Map<Integer, Piece> what) {
        s.level.setBlock(in, Blocks.AIR.defaultBlockState(), 2);
        s.level.setBlock(in, TinyBlockEntity.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        final TinyBlockEntity out = (TinyBlockEntity) s.level.getBlockEntity(in);
        out.put(TinyCells.NONE.set(what));
        return out;
    }

    /**
     * 4,096 that are alike and carry the same are the real block that they were, whoever sets the last one down and however long the others
     * have lain there. With a single one that is different they stay tiny.
     */
    private static void whole(final Scene s, final ItemStack real, final boolean keeps) {
        final ServerPlayer p = s.who.player();
        final ServerPlayer other = s.joinsToo("dw_b_whole").player();
        final BlockPos in = s.at.offset(2, 0, 0);
        final Kind fine = kind(s, real);
        final BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
        final Piece one = new Piece(planks, fine.own());
        final int hole = Spot.whole(3, LAST, 3);

        final BlockState log = Blocks.OAK_LOG.defaultBlockState();
        final Map<Integer, Piece> logs = full(Piece.of(log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X)));
        s.check(Piece.of(log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X)).equals(TinyCells.NONE.set(logs).all()), "logs that lie are no lying log");
        logs.put(7, Piece.of(log));
        s.check(TinyCells.NONE.set(logs).all() == null && TinyCells.NONE.set(full(Piece.of(Blocks.OAK_SLAB.defaultBlockState()))).all() == null, "one log that stands among lying ones, or slabs, are a real block");

        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        other.teleportTo(s.level, s.at.getX() + 0.5, s.at.getY(), s.at.getZ() - 1.5, 0, 0);
        s.later(2, () -> {
            p.getInventory().clearContent();
            other.getInventory().clearContent();
            // one plain one among the fine: it stays tiny, until that one is fine too
            final Map<Integer, Piece> odd = full(one);
            odd.put(hole, Piece.AIR);
            odd.put(Spot.whole(9, 9, 9), Piece.of(planks));
            puts(s, in, odd);
            sets(s, other, in, real);
            s.check(s.level.getBlockState(in).is(TinyBlockEntity.BLOCK.get()) && TinyBlock.in(s.level, in).standing() == TinyCells.SIZE, "with one plain one among them they are " + s.level.getBlockState(in));
            s.check(Hands.take(p, in, Spot.whole(9, 9, 9)).isEmpty() && count(p, Kind.of(Items.OAK_PLANKS)) == 1, "the plain one doesn't come back plain");
            s.check(s.level.getBlockState(in).is(TinyBlockEntity.BLOCK.get()), "with a hole they are " + s.level.getBlockState(in));

            final Map<Integer, Piece> all = full(one);
            all.put(hole, Piece.AIR);
            puts(s, in, all);
            sets(s, other, in, real);
            s.check(s.level.getBlockState(in) == planks, "with the last one set down by somebody else they are " + s.level.getBlockState(in));
            if (keeps) s.check(standing(s, in).equals(fine), "fine ones make a block of " + standing(s, in));
            breaks(s, in, keeps ? real : new ItemStack(Items.OAK_PLANKS));
            unloaded(s, other, all, real, keeps);
        });
    }

    /** The last one, into the hole in the top. */
    private static void sets(final Scene s, final ServerPlayer p, final BlockPos in, final ItemStack real) {
        p.getInventory().clearContent();
        HandRows.hand(p, Heap.of(new Pile(kind(s, real), 1)));
        final String why = Hands.set(p, InteractionHand.MAIN_HAND, kind(s, real), ItemStack.EMPTY, HandRows.face(in, 3, LAST - 1, 3, Direction.UP, 0.5)).map(Component::getString).orElse("");
        s.check(why.isEmpty() && count(p, kind(s, real)) == 0, "the last one can't be set down: " + why + ", and there are " + count(p, kind(s, real)));
    }

    private static void breaks(final Scene s, final BlockPos in, final ItemStack gives) {
        final List<ItemEntity> fell = CellRows.falls(() -> s.level.destroyBlock(in, true));
        s.check(fell.size() == 1 && ItemStack.matches(fell.getFirst().getItem(), gives), "broken by a large hand it gives " + fell + ", not " + gives.getComponentsPatch());
        fell.getFirst().discard();
    }

    /** The same with the land let go of, and read again from the disk, before the last one comes. */
    private static void unloaded(final Scene s, final ServerPlayer p, final Map<Integer, Piece> all, final ItemStack real, final boolean keeps) {
        final BlockPos far = s.at.offset(FAR, 0, FAR);
        final ChunkPos c = new ChunkPos(far);
        s.level.setChunkForced(c.x, c.z, true);
        final ChunkAccess before = s.level.getChunk(far);
        puts(s, far, all);
        final boolean[] left = {false};
        final Consumer<ChunkEvent.Unload> leaves = e -> {
            if (e.getChunk() == before) left[0] = true;
        };
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class, leaves);
        // land that is still being made keeps a server from stopping: its neighbours finish first
        s.later(60, () -> {
            s.level.setChunkForced(c.x, c.z, false);
            s.until(1200, () -> left[0], "the land to be let go of", () -> {
                NeoForge.EVENT_BUS.unregister(leaves);
                s.level.setChunkForced(c.x, c.z, true);
                s.check(s.level.getChunk(far) != before, "the land was never let go of");
                sets(s, p, far, real);
                s.check(s.level.getBlockState(far).is(Blocks.OAK_PLANKS), "after the land was read again they are " + s.level.getBlockState(far));
                breaks(s, far, keeps ? real : new ItemStack(Items.OAK_PLANKS));
                s.level.setChunkForced(c.x, c.z, false);
                s.ok();
            });
        });
    }

    // ---- with a grade -----------------------------------------------------------------------------------------------

    /** A real block's grade goes over to its pixels, all of it and once: none stays behind where it stood, and none is made. */
    private static void carves(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(2, 0, 0);
        final ItemStack real = graded(s, Items.OAK_PLANKS, 90);
        final Kind fine = kind(s, real);
        final Kind plain = Kind.of(Items.OAK_PLANKS);
        bag.clearContent();
        stands(s, in, real);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            // forbidden: it is the same block as before
            HandRows.forbidden(BlockEvent.BreakEvent.class, () -> s.check(Hands.take(p, in, Spot.whole(3, LAST, 3)).isPresent(), "it is carved though somebody forbids it"));
            s.check(standing(s, in).equals(fine), "a block that nobody may carve is " + standing(s, in) + " from then on");

            s.check(Hands.take(p, in, Spot.whole(3, LAST, 3)).isEmpty() && count(p, fine) == 1 && count(p, plain) == 0, "a pixel of fine planks isn't fine");
            final List<Component> says = fine.lines(s.level);
            s.check(says.size() == 1 && says.getFirst().getString().contains("90"), "a fine pixel says " + says);
            // a plain one in its hole makes no block, and comes back plain
            HandRows.hand(p, Heap.of(new Pile(plain, 1)));
            s.check(HandRows.click(s, HandRows.face(in, 3, LAST - 1, 3, Direction.UP, 0.5)) && s.level.getBlockState(in).is(TinyBlockEntity.BLOCK.get()), "with a plain pixel in it, it is " + s.level.getBlockState(in));
            HandRows.takes(s, in, 3, LAST, 3);
            s.check(count(p, fine) == 1 && count(p, plain) == 1, "there come back " + count(p, fine) + " fine and " + count(p, plain) + " plain ones");
            bag.selected = bag.findSlotMatchingItem(Heap.of(new Pile(fine, 1)));
            s.check(HandRows.click(s, HandRows.face(in, 3, LAST - 1, 3, Direction.UP, 0.5)) && s.level.getBlockState(in).is(Blocks.OAK_PLANKS) && standing(s, in).equals(fine), "with its own pixel back it is " + s.level.getBlockState(in));
            breaks(s, in, real);

            // nothing of it stays where it stood: what is set there by a command later is plain
            stands(s, in, real);
            s.check(Hands.take(p, in, 0).isEmpty(), "it can't be carved");
            final List<ItemEntity> fell = CellRows.falls(() -> s.level.destroyBlock(in, true));
            final Piece rest = fell.size() == 1 ? TinyItem.in(fell.getFirst().getItem()).map(c -> c.cells().remains()).orElse(null) : null;
            s.check(rest != null && rest.own().equals(fine.own()), "what is left of fine planks falls as " + fell);
            fell.forEach(ItemEntity::discard);
            s.level.setBlock(in, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            breaks(s, in, new ItemStack(Items.OAK_PLANKS));

            // cobblestone never had the stone's grade, and a pixel of it has none
            bag.clearContent();
            stands(s, in, graded(s, Items.STONE, 90));
            HandRows.hand(p, new ItemStack(Items.DIAMOND_PICKAXE));
            s.check(Hands.take(p, in, 0).isEmpty() && count(p, Kind.of(Items.COBBLESTONE)) == 1, "a fine stone without Silk Touch gives no plain cobblestone");
            s.ok();
        });
    }

    private static void stands(final Scene s, final BlockPos in, final ItemStack real) {
        s.level.setBlock(in, Block.byItem(real.getItem()).defaultBlockState(), 2);
        Keeper.now().lays(s.level, in, real);
        s.check(standing(s, in).equals(kind(s, real)), "Qualia doesn't keep the grade: " + standing(s, in));
    }
}
