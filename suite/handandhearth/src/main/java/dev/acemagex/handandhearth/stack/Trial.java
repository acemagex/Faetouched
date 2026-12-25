package dev.acemagex.handandhearth.stack;

import dev.acemagex.handandhearth.rules.Work;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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

/** What a stack tells of itself, and a place to try one without waiting for it. */
public final class Trial {

    /** How far a player's look for {@code /handandhearth look} goes. */
    private static final double REACH = 6;
    /** Of the trial's hides: one well done, and one that cracks within ten seconds. */
    private static final long DONE = 2000;
    private static final long ALMOST_CRACKED = 5900;

    private Trial() {
    }

    /** One line for each layer of the stack the player looks at, the top one first; empty where there is none. */
    public static Optional<List<Component>> look(final ServerPlayer player) {
        if (!(player.pick(REACH, 1, false) instanceof final BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(player.level().getBlockEntity(hit.getBlockPos()) instanceof final StackEntity here)) return Optional.empty();
        here.look();
        return Optional.of(IntStream.iterate(here.layers() - 1, k -> k >= 0, k -> k - 1).mapToObj(k -> line(here, k)).toList());
    }

    private static Component line(final StackEntity here, final int layer) {
        final Component thing = here.shown(layer).getHoverName();
        final Work w = here.work(layer).orElse(null);
        if (w == null) return Component.translatable("handandhearth.command.look.lies", layer + 1, thing);
        final String doses = w.doses().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e -> e.getKey() + " " + e.getValue() / 1000.0).collect(Collectors.joining(", "));
        return Component.translatable("handandhearth.command.look.layer", layer + 1, thing, w.process(), w.stage(), doses);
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
        for (final ItemStack s : List.of(new ItemStack(Items.RABBIT_HIDE, 10), new ItemStack(Items.STRING, 10), new ItemStack(Items.SHEARS))) ItemHandlerHelper.giveItemToPlayer(player, s);
        return true;
    }
}
