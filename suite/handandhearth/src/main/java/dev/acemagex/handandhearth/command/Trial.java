package dev.acemagex.handandhearth.command;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.handandhearth.site.SiteBlock;
import dev.acemagex.handandhearth.site.SiteEntity;
import dev.acemagex.handandhearth.stack.StackEntity;
import dev.acemagex.handandhearth.surface.SurfaceBlock;
import dev.acemagex.handandhearth.surface.SurfaceEntity;
import dev.acemagex.handandhearth.vessel.VesselBlock;
import dev.acemagex.handandhearth.vessel.VesselEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** What a station tells of itself, and places to try one without waiting for it. */
public final class Trial {

    /** How far a player's look for {@code /handandhearth look} goes. */
    private static final double REACH = 6;
    /** Of the trial's hides: one well done, and one that cracks within ten seconds. */
    private static final long DONE = 2000;
    private static final long ALMOST_CRACKED = 5900;
    /** The clay of the trial's rack is hard after this. */
    private static final long HARD = 700;
    /** The trial's potatoes are done some ten seconds after this, under the lid. */
    private static final long SIMMERED = 1100;
    /** The trial's clam is done some ten seconds after this. */
    private static final long GROWN = 1000;

    private Trial() {
    }

    /** What lies in the station the player looks at, the last slot first, and what its pools hold; empty where there is none. */
    public static Optional<List<Component>> look(final ServerPlayer player) {
        if (!(player.pick(REACH, 1, false) instanceof final BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(player.level().getBlockEntity(hit.getBlockPos()) instanceof final HostEntity here)) return Optional.empty();
        here.look();
        final List<Component> out = new ArrayList<>();
        IntStream.iterate(here.count() - 1, k -> k >= 0, k -> k - 1).filter(here::lies).forEach(k -> tell(here, k, out));
        here.pools().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(p -> out.add(Component.translatable("handandhearth.command.look.pool", p.getKey(), here.in(p.getKey()) / 1000.0, p.getValue().holds() / 1000.0)));
        return Optional.of(out);
    }

    /** The numbers of a slot, and then what anybody reads there. */
    private static void tell(final HostEntity here, final int slot, final List<Component> out) {
        final List<Component> words = here.telling(slot);
        final Work w = here.work(slot).orElse(null);
        if (w == null) {
            out.add(Component.translatable("handandhearth.command.look.lies", here.name(slot), words.getFirst()));
            return;
        }
        // nothing can be said of what grows by a file that is gone
        final Component first = words.isEmpty() ? Component.empty() : words.getFirst();
        final String doses = w.doses().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e -> e.getKey() + " " + e.getValue() / 1000.0).collect(Collectors.joining(", "));
        out.add(Component.translatable("handandhearth.command.look.slot", here.name(slot), first, w.process(), w.stage(), doses));
        words.stream().skip(1).forEach(out::add);
    }

    /** Three racks before the player and what to try them with; false, and nothing set, where they have no room. */
    public static boolean set(final ServerPlayer player) {
        final ServerLevel level = player.serverLevel();
        final Direction ahead = player.getDirection();
        final BlockPos middle = player.blockPosition().relative(ahead, 2);
        final List<BlockPos> places = List.of(middle.relative(ahead.getCounterClockWise(), 2), middle, middle.relative(ahead.getClockWise(), 2));
        if (!places.stream().allMatch(p -> level.isInWorldBounds(p) && level.getBlockState(p).canBeReplaced())) return false;
        for (final BlockPos p : places) level.setBlock(p, HearthBlocks.TRIAL_RACK.get().defaultBlockState(), Block.UPDATE_ALL);
        final ItemStack hide = new ItemStack(Items.RABBIT_HIDE);
        if (level.getBlockEntity(places.get(1)) instanceof final StackEntity here && here.takes(hide)) {
            here.lay(hide);
            here.older(DONE);
            here.lay(hide);
        }
        if (level.getBlockEntity(places.get(2)) instanceof final StackEntity here && here.takes(hide)) {
            here.lay(hide);
            here.older(ALMOST_CRACKED);
            here.look();
        }
        give(player, new ItemStack(Items.RABBIT_HIDE, 10), new ItemStack(Items.STRING, 10), new ItemStack(Items.SHEARS));
        return true;
    }

    private static void give(final ServerPlayer player, final ItemStack... things) {
        for (final ItemStack s : things) ItemHandlerHelper.giveItemToPlayer(player, s);
    }

