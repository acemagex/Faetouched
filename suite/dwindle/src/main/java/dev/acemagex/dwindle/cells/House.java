package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.body.Small;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A house of tiny blocks with small furniture in it, to walk through (docs/tiny-blocks.md): one real block, and its front garden in
 * another, where whoever came to look stands.
 */
public final class House {

    /** How many blocks higher it may be set down where the ground isn't level. */
    private static final int LIFTS = 6;
    /** How far away one may stand to have it taken away, and how large a thing is taken. */
    private static final int NEAR = 6;
    private static final int MOST = 64;

    private House() {
    }

    /**
     * Sets it down before a player, who then stands in its garden. What may be built over, such as grass, is lost, and one that stood near
     * by before goes, but only where there is room for the new one.
     *
     * @return how many blocks above their feet it lies, or nothing where there is no room
     */
    public static Optional<Integer> down(final ServerPlayer player) {
        final ServerLevel level = player.serverLevel();
        final Set<BlockPos> old = near(player);
        final Direction ahead = player.getDirection();
        final Rotation turn = turn(ahead);
        for (int up = 0; up <= LIFTS; up++) {
            final BlockPos start = player.blockPosition().above(up);
            // a large one stands in the garden too
            if (!Stream.of(start, start.relative(ahead), start.above(), start.above(2)).allMatch(p -> old.contains(p) || free(level, p))) continue;
            clear(level, old);
            set(level, start, HousePlan.front().turned(turn));
            set(level, start.relative(ahead), HousePlan.house().turned(turn));
            final Vec3 lawn = Vec3.atBottomCenterOf(start).add(0, 1.0 / TinyCells.SIDE, 0);
            player.teleportTo(level, lawn.x, lawn.y, lawn.z, ahead.toYRot(), 0);
            // from inside the house no room to grow is seen, and the ground they shrank on lies under the garden now
            Small.OF.update(player, now -> now.withNewest(new Small.Place(level.dimension(), lawn)));
            return Optional.of(up);
        }
        return Optional.empty();
    }

    /** Takes away the tiny blocks nearest to a player and all that touch them; what lay in their chests stays there. Gives back how many. */
    public static int away(final ServerPlayer player) {
        final Set<BlockPos> all = near(player);
        clear(player.serverLevel(), all);
        return all.size();
    }

    private static void clear(final ServerLevel level, final Set<BlockPos> all) {
        for (final BlockPos p : all) {
            if (level.getBlockEntity(p) instanceof TinyBlockEntity here) here.empty();
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static Set<BlockPos> near(final ServerPlayer player) {
        final ServerLevel level = player.serverLevel();
        final Deque<BlockPos> next = new ArrayDeque<>();
        final Set<BlockPos> all = new HashSet<>();
        final BlockPos here = player.blockPosition();
        for (final BlockPos p : BlockPos.withinManhattan(here, NEAR, NEAR, NEAR)) {
            if (!tiny(level, p)) continue;
            next.add(p.immutable());
            all.add(p.immutable());
            break; // the nearest, since that is the order
        }
        while (!next.isEmpty() && all.size() < MOST) {
            final BlockPos p = next.remove();
            for (final Direction d : Direction.values()) {
                final BlockPos n = p.relative(d);
                if (tiny(level, n) && all.add(n)) next.add(n);
            }
        }
        return all;
    }

    /** For tests: a square of real blocks with a house in each. */
    public static void village(final ServerLevel level, final BlockPos from, final int across) {
        final TinyCells cells = HousePlan.inARow();
        for (int x = 0; x < across; x++) for (int z = 0; z < across; z++) set(level, from.offset(x, 0, z), cells);
    }

    /** Puts tiny blocks into the world. */
    public static void set(final ServerLevel level, final BlockPos pos, final TinyCells cells) {
        level.setBlock(pos, TinyBlock.of(cells), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof TinyBlockEntity here) here.put(cells);
    }

    /** Tiny blocks, but not what is left of a real one: no command for a trial house takes that away. */
    private static boolean tiny(final ServerLevel level, final BlockPos pos) {
        return level.getBlockState(pos).is(TinyBlockEntity.BLOCK.get()) && TinyBlock.in(level, pos).rest() == null;
    }

    private static boolean free(final ServerLevel level, final BlockPos pos) {
        final BlockState s = level.getBlockState(pos);
        return !level.isOutsideBuildHeight(pos) && s.canBeReplaced() && s.getFluidState().isEmpty() && !s.hasBlockEntity();
    }

    /** As it is laid out one looks north. */
    static Rotation turn(final Direction ahead) {
        return switch (ahead) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }
}
