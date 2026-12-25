package dev.acemagex.pollard.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * From any part of a tree to its foot, by the shortest way that never goes from thick wood to thin, as a tree gets thicker all
 * the way down. What is found is remembered block by block with the length of its way. So the next part finds the rest of it
 * known, and finds the same foot as if nothing were: where two trees of one kind touch, no piece changes sides with who asks first.
 */
public final class Rootward {

    /** What stands where, as the search asks for it. */
    public interface Grid {

        /** How near to wood the leaves here are, the more the nearer; 0 where there are none. */
        int leaves(BlockPos at);

        /** Half the thickness of the wood here, in pixels; 0 where there is none. */
        int wood(BlockPos at);

        /** Whether the wood here was stripped, which may have made it a pixel thinner than it grew. */
        boolean stripped(BlockPos at);

        /** Whether the wood or leaves at both places are of one kind of tree. */
        boolean alike(BlockPos one, BlockPos other);

        /** Whether the wood here is the lowest of a trunk. */
        boolean foot(BlockPos at);
    }

    /** What was found so far, good for as long as nothing changes. For one thread. */
    public static final class Known {
        private final Map<BlockPos, Way> ways = new HashMap<>();
        private int gaveUp;

        public void clear() {
            ways.clear();
            gaveUp = 0;
        }

        /** The foot that is known for this place, if any. */
        Optional<BlockPos> foot(final BlockPos at) {
            return Optional.ofNullable(ways.get(at)).map(Way::foot);
        }
    }

    /** The way from one place to the nearest foot; without a foot there is none. */
    private record Way(BlockPos foot, int length) { }

    private static final Way NONE = new Way(null, 0);
    /** The most leaves on the way to the wood. */
    private static final int LEAVES = 8;
    /** How far from wood a leaf stands at most: Dynamic Trees lays them up to three blocks round a twig, and they grow on by one. */
    static final int CROWN = 4;
    /** The most wood looked at before a tree is given up. */
    static final int WOOD = 1024;
    /** How many pieces may be given up before all that was looked at is given up with the next, for what it costs. */
    static final int PATIENCE = 16;
    /** Wood as thick as a block. Any trunk may be held at that where there is no room beside it, however thick it is above. */
    private static final int BLOCK = 8;

    /** One place on the way from where the search began; with a foot, the whole of a way to it. */
    private record Step(BlockPos at, int far, BlockPos foot, Step from) { }

    /** The nearest first. Of two feet as near the lower position, and neither before all that is as near was looked at. */
    private static final Comparator<Step> NEARER = Comparator.comparingInt(Step::far).thenComparing(Step::foot, Comparator.nullsFirst(Comparator.naturalOrder()));
    private static final Direction[] WAYS = Direction.values();

    private Rootward() {
    }

    /** The foot of the tree this wood is of. */
    public static Optional<BlockPos> fromWood(final Grid grid, final BlockPos wood, final Known known) {
        final Way told = known.ways.get(wood);
        if (told != null) return Optional.ofNullable(told.foot);
        final PriorityQueue<Step> open = new PriorityQueue<>(NEARER);
        final Set<BlockPos> seen = new HashSet<>();
        open.add(new Step(wood, 0, null, null));
        while (!open.isEmpty() && seen.size() < WOOD) {
            final Step step = open.poll();
            if (step.foot != null) {
                for (Step s = step.from; s != null; s = s.from) known.ways.put(s.at, new Way(step.foot, step.far - s.far));
                return Optional.of(step.foot);
            }
            if (!seen.add(step.at)) continue;
            final Way on = grid.foot(step.at) ? new Way(step.at, 0) : known.ways.get(step.at);
            if (on == null) further(grid, step, seen, open);
            else if (on.foot != null) open.add(new Step(step.at, step.far + on.length, on.foot, step));
        }
        // all there is to come to from here has no foot, and none of it is looked at again. One given up says so of itself alone:
        // what it saw may be nearer to a foot, though no way to one that is short enough leads through it. Past the patience for
        // that, wood that has a foot may be told of as loose until all is forgotten
        if (open.isEmpty() || ++known.gaveUp > PATIENCE) for (final BlockPos at : seen) known.ways.put(at, NONE);
        else known.ways.put(wood, NONE);
        return Optional.empty();
    }

