package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.body.Small;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
 * The trial of two sizes of tiny blocks (docs/tiny-blocks.md): the same house twice, of sixteenths to the left and of thirty-seconds to
 * the right, on a lawn three blocks wide and two deep, with one who came to look in the middle of its near side.
 */
public final class Trial {

    /** How many blocks higher it may be set down where the ground isn't level. */
    private static final int LIFTS = 6;
    /** How far away one may stand to have it taken away, and how large a thing is taken. */
    private static final int NEAR = 6;
    private static final int MOST = 64;
    private static final int COARSE = TinyCells.COARSE;
    private static final int FINE = TinyCells.FINE;

    private record Piece(int x, int z, TinyCells cells) { }

    private Trial() {
    }

    /**
     * Sets it down round a player, who then stands on its lawn before both houses. What may be built over, such as grass, is lost.
     *
     * @return how many blocks above their feet it lies, or nothing where there is no room
     */
    public static Optional<Integer> down(final ServerPlayer player) {
        final ServerLevel level = player.serverLevel();
        away(player);
        final Direction ahead = player.getDirection();
        final Rotation turn = turn(ahead);
        for (int up = 0; up <= LIFTS; up++) {
            final BlockPos start = player.blockPosition().above(up);
            if (!free(level, start, turn)) continue;
            for (final Piece p : pieces()) set(level, at(start, turn, p.x, p.z), p.cells.turned(turn));
            final Vec3 lawn = Vec3.atBottomCenterOf(start).add(0, 1.0 / COARSE, 0);
            player.teleportTo(level, lawn.x, lawn.y, lawn.z, ahead.toYRot(), 0);
            // from inside a house no room to grow is seen, and the ground they shrank on lies under the lawn now
            Small.OF.update(player, now -> now.withNewest(new Small.Place(level.dimension(), lawn)));
            return Optional.of(up);
        }
        return Optional.empty();
    }

    /** Takes away the tiny blocks near a player and all that touch them; what lay in their chests stays there. Gives back how many. */
    public static int away(final ServerPlayer player) {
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
        for (final BlockPos p : all) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        return all.size();
    }

    /** For tests: a square of real blocks, each full of houses: one of sixteenths, or four of thirty-seconds. */
    public static void village(final ServerLevel level, final BlockPos from, final int side, final int across) {
        final Plan p = new Plan(side, EnumSet.noneOf(Direction.class));
        final int ground = side / COARSE - 1;
        TrialRoom.garden(p, ground);
        for (int x = 0; x < side; x += COARSE) for (int z = 0; z < side; z += COARSE) TrialRoom.build(p, x + 1, ground, z + 2);
        final TinyCells cells = p.done();
        for (int x = 0; x < across; x++) for (int z = 0; z < across; z++) set(level, from.offset(x, 0, z), cells);
    }

    /** Puts tiny blocks into the world. */
    public static void set(final ServerLevel level, final BlockPos pos, final TinyCells cells) {
        level.setBlock(pos, TinyBlockEntity.BLOCK.get().defaultBlockState().setValue(TinyBlock.LIGHT, TinyBlock.gives(cells)), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof TinyBlockEntity here) here.put(cells);
    }

    private static boolean tiny(final ServerLevel level, final BlockPos pos) {
        return level.getBlockState(pos).is(TinyBlockEntity.BLOCK.get());
    }

    private static boolean free(final ServerLevel level, final BlockPos start, final Rotation turn) {
        for (int x = 0; x < 3; x++) for (int z = 0; z < 2; z++) if (!free(level, at(start, turn, x, z))) return false;
        // a large one stands there too
        return free(level, start.above()) && free(level, start.above(2));
    }

    private static boolean free(final ServerLevel level, final BlockPos pos) {
        final BlockState s = level.getBlockState(pos);
        return !level.isOutsideBuildHeight(pos) && s.canBeReplaced() && s.getFluidState().isEmpty() && !s.hasBlockEntity();
    }

    private static BlockPos at(final BlockPos start, final Rotation turn, final int x, final int z) {
        return start.offset(new BlockPos(x - 1, 0, z - 1).rotate(turn));
    }

    /** As it is laid out one looks north. */
    private static Rotation turn(final Direction ahead) {
        return switch (ahead) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    private static List<Piece> pieces() {
        final List<Piece> out = new ArrayList<>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 2; z++) out.add(new Piece(x, z, piece(x, z)));
        }
        return out;
    }

    /** One real block of it. Both kinds of ground are a sixteenth high. */
    static TinyCells piece(final int x, final int z) {
        final int side = x == 2 ? FINE : COARSE;
        final int ground = side / COARSE - 1;
        final int last = side - 1;
        final Set<Direction> ends = EnumSet.noneOf(Direction.class);
        ends.add(z == 0 ? Direction.NORTH : Direction.SOUTH);
        if (x == 0) ends.add(Direction.WEST);
        if (x == 2) ends.add(Direction.EAST);
        final Plan p = new Plan(side, ends);
        TrialRoom.garden(p, ground);
        for (final Direction d : ends) {
            for (int i = 0; i < side; i++) {
                p.put(d == Direction.WEST ? 0 : d == Direction.EAST ? last : i, ground + 1, d == Direction.NORTH ? 0 : d == Direction.SOUTH ? last : i, Blocks.OAK_FENCE);
            }
        }
        // the path, two blocks wide to the left, four to the right: an eighth of a real one
        final int wide = side / 8;
        final int middle = side / 2 - wide / 2;
        final int door = (x == 2 ? 9 : 1) + TrialRoom.DOOR;
        if (z == 1) {
            p.fill(x == 0 ? door : 0, ground, middle, x == 2 ? door : last, ground, middle + wide - 1, Blocks.GRAVEL);
            if (x == 1) {
                p.put(7, ground + 1, last, TrialRoom.gate());
                p.put(8, ground + 1, last, TrialRoom.gate());
                p.fill(7, ground, middle, 8, ground, last, Blocks.GRAVEL);
            } else {
                p.fill(door, ground, 0, door, ground, middle, Blocks.GRAVEL);
                TrialRoom.steps(p, x == 2 ? 20 : 2, ground, x == 2 ? 22 : 11);
            }
        } else if (x != 1) {
            final int back = x == 2 ? 15 : 2;
            p.fill(door, ground, back + TrialRoom.DEEP, door, ground, last, Blocks.GRAVEL);
            TrialRoom.build(p, door - TrialRoom.DOOR, ground, back);
        }
        TrialRoom.flowers(p, ground);
        return p.done();
    }
}
