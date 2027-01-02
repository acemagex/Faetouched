package dev.acemagex.dwindle.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.cells.Keeper;
import dev.acemagex.dwindle.cells.Kind;
import dev.acemagex.dwindle.cells.Kinds;
import dev.acemagex.dwindle.cells.Piece;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyItem;
import dev.acemagex.dwindle.hands.Hands;
import dev.acemagex.dwindle.hands.Pouch;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.HashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SimpleExplosionDamageCalculator;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** The rows about carving: what a pixel of a real block gives, what becomes of the rest, and that nothing of it is ever doubled or lost. Test only. */
final class CarveRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int LAST = TinyCells.SIDE - 1;
    private static final String TOOL = "dwindle.tiny.tool";
    private static final String CRUMBLES = "dwindle.tiny.crumbles";

    private CarveRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("carve-gives", CarveRows::gives);
        rows.put("carve-rest", CarveRows::rest);
        rows.put("carve-large", CarveRows::large);
        rows.put("carve-circle", CarveRows::circle);
        rows.put("carve-sum", CarveRows::sum);
    }

    private static ItemStack silk(final Scene s, final Item tool) {
        final ItemStack out = new ItemStack(tool);
        out.enchant(s.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        return out;
    }

    /** A real block there, and nobody beside it was told. */
    private static void stands(final Scene s, final BlockPos in, final BlockState real) {
        s.level.setBlock(in, Blocks.AIR.defaultBlockState(), 2);
        s.level.setBlock(in, real, 2);
    }

    // ---- what a pixel gives -----------------------------------------------------------------------------------------

    /** With each tool what a large hand gets with it, and where that is no plain block nothing happens, but for a word. */
    private static void gives(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos in = s.at.offset(2, 0, 0);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            refuses(s, in, Blocks.STONE, ItemStack.EMPTY, TOOL);
            refuses(s, in, Blocks.OBSIDIAN, silk(s, Items.IRON_PICKAXE), TOOL);
            refuses(s, in, Blocks.DIAMOND_ORE, new ItemStack(Items.IRON_PICKAXE), CRUMBLES);
            refuses(s, in, Blocks.GLASS, ItemStack.EMPTY, CRUMBLES);
            refuses(s, in, Blocks.OAK_LEAVES, ItemStack.EMPTY, CRUMBLES);
            refuses(s, in, Blocks.CLAY, new ItemStack(Items.IRON_SHOVEL), CRUMBLES);
            gives(s, in, Blocks.STONE, new ItemStack(Items.IRON_PICKAXE), Items.COBBLESTONE);
            gives(s, in, Blocks.STONE, silk(s, Items.IRON_PICKAXE), Items.STONE);
            gives(s, in, Blocks.DIAMOND_ORE, silk(s, Items.IRON_PICKAXE), Items.DIAMOND_ORE);
            gives(s, in, Blocks.GLASS, silk(s, Items.IRON_PICKAXE), Items.GLASS);
            gives(s, in, Blocks.OAK_LEAVES, silk(s, Items.IRON_HOE), Items.OAK_LEAVES);
            gives(s, in, Blocks.GRASS_BLOCK, ItemStack.EMPTY, Items.DIRT);
            gives(s, in, Blocks.OAK_PLANKS, ItemStack.EMPTY, Items.OAK_PLANKS);
            // one in ten is flint
            for (int i = 0; i < 30; i++) gives(s, in, Blocks.GRAVEL, ItemStack.EMPTY, Items.GRAVEL);
            // what is no plain full block, or does something
            for (final Block b : List.of(Blocks.OAK_STAIRS, Blocks.CHEST, Blocks.REDSTONE_BLOCK, Blocks.BEDROCK, Blocks.SLIME_BLOCK, Blocks.CRAFTING_TABLE, Blocks.FARMLAND)) {
                stands(s, in, b.defaultBlockState());
                Hands.take(p, in, Spot.whole(8, 8, 8));
                s.check(s.level.getBlockState(in).is(b), "a tiny hand carves " + b);
            }
            forbidden(s, in);
            ruled(s, in);
            words(s, in);
        });
    }

    private static void refuses(final Scene s, final BlockPos in, final Block real, final ItemStack tool, final String why) {
        final ServerPlayer p = s.who.player();
        p.getInventory().clearContent();
        HandRows.hand(p, tool);
        stands(s, in, real.defaultBlockState());
        final Optional<Component> says = Hands.take(p, in, Spot.whole(3, LAST, 3));
        s.check(says.isPresent() && says.get().getContents() instanceof TranslatableContents t && t.getKey().equals(why), real + " with " + tool + " says " + says);
        s.check(s.level.getBlockState(in).is(real) && HandRows.all(s, p, null, List.of(in)).size() == (tool.isEmpty() ? 0 : 1), real + " with " + tool + " gives something");
    }

    private static void gives(final Scene s, final BlockPos in, final Block real, final ItemStack tool, final Item what) {
        final ServerPlayer p = s.who.player();
        p.getInventory().clearContent();
        HandRows.hand(p, tool);
        stands(s, in, real.defaultBlockState());
        final Consumer<BlockEvent.BreakEvent> sees = e -> s.check(e.getState().is(TinyBlockEntity.BLOCK.get()), "to other mods a whole " + e.getState() + " broke");
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, sees);
        try {
            s.check(Hands.take(p, in, Spot.whole(3, LAST, 3)).isEmpty(), real + " can't be carved with " + tool);
        } finally {
            NeoForge.EVENT_BUS.unregister(sees);
        }
        final TinyCells left = TinyBlock.in(s.level, in);
        s.check(left.rest() != null && left.rest().is(real) && left.left() == TinyCells.SIZE - 1 && left.state(Spot.whole(3, LAST, 3)).isAir(), "of " + real + " there is left " + left.left() + " of " + left.rest());
        s.check(HandRows.count(p, what) == 1, real + " with " + tool + " gives " + HandRows.count(p, what) + " " + what);
        final int kinds = HandRows.all(s, p, null, List.of()).size();
        s.check(kinds == (tool.isEmpty() ? 1 : 2), real + " with " + tool + " gives " + kinds + " kinds of things");
    }

    /** Somebody else says no: it is the real block again, and nothing came of it. */
    private static void forbidden(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        p.getInventory().clearContent();
        HandRows.hand(p, silk(s, Items.IRON_PICKAXE));
        stands(s, in, Blocks.STONE.defaultBlockState());
        s.level.setBlock(in.above(), Blocks.TORCH.defaultBlockState(), 2);
        final List<ItemEntity> fell = CellRows.falls(() -> HandRows.forbidden(BlockEvent.BreakEvent.class, () -> s.check(Hands.take(p, in, Spot.whole(8, LAST, 8)).isPresent(), "it is carved where that is forbidden")));
        s.check(s.level.getBlockState(in).is(Blocks.STONE) && s.level.getBlockState(in.above()).is(Blocks.TORCH) && fell.isEmpty() && HandRows.count(p, Items.STONE) == 0,
                "where it is forbidden there stands " + s.level.getBlockState(in) + ", and there fell " + fell);
        s.level.setBlock(in.above(), Blocks.AIR.defaultBlockState(), 2);

        // sand that hangs in the air since nobody ever touched it
        final BlockPos hangs = in.above(2);
        stands(s, hangs, Blocks.SAND.defaultBlockState());
        s.level.getBlockTicks().clearArea(new BoundingBox(hangs));
        HandRows.forbidden(BlockEvent.BreakEvent.class, () -> s.check(Hands.take(p, hangs, Spot.whole(8, LAST, 8)).isPresent(), "sand is carved where that is forbidden"));
        s.check(s.level.getBlockState(hangs).is(Blocks.SAND) && !s.level.getBlockTicks().hasScheduledTick(hangs, Blocks.SAND), "where it is forbidden, sand that hung in the air falls");
        s.level.setBlock(hangs, Blocks.AIR.defaultBlockState(), 2);
    }

    /** Where the game's rule says that blocks leave nothing, a pixel leaves nothing. */
    private static void ruled(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final GameRules.BooleanValue leave = s.level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        leave.set(false, s.server);
        try {
            p.getInventory().clearContent();
            stands(s, in, Blocks.OAK_PLANKS.defaultBlockState());
            HandRows.takes(s, in, 3, LAST, 3);
            s.check(HandRows.count(p, Items.OAK_PLANKS) == 0 && TinyBlock.in(s.level, in).left() == TinyCells.SIZE - 1, "a pixel is given though the rule says that blocks leave nothing");
        } finally {
            leave.set(true, s.server);
        }
    }

    /** Held on what can't be carved the button says so once, and again only when it was let go. */
    private static void words(final Scene s, final BlockPos in) {
        final ServerPlayer p = s.who.player();
        final BlockPos near = in.west();
        stands(s, near, Blocks.STONE.defaultBlockState());
        p.getInventory().clearContent();
        s.stands(s.level, Vec3.atBottomCenterOf(s.at).add(0.45, 0, 0));
        s.who.told();
        for (int i = 0; i < 20; i++) s.later(1 + i * Hands.HELD, () -> Hands.asked(p, near, Spot.whole(0, 1, 8)));
        s.later(20 * Hands.HELD, () -> {
            final int told = s.who.told();
            s.check(told == 1, "while the button is held it says so " + told + " times");
        });
        s.later(28 * Hands.HELD, () -> Hands.asked(p, near, Spot.whole(0, 1, 8)));
        s.later(28 * Hands.HELD + 1, () -> {
            final int told = s.who.told();
            s.check(told == 1, "tried again later, it says so " + told + " times");
            s.ok();
        });
    }

    // ---- what is left -----------------------------------------------------------------------------------------------

    /** What is left holds what hung on the real one, as long as the place is there, and with all of it back it is the real one again. */
    private static void rest(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos in = s.at.offset(2, 0, 0);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            p.getInventory().clearContent();
            HandRows.hand(p, silk(s, Items.IRON_PICKAXE));
            stands(s, in, Blocks.STONE.defaultBlockState());
            s.level.setBlock(in.above(), Blocks.TORCH.defaultBlockState(), 2);
            s.level.setBlock(in.east(), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST), 2);
            HandRows.takes(s, in, 0, LAST, 0);
            sides(s, in, Direction.UP, Direction.WEST, Direction.NORTH);
            s.check(s.level.getBlockState(in.above()).is(Blocks.TORCH) && s.level.getBlockState(in.east()).is(Blocks.WALL_TORCH), "a torch falls off though its place is there");
            HandRows.takes(s, in, 1, LAST, 0);
            HandRows.takes(s, in, 8, LAST, 8);
            s.check(s.level.getBlockState(in.above()).isAir(), "a torch stands on a hole");
            HandRows.takes(s, in, LAST, 1, 1);
            s.check(s.level.getBlockState(in.east()).isAir(), "a torch hangs on a side with a hole in it");
            final ServerPlayer big = s.joinsToo("dw_b_rest").player();
            s.near(s.level.getBlockState(in).getDestroyProgress(big, s.level, in), Blocks.STONE.defaultBlockState().getDestroyProgress(big, s.level, in), 0, "what a large hand does to it in a tick");

            // a tiny block of another kind in the hole is none of the rest, and one of the same kind is
            p.getInventory().setItem(20, new ItemStack(Items.DIRT));
            sets(s, in, 8, LAST - 1, 8, Direction.UP, Items.DIRT);
            s.check(TinyBlock.in(s.level, in).left() == TinyCells.SIZE - 4 && HandRows.at(s, in, 8, LAST, 8).is(Blocks.DIRT), "earth in the hole is a part of the stone");
            HandRows.takes(s, in, 8, LAST, 8);
            sets(s, in, 8, LAST - 1, 8, Direction.UP, Items.STONE);
            sets(s, in, LAST - 1, 1, 1, Direction.EAST, Items.STONE);
            sets(s, in, 0, LAST - 1, 0, Direction.UP, Items.STONE);
            s.check(TinyBlock.in(s.level, in).left() == TinyCells.SIZE - 1, "with one missing there are " + TinyBlock.in(s.level, in).left());
            final List<ItemEntity> fell = CellRows.falls(() -> sets(s, in, 1, LAST - 1, 0, Direction.UP, Items.STONE));
            s.check(s.level.getBlockState(in) == Blocks.STONE.defaultBlockState() && s.level.getBlockEntity(in) == null && fell.isEmpty(), "with all of it back there stands " + s.level.getBlockState(in) + ", and there fell " + fell);
            s.check(HandRows.count(p, Items.STONE) == 0, "with all of it back there are " + HandRows.count(p, Items.STONE) + " in the bag");

            // as it lay, and as it grew
            for (final BlockState real : List.of(Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 3))) {
                stands(s, in, real);
                HandRows.takes(s, in, 5, LAST, 5);
                sets(s, in, 5, LAST - 1, 5, Direction.UP, real.getBlock().asItem());
                final BlockState now = s.level.getBlockState(in);
                s.check(now.is(real.getBlock()) && (now == real || now.hasProperty(LeavesBlock.PERSISTENT) && now.getValue(LeavesBlock.PERSISTENT)), real + " was mended and is " + now);
            }
            read(s, in);
            beside(s, in);
            s.ok();
        });
    }

    /** As after the world was left: still that block, with that hole. */
    private static void read(final Scene s, final BlockPos in) {
        stands(s, in, Blocks.STONE.defaultBlockState());
        HandRows.takes(s, in, 3, 4, 0);
        final TinyBlockEntity here = (TinyBlockEntity) s.level.getBlockEntity(in);
        final BlockEntity again = BlockEntity.loadStatic(in, s.level.getBlockState(in), here.saveWithFullMetadata(s.level.registryAccess()), s.level.registryAccess());
        final TinyCells now = ((TinyBlockEntity) again).cells();
        s.check(now.rest() == here.cells().rest() && now.left() == TinyCells.SIZE - 1 && CellRows.same(now, here.cells()), "read again there are left " + now.left() + " of " + now.rest());
    }

    /** What stands on it, and what goes through it, goes by what it was; and no command for a trial house takes it away. */
    private static void beside(final Scene s, final BlockPos in) {
        for (final Block plant : List.of(Blocks.POPPY, Blocks.OAK_SAPLING)) {
            stands(s, in, Blocks.DIRT.defaultBlockState());
            s.level.setBlock(in.above(), plant.defaultBlockState(), 2);
            HandRows.takes(s, in, 0, 3, 0);
            HandRows.takes(s, in, 0, LAST, 0);
            s.check(s.level.getBlockState(in.above()).is(plant), plant + " falls though the middle of its ground is there");
            CellRows.falls(() -> HandRows.takes(s, in, 8, LAST, 8)).forEach(ItemEntity::discard);
            s.check(s.level.getBlockState(in.above()).isAir(), plant + " stands on a hole");
        }

        stands(s, in, Blocks.STONE.defaultBlockState());
        s.level.setBlock(in.above(), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, true), 2);
        s.check(s.level.hasNeighborSignal(in.east()), "a lever on a whole stone gives nothing to what is beside the stone");
        HandRows.takes(s, in, 0, 3, 0);
        s.check(s.level.hasNeighborSignal(in.east()), "redstone stops at a carved stone");
        s.level.setBlock(in.above(), Blocks.AIR.defaultBlockState(), 2);

        s.types("execute as @ run dwindle house away");
        s.check(TinyBlock.in(s.level, in).left() == TinyCells.SIZE - 1, "the command for the trial house takes a carved stone away");
    }

    private static void sets(final Scene s, final BlockPos in, final int x, final int y, final int z, final Direction side, final Item what) {
        final ServerPlayer p = s.who.player();
        final String why = Hands.set(p, InteractionHand.MAIN_HAND, Kind.of(what), real(p, what), HandRows.face(in, x, y, z, side, 0.5)).map(Component::getString).orElse("");
        s.check(why.isEmpty(), what + " can't be set into the hole: " + why);
    }

    private static ItemStack real(final ServerPlayer p, final Item what) {
        final Inventory bag = p.getInventory();
        for (final ItemStack i : bag.items) if (i.is(what)) return i;
        return ItemStack.EMPTY;
    }

    /** Which sides let light through. */
    private static void sides(final Scene s, final BlockPos in, final Direction... open) {
        for (final Direction d : Direction.values()) {
            final boolean shut = s.level.getBlockState(in).getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d));
            s.check(shut != List.of(open).contains(d), "the side " + d + " is " + (shut ? "shut" : "open"));
            s.check(shut == Block.isFaceFull(s.level.getBlockState(in).getOcclusionShape(s.level, in), d), "light goes another way than the side " + d + " says");
        }
    }

    // ---- a large hand -----------------------------------------------------------------------------------------------

    /** A large hand gets of the rest what its tool gives of a whole one, hole and all, and nothing where that is nothing. */
    private static void large(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos in = s.at.offset(2, 0, 0);
        final BlockPos to = s.at.offset(-3, 0, -3);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            final ServerPlayer big = s.joinsToo("dw_b_large").player();
            CarryRows.looks(s, big, Vec3.atBottomCenterOf(s.at.north(2)), Direction.SOUTH);
            p.getInventory().clearContent();
            HandRows.hand(p, silk(s, Items.DIAMOND_PICKAXE));

            final ItemStack whole = one(s, broken(s, big, in, Blocks.STONE, silk(s, Items.IRON_PICKAXE)));
            s.check(left(whole) == TinyCells.SIZE - 1 && TinyItem.in(whole).get().cells().rest().is(Blocks.STONE), "of a carved stone one gets " + whole);
            s.check(whole.getHoverName().getContents() instanceof TranslatableContents t && t.getKey().equals("dwindle.carved.name"), "it is called " + whole.getHoverName());
            s.check(CarryRows.puts(s, big, whole, to), "it can't be set down");
            s.check(HandRows.at(s, to, 4, LAST, 4).isAir() && TinyBlock.in(s.level, to).left() == TinyCells.SIZE - 1, "set down it is another: " + TinyBlock.in(s.level, to).left());

            final ItemStack rough = one(s, broken(s, big, in, Blocks.STONE, new ItemStack(Items.IRON_PICKAXE)));
            s.check(left(rough) == TinyCells.SIZE - 1 && TinyItem.in(rough).get().cells().rest().is(Blocks.COBBLESTONE), "of a carved stone without Silk Touch one gets " + rough);
            s.check(broken(s, big, in, Blocks.STONE, ItemStack.EMPTY).isEmpty(), "a bare hand gets a carved stone");
            s.check(broken(s, big, in, Blocks.DIAMOND_ORE, new ItemStack(Items.IRON_PICKAXE)).isEmpty(), "a carved ore is taken whole without Silk Touch");
            s.check(broken(s, big, in, Blocks.GLASS, ItemStack.EMPTY).isEmpty(), "carved glass is taken whole without Silk Touch");

            // what stands in the hole stays when the rest crumbles, and makes it whole when it became the same
            final ItemStack plank = one(s, broken(s, big, in, Blocks.STONE, ItemStack.EMPTY, Blocks.OAK_PLANKS));
            s.check(TinyItem.in(plank).get().cells().standing() == 1 && left(plank) == 0, "of a plank in a stone that crumbled there is left " + plank);
            final List<ItemStack> full = broken(s, big, in, Blocks.STONE, new ItemStack(Items.IRON_PICKAXE), Blocks.COBBLESTONE);
            s.check(full.size() == 1 && full.getFirst().is(Items.COBBLESTONE) && full.getFirst().getCount() == 1, "4,095 and one of cobblestone are " + full);

            // nobody's hand: a blast, or water
            HandRows.takes(s, set(s, in, Blocks.GLASS), 4, LAST, 4);
            s.check(CellRows.falls(() -> s.level.removeBlock(in, false)).isEmpty(), "carved glass that nobody took is there whole");
            HandRows.takes(s, set(s, in, Blocks.STONE), 4, LAST, 4);
            final List<ItemEntity> blown = CellRows.falls(() -> blast(s, Vec3.atCenterOf(in)));
            final ItemStack rubble = one(s, blown.stream().map(ItemEntity::getItem).toList());
            s.check(s.level.getBlockState(in).isAir() && left(rubble) == TinyCells.SIZE - 1 && TinyItem.in(rubble).get().cells().rest().is(Blocks.COBBLESTONE), "a blast leaves of a carved stone " + rubble);
            blown.forEach(ItemEntity::discard);
            s.ok();
        });
    }

    /** Strong enough for the stone that it happens in and for no other, and nobody is hurt. */
    private static void blast(final Scene s, final Vec3 at) {
        final ExplosionDamageCalculator harmless = new SimpleExplosionDamageCalculator(true, false, Optional.of(0f), Optional.empty());
        s.level.explode(null, null, harmless, at.x, at.y, at.z, 2, false, Level.ExplosionInteraction.BLOCK);
    }

    private static BlockPos set(final Scene s, final BlockPos in, final Block real) {
        stands(s, in, real.defaultBlockState());
        return in;
    }

    private static int left(final ItemStack carved) {
        return TinyItem.in(carved).map(c -> c.cells().left()).orElse(-1);
    }

    private static ItemStack one(final Scene s, final List<ItemStack> fell) {
        s.check(fell.size() == 1 && fell.getFirst().is(TinyItem.ITEM), "there fell " + fell);
        return fell.getFirst();
    }

    /** Carves one pixel off a real block, puts something else there, and lets a large hand break the rest: what falls. */
    private static List<ItemStack> broken(final Scene s, final ServerPlayer big, final BlockPos in, final Block real, final ItemStack tool, final Block... instead) {
        HandRows.takes(s, set(s, in, real), 4, LAST, 4);
        final TinyBlockEntity here = (TinyBlockEntity) s.level.getBlockEntity(in);
        for (final Block b : instead) here.put(here.cells().with(Map.of(Spot.whole(4, LAST, 4), b.defaultBlockState())));
        big.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
        final List<ItemStack> out = new ArrayList<>();
        for (final ItemEntity i : CellRows.falls(() -> s.check(big.gameMode.destroyBlock(in), "a large hand can't break it"))) {
            out.add(i.getItem().copy());
            i.discard();
        }
        s.check(s.level.getBlockState(in).isAir(), "broken, there stands " + s.level.getBlockState(in));
        return out;
    }

    // ---- the whole circle -------------------------------------------------------------------------------------------

    /**
     * One real stone is set down by a large hand and carved away to the last pixel by the same player, now tiny; they grow, and set the one
     * stone down again. After every pixel all of it is there: without a pouch, with one, and with one thrown away on the way.
     */
    private static void circle(final Scene s) {
        circle(s, new ItemStack(Items.STONE));
    }

    /** @param stone the one it is: with a name or a grade, it has that in the end */
    static void circle(final Scene s, final ItemStack stone) {
        circle(s, stone, 0);
    }

    private static void circle(final Scene s, final ItemStack stone, final int way) {
        if (way == HandRows.Way.values().length) {
            s.ok();
            return;
        }
        final HandRows.Way how = HandRows.Way.values()[way];
        final ServerPlayer p = s.who.player();
        final Inventory bag = p.getInventory();
        final BlockPos in = s.at.offset(3, 0, 0);
        s.level.setBlock(in, Blocks.AIR.defaultBlockState(), 2);
        bag.clearContent();
        final Kind kind = GradeRows.kind(s, stone);
        HandRows.hand(p, stone.copy());
        if (how != HandRows.Way.HEAP) bag.setItem(9, new ItemStack(Pouch.ITEM.get()));
        s.check(HandRows.click(s, HandRows.floor(in, 8, 8)) && s.level.getBlockState(in).is(Blocks.STONE) && bag.countItem(Items.STONE) == 0, how + ": a large hand can't set the stone down");
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        HandRows.hand(p, silk(s, Items.DIAMOND_PICKAXE));
        final HandRows.Lying lying = new HandRows.Lying(s);
        s.later(2, () -> circle(s, kind, 0, in, lying, how, () -> {
            lying.close();
            s.check(s.types("dwindle grow @") == 1, "they can't grow");
            s.later(2, () -> {
                s.check(bag.countItem(Items.STONE) == 1 && HandRows.count(p, kind) == 0, how + ": in the end there are " + bag.countItem(Items.STONE) + " stones and " + HandRows.count(p, kind) + " tiny ones");
                s.check(bag.findSlotMatchingItem(stone) >= 0, how + ": the stone in the end isn't the one it was");
                final ItemStack one = bag.removeItemNoUpdate(bag.findSlotMatchingItem(stone));
                bag.setItem(bag.selected, one);
                s.check(HandRows.click(s, HandRows.floor(in, 8, 8)) && s.level.getBlockState(in).is(Blocks.STONE) && one.isEmpty(), how + ": the stone can't be set down again");
                s.check(GradeRows.standing(s, in).equals(kind), how + ": set down again it is " + GradeRows.standing(s, in));
                circle(s, stone, way + 1);
            });
        }));
    }

    private static void circle(final Scene s, final Kind kind, final int from, final BlockPos in, final HandRows.Lying lying, final HandRows.Way how, final Runnable then) {
        final ServerPlayer p = s.who.player();
        for (int i = from; i < from + HandRows.AT_ONCE; i++) {
            s.check(Hands.take(p, in, i).isEmpty(), how + ": pixel " + i + " can't be carved");
            if (how == HandRows.Way.POUCH_THROWN_AWAY && i == TinyCells.SIZE / 2) HandRows.throwsAway(p, 9);
            final long all = HandRows.all(s, p, lying, List.of(in)).getOrDefault(kind, 0L);
            s.check(all == TinyCells.SIZE, how + ", pixel " + i + ": there are " + all);
        }
        if (from + HandRows.AT_ONCE < TinyCells.SIZE) {
            s.later(1, () -> circle(s, kind, from + HandRows.AT_ONCE, in, lying, how, then));
            return;
        }
        s.check(s.level.getBlockState(in).isAir(), how + ": carved away, there is left " + s.level.getBlockState(in));
        lying.picks(p);
        final long all = HandRows.all(s, p, lying, List.of(in)).getOrDefault(kind, 0L);
        s.check(all == TinyCells.SIZE, how + ", with all picked up: there are " + all);
        then.run();
    }

    // ---- whatever happens -------------------------------------------------------------------------------------------

    /** What becomes one another, by the tool, is counted together. */
    private static final List<List<Item>> KINDS = List.of(List.of(Items.STONE, Items.COBBLESTONE), List.of(Items.OAK_PLANKS), List.of(Items.DIRT));
    private static final int STEPS = 6000;

    /**
     * Thousands of steps at random: pixels carved with one tool or the other, set back into the holes or anywhere, and the rest carried about
     * by a large hand. Of every kind all is there after each.
     */
    private static void sum(final Scene s) {
        sum(s, KINDS.stream().map(k -> k.stream().map(ItemStack::new).toList()).toList());
    }

    /** @param of what stands there at first, each with what it becomes */
    static void sum(final Scene s, final List<List<ItemStack>> of) {
        final List<List<Kind>> kinds = of.stream().map(k -> k.stream().map(i -> GradeRows.kind(s, i)).toList()).toList();
        final ServerPlayer p = s.who.player();
        final ServerPlayer big = s.joinsToo("dw_b_sum").player();
        final List<BlockPos> ground = new ArrayList<>();
        for (final BlockPos b : BlockPos.betweenClosed(s.at.offset(2, 0, 2), s.at.offset(3, 0, 3))) ground.add(b.immutable());
        for (int i = 0; i < of.size(); i++) {
            final ItemStack first = of.get(i).getFirst();
            s.level.setBlock(ground.get(i), Block.byItem(first.getItem()).defaultBlockState(), 2);
            Keeper.now().lays(s.level, ground.get(i), first);
        }
        CarryRows.looks(s, big, Vec3.atBottomCenterOf(s.at.offset(2, 0, -1)), Direction.SOUTH);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            p.getInventory().clearContent();
            p.getInventory().setItem(20, new ItemStack(Pouch.ITEM.get()));
            // the tool stays in this one slot: nothing else may come to lie there, and a hand holds nothing outside the hotbar
            p.getInventory().selected = 0;
            p.getInventory().setItem(0, silk(s, Items.DIAMOND_PICKAXE));
            sum(s, kinds, big, 0, ground, RandomSource.create(20270102), new int[5]);
        });
    }

    private static void sum(final Scene s, final List<List<Kind>> kinds, final ServerPlayer big, final int from, final List<BlockPos> ground, final RandomSource random, final int[] did) {
        for (int i = from; i < from + HandRows.AT_ONCE / 2; i++) {
            final String what = step(s, kinds, big, ground, random, did);
            final Map<Kind, Long> all = new HashMap<>(HandRows.all(s, s.who.player(), null, ground));
            for (final BlockPos g : ground) {
                final BlockState real = s.level.getBlockState(g);
                if (Kinds.carved(s.level, g, real)) all.merge(GradeRows.standing(s, g), (long) TinyCells.SIZE, Long::sum);
            }
            for (final List<Kind> kind : kinds) {
                final long are = kind.stream().mapToLong(k -> all.getOrDefault(k, 0L)).sum();
                s.check(are == TinyCells.SIZE, "step " + i + ", " + what + ": of " + kind + " there are " + are);
            }
        }
        if (from < STEPS) {
            s.later(1, () -> sum(s, kinds, big, from + HandRows.AT_ONCE / 2, ground, random, did));
            return;
        }
        LOG.info("[dwindle-test] {} {} carved, {} set down, {} refused, {} carried, {} times mended", s.row, did[0], did[1], did[2], did[3], did[4]);
        for (int i = 0; i < did.length; i++) s.check(did[i] > 0, "the row never did thing " + i);
        s.ok();
    }

    private static String step(final Scene s, final List<List<Kind>> kinds, final ServerPlayer big, final List<BlockPos> ground, final RandomSource random, final int[] did) {
        final ServerPlayer p = s.who.player();
        final BlockPos in = ground.get(random.nextInt(ground.size()));
        final BlockState real = s.level.getBlockState(in);
        final boolean tiny = real.is(TinyBlockEntity.BLOCK.get());
        final int dice = random.nextInt(1000);
        if (dice < 500) {
            if (real.isAir()) return "nothing to carve";
            final int spot = random.nextInt(TinyCells.SIZE);
            if (tiny && TinyBlock.in(s.level, in).state(spot).isAir()) return "a hole already";
            p.getInventory().setItem(0, tool(s, random));
            final Optional<Component> why = Hands.take(p, in, spot);
            s.check(why.isEmpty(), "pixel " + spot + " of " + real + " can't be carved with " + p.getMainHandItem() + ": " + why);
            did[0]++;
            return "carved";
        }
        final Piece rest = TinyBlock.in(s.level, in).remains();
        if (dice < 800 && rest != null) {
            final BlockHitResult hole = hole(TinyBlock.in(s.level, in), in, random);
            if (hole == null) return "no hole";
            final boolean fills = Hands.set(p, InteractionHand.MAIN_HAND, rest.kind(), ItemStack.EMPTY, hole).isEmpty();
            did[fills ? 1 : 2]++;
            if (Kinds.carved(s.level, in, s.level.getBlockState(in))) did[4]++;
            return (fills ? "filled a hole in " : "filled no hole in ") + rest;
        }
        if (dice < 990) {
            final List<Kind> all = kinds.stream().flatMap(List::stream).toList();
            final Kind kind = all.get(random.nextInt(all.size()));
            final BlockPos c = new BlockPos(random.nextInt(TinyCells.SIDE), random.nextInt(TinyCells.SIDE), random.nextInt(TinyCells.SIDE));
            final BlockHitResult at = real.isAir() ? HandRows.floor(in, c.getX(), c.getZ()) : HandRows.face(in, c.getX(), c.getY(), c.getZ(), Direction.UP, 0.5);
            if (c.getY() == LAST || tiny && TinyBlock.in(s.level, in).state(Spot.whole(c.getX(), c.getY(), c.getZ())).isAir()) return "nothing to aim at";
            final boolean stands = Hands.set(p, InteractionHand.MAIN_HAND, kind, ItemStack.EMPTY, at).isEmpty();
            did[stands ? 1 : 2]++;
            return (stands ? "set down " : "refused ") + kind;
        }
        if (!tiny) return "nothing to carry";
        big.setItemInHand(InteractionHand.MAIN_HAND, tool(s, random));
        final List<ItemEntity> fell = CellRows.falls(() -> s.check(big.gameMode.destroyBlock(in), "a large hand can't break it"));
        // one real block where it became whole: cobblestone stood in the hole of a stone that was broken without Silk Touch
        s.check(fell.size() == 1 && TinyItem.in(fell.getFirst().getItem()).map(c -> c.cells().all() == null).orElse(fell.getFirst().getItem().getItem() instanceof BlockItem && !fell.getFirst().getItem().is(TinyItem.ITEM)), "a large hand gets " + fell);
        final ItemStack house = fell.getFirst().getItem().copy();
        fell.getFirst().discard();
        final List<BlockPos> free = ground.stream().filter(g -> s.level.getBlockState(g).isAir()).toList();
        s.check(CarryRows.puts(s, big, house, free.get(random.nextInt(free.size()))), "a large hand can't set it down");
        did[3]++;
        return "carried";
    }

    private static ItemStack tool(final Scene s, final RandomSource random) {
        return random.nextInt(3) == 0 ? new ItemStack(Items.DIAMOND_PICKAXE) : silk(s, Items.DIAMOND_PICKAXE);
    }

    /** A look at what lies beside one of the holes, so that what is set there fills it. */
    @Nullable
    private static BlockHitResult hole(final TinyCells cells, final BlockPos in, final RandomSource random) {
        final List<BlockHitResult> all = new ArrayList<>();
        for (int spot = 0; spot < TinyCells.SIZE; spot++) {
            if (!cells.state(spot).isAir()) continue;
            final BlockPos hole = Spot.place(spot);
            for (final Direction d : Direction.values()) {
                final BlockPos on = hole.relative(d);
                if (Math.min(on.getX(), Math.min(on.getY(), on.getZ())) < 0 || Math.max(on.getX(), Math.max(on.getY(), on.getZ())) > LAST) continue;
                if (!cells.state(Spot.whole(on.getX(), on.getY(), on.getZ())).isAir()) all.add(HandRows.face(in, on.getX(), on.getY(), on.getZ(), d.getOpposite(), 0.5));
            }
        }
        return all.isEmpty() ? null : all.get(random.nextInt(all.size()));
    }
}
