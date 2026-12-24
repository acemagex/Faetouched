package dev.acemagex.handandhearth.command;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.SlotsEntity;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.handandhearth.stack.StackEntity;
import dev.acemagex.handandhearth.surface.SurfaceBlock;
import dev.acemagex.handandhearth.surface.SurfaceEntity;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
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

    private Trial() {
    }

    /** What lies in the station the player looks at, the last slot first, and what its pools hold; empty where there is none. */
    public static Optional<List<Component>> look(final ServerPlayer player) {
        if (!(player.pick(REACH, 1, false) instanceof final BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(player.level().getBlockEntity(hit.getBlockPos()) instanceof final SlotsEntity here)) return Optional.empty();
        here.look();
        final List<Component> out = new ArrayList<>();
        IntStream.iterate(here.count() - 1, k -> k >= 0, k -> k - 1).filter(k -> !here.free(k)).forEach(k -> tell(here, k, out));
        here.pools().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(p -> out.add(Component.translatable("handandhearth.command.look.pool", p.getKey(), here.in(p.getKey()) / 1000.0, p.getValue().holds() / 1000.0)));
        return Optional.of(out);
    }

    /** The numbers of a slot, and then what anybody reads there. */
    private static void tell(final SlotsEntity here, final int slot, final List<Component> out) {
        final List<Component> words = here.telling(slot);
        final Work w = here.work(slot).orElse(null);
        if (w == null) {
            out.add(Component.translatable("handandhearth.command.look.lies", here.name(slot), words.getFirst()));
            return;
        }
        final String doses = w.doses().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e -> e.getKey() + " " + e.getValue() / 1000.0).collect(Collectors.joining(", "));
        out.add(Component.translatable("handandhearth.command.look.slot", here.name(slot), words.getFirst(), w.process(), w.stage(), doses));
        out.addAll(words.subList(1, words.size()));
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
}
