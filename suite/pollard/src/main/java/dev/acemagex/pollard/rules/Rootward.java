package dev.acemagex.pollard.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * From any part of a tree to its foot. A tree's wood is the thicker the nearer it is to the foot, and its leaves know how near
 * wood is, so the way is a short one; it is remembered block by block, and the next part finds the rest of it known.
 */
public final class Rootward {

    /** What stands where, as the search asks for it. */
    public interface Grid {

        /** How near to wood the leaves here are, the more the nearer; 0 where there are none. */
        int leaves(BlockPos at);

        /** Half the thickness of the wood here, in pixels, if it is of one tree with the wood there; else 0. */
        int wood(BlockPos at, BlockPos there);

        /** Whether the wood here is the lowest of a trunk. */
        boolean foot(BlockPos at);
    }

    /** The most leaves on the way to the wood. */
    private static final int LEAVES = 8;
    /** The most wood looked at before a tree is given up. */
    static final int WOOD = 1024;

    private record Step(BlockPos at, int thick, int turn, Step from) { }

    /** Thick wood before thin, then low before high; the turn makes it the same each time. */
    private static final Comparator<Step> NEARER = Comparator.comparingInt((Step s) -> -s.thick).thenComparingInt(s -> s.at.getY()).thenComparingInt(Step::turn);
    private static final Direction[] WAYS = Direction.values();

    private Rootward() {
    }

    /** The foot of the tree this wood is of. What is known already is used, and what is found is added to it. */
    public static Optional<BlockPos> fromWood(final Grid grid, final BlockPos wood, final Map<BlockPos, BlockPos> known) {
        final BlockPos told = known.get(wood);
        if (told != null) return Optional.of(told);
        final PriorityQueue<Step> open = new PriorityQueue<>(NEARER);
        final Set<BlockPos> seen = new HashSet<>();
        int turn = 0;
        open.add(new Step(wood, grid.wood(wood, wood), turn++, null));
        seen.add(wood);
        for (int looked = 0; looked < WOOD && !open.isEmpty(); looked++) {
            final Step step = open.poll();
            final BlockPos foot = grid.foot(step.at) ? step.at : known.get(step.at);
            if (foot != null) {
                for (Step s = step; s != null; s = s.from) known.put(s.at, foot);
                return Optional.of(foot);
            }
            for (final Direction way : WAYS) {
                final BlockPos next = step.at.relative(way);
                if (seen.contains(next)) continue;
                final int thick = grid.wood(next, step.at);
                if (thick <= 0) continue;
                seen.add(next);
                open.add(new Step(next, thick, turn++, step));
            }
        }
        return Optional.empty();
    }

    /** The foot of the tree these leaves are on. */
    public static Optional<BlockPos> fromLeaves(final Grid grid, final BlockPos leaves, final Map<BlockPos, BlockPos> known) {
        final List<BlockPos> way = new ArrayList<>();
        BlockPos at = leaves;
        while (at != null && way.size() < LEAVES) {
            final BlockPos foot = known.get(at);
            if (foot != null) return found(way, foot, known);
            way.add(at);
            final Optional<BlockPos> wood = woodBeside(grid, at);
            if (wood.isPresent()) return fromWood(grid, wood.get(), known).flatMap(f -> found(way, f, known));
            at = nearer(grid, at);
        }
        return Optional.empty();
    }

    private static Optional<BlockPos> found(final List<BlockPos> way, final BlockPos foot, final Map<BlockPos, BlockPos> known) {
        for (final BlockPos at : way) known.put(at, foot);
        return Optional.of(foot);
    }

    /** The thickest wood that touches this block. */
    private static Optional<BlockPos> woodBeside(final Grid grid, final BlockPos at) {
        BlockPos best = null;
        int thick = 0;
        for (final Direction way : WAYS) {
            final BlockPos next = at.relative(way);
            final int here = grid.wood(next, next);
            if (here > thick) {
                thick = here;
                best = next;
            }
        }
        return Optional.ofNullable(best);
    }

    /** The leaves beside these that are the nearest to wood, and nearer than these; null where there are none. */
    private static BlockPos nearer(final Grid grid, final BlockPos at) {
        BlockPos best = null;
        int near = grid.leaves(at);
        for (final Direction way : WAYS) {
            final BlockPos next = at.relative(way);
            final int here = grid.leaves(next);
            if (here > near) {
                near = here;
                best = next;
            }
        }
        return best;
    }
}