    private static void further(final Grid grid, final Step step, final Set<BlockPos> seen, final PriorityQueue<Step> open) {
        final int here = grid.wood(step.at);
        for (final Direction way : WAYS) {
            final BlockPos next = step.at.relative(way);
            if (seen.contains(next)) continue;
            final int thick = grid.wood(next);
            if (thick > 0 && leads(grid, here, next, thick) && grid.alike(next, step.at)) open.add(new Step(next, step.far + 1, null, step));
        }
    }

    /**
     * Whether a foot may lie that way. A tree is nowhere thinner than above, but where it had no room and where it was stripped:
     * that takes a pixel off, and from some trees, as Regions Unexplored's pine, off the block above as well.
     */
    private static boolean leads(final Grid grid, final int here, final BlockPos next, final int thick) {
        final int least = Math.min(here, BLOCK);
        return thick >= least || thick == least - 1 && (grid.stripped(next) || grid.stripped(next.below()));
    }

    /**
     * The foot of the tree these leaves are on. From each leaf there is one way on, to wood beside it or to leaves nearer to
     * wood: of its own kind if there are any, else of any. Leaves may have lost those they hung on, as Dynamic Trees thins a crown
     * and lets what is left over go later. They go with the nearest wood round about.
     */
    public static Optional<BlockPos> fromLeaves(final Grid grid, final BlockPos leaves, final Known known) {
        final List<BlockPos> way = new ArrayList<>();
        Way found = NONE;
        for (BlockPos at = leaves; at != null && way.size() < LEAVES; ) {
            final Way told = known.ways.get(at);
            if (told != null) {
                found = told;
                break;
            }
            way.add(at);
            BlockPos wood = null;
            BlockPos next = null;
            for (int any = 0; any < 2 && wood == null && next == null; any++) {
                wood = woodBeside(grid, at, any == 0);
                if (wood == null) next = nearer(grid, at, any == 0);
            }
            if (wood == null && next == null) wood = woodNear(grid, at);
            if (wood != null) found = fromWood(grid, wood, known).map(foot -> new Way(foot, 0)).orElse(NONE);
            at = next;
        }
        for (final BlockPos at : way) known.ways.put(at, found);
        return Optional.ofNullable(found.foot);
    }

    /** The thickest wood that touches these leaves; null where there is none. */
    private static BlockPos woodBeside(final Grid grid, final BlockPos at, final boolean own) {
        BlockPos best = null;
        int thick = 0;
        for (final Direction way : WAYS) {
            final BlockPos next = at.relative(way);
            final int here = grid.wood(next);
            if (here > thick && (!own || grid.alike(next, at))) {
                thick = here;
                best = next;
            }
        }
        return best;
    }

    /** The nearest wood in a crown's reach, of the leaves' own kind if there is any; null where there is none. */
    private static BlockPos woodNear(final Grid grid, final BlockPos at) {
        BlockPos other = null;
        for (final BlockPos near : BlockPos.withinManhattan(at, CROWN, CROWN, CROWN)) {
            if (grid.wood(near) == 0) continue;
            if (grid.alike(near, at)) return near.immutable();
            if (other == null) other = near.immutable();
        }
        return other;
    }

    /** The leaves beside these that are the nearest to wood, and nearer than these; null where there are none. */
    private static BlockPos nearer(final Grid grid, final BlockPos at, final boolean own) {
        BlockPos best = null;
        int near = grid.leaves(at);
        for (final Direction way : WAYS) {
            final BlockPos next = at.relative(way);
            final int here = grid.leaves(next);
            if (here > near && (!own || grid.alike(next, at))) {
                near = here;
                best = next;
            }
        }
        return best;
    }
}