    /** A table that faces the player with a rack of hard clay beside it, and what to try them with; false, and nothing set, where they have no room. */
    public static boolean surface(final ServerPlayer player) {
        final ServerLevel level = player.serverLevel();
        final Direction ahead = player.getDirection();
        final BlockPos table = player.blockPosition().relative(ahead, 2);
        final BlockPos rack = table.relative(ahead.getClockWise(), 2);
        if (!Stream.of(table, rack).allMatch(p -> level.isInWorldBounds(p) && level.getBlockState(p).canBeReplaced())) return false;
        level.setBlock(table, HearthBlocks.TRIAL_TABLE.get().defaultBlockState().setValue(SurfaceBlock.FACING, ahead.getOpposite()), Block.UPDATE_ALL);
        level.setBlock(rack, HearthBlocks.TRIAL_RACK.get().defaultBlockState(), Block.UPDATE_ALL);
        final ItemStack beef = new ItemStack(Items.BEEF);
        if (level.getBlockEntity(table) instanceof final SurfaceEntity here && here.takes(0, beef)) here.lay(0, beef);
        final ItemStack clay = new ItemStack(Items.CLAY_BALL);
        if (level.getBlockEntity(rack) instanceof final StackEntity here && here.takes(clay)) {
            here.lay(clay);
            here.lay(clay);
            here.older(HARD);
            here.look();
        }
        give(player, new ItemStack(Items.BEEF, 10), new ItemStack(Items.SUGAR, 10), new ItemStack(Items.HONEY_BOTTLE, 2), new ItemStack(Items.CLAY_BALL, 10));
        return true;
    }

    /** A wheel that faces the player with wool on it, and beside it a clam in water whose crystals are nearly grown; false, and nothing set, where they have no room. */
    public static boolean site(final ServerPlayer player) {
        final ServerLevel level = player.serverLevel();
        final Direction ahead = player.getDirection();
        final BlockPos wheel = player.blockPosition().relative(ahead, 2);
        final BlockPos clam = wheel.relative(ahead.getClockWise(), 3);
        // the water stands between glass, so that it stays
        final List<BlockPos> glass = Stream.concat(Stream.of(clam.below()), Direction.Plane.HORIZONTAL.stream().map(clam::relative)).toList();
        if (!Stream.concat(Stream.of(wheel, clam), glass.stream().skip(1)).allMatch(p -> level.isInWorldBounds(p) && level.getBlockState(p).canBeReplaced())) return false;
        level.setBlock(wheel, HearthBlocks.TRIAL_WHEEL.get().defaultBlockState().setValue(SurfaceBlock.FACING, ahead.getOpposite()), Block.UPDATE_ALL);
        for (final BlockPos p : glass) if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(clam, HearthBlocks.TRIAL_CLAM.get().defaultBlockState().setValue(SurfaceBlock.FACING, ahead.getOpposite()).setValue(SiteBlock.WATERLOGGED, true), Block.UPDATE_ALL);
        final ItemStack wool = new ItemStack(Items.WHITE_WOOL);
        if (level.getBlockEntity(wheel) instanceof final SiteEntity here && here.takes(0, wool)) here.lay(0, wool);
        if (level.getBlockEntity(clam) instanceof final SiteEntity here) {
            here.older(GROWN);
            here.look();
        }
        give(player, new ItemStack(Items.WHITE_WOOL, 10));
        return true;
    }

    /** A shut pot in which potatoes are nearly done, an empty one beside it, and what to try them with; false, and nothing set, where they have no room. */
    public static boolean vessel(final ServerPlayer player) {
        final ServerLevel level = player.serverLevel();
        final Direction ahead = player.getDirection();
        final BlockPos full = player.blockPosition().relative(ahead, 2);
        final BlockPos empty = full.relative(ahead.getClockWise(), 2);
        if (!Stream.of(full, empty).allMatch(p -> level.isInWorldBounds(p) && level.getBlockState(p).canBeReplaced())) return false;
        for (final BlockPos p : List.of(full, empty)) level.setBlock(p, HearthBlocks.TRIAL_VESSEL.get().defaultBlockState().setValue(VesselBlock.FACING, ahead.getOpposite()), Block.UPDATE_ALL);
        final ItemStack potatoes = new ItemStack(Items.POTATO, 4);
        final FluidStack water = new FluidStack(Fluids.WATER, 1000);
        if (level.getBlockEntity(full) instanceof final VesselEntity here && here.fits(potatoes, true) == potatoes.getCount()) {
            here.add(potatoes, potatoes.getCount());
            here.pour(water, here.pours(water, true));
            here.feed(0, new ItemStack(Items.COAL, 4), false);
            here.turn();
            here.older(SIMMERED);
            here.look();
        }
        give(player, new ItemStack(Items.POTATO, 12), new ItemStack(Items.CARROT, 16), new ItemStack(Items.ICE, 4), new ItemStack(Items.COAL, 8), new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.BUCKET, 3));
        return true;
    }
}
