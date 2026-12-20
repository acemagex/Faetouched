package dev.acemagex.heddle.api;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The flood fill a kind of target uses to find a blob of blocks (api-sketch-0.9.md, section 3): from a block touched,
 * through every neighbour that is a member, up to a size limit, never loading a chunk. Pure: it reads only through the
 * {@link Probe} it is given, so plain tests need no game. A blob's members come back lowest first (by y, then x, then
 * z), so two fills from any two members of one blob give equal lists, and the first member is its identity.
 *
 * <p>Since 0.9.0.
 */
public final class BlobFill {

    /** Which neighbours join a blob: the 6 that share a face, the 18 that share an edge or a face, or all 26. */
    public enum Reach { FACES, EDGES, CORNERS }

    /**
     * Answers a position's state, or null when its chunk is not loaded (it must not load one). Implemented by callers (a
     * kind, a test); one position, a plain lookup, so it takes no record.
     */
    @FunctionalInterface
    public interface Probe {
        @Nullable
        BlockState at(BlockPos pos);
    }

    /** A fill's answer. The cases are frozen. */
    public sealed interface Result {
        /** The whole blob, lowest first. */
        record Complete(List<BlockPos> members) implements Result {
            public Complete {
                members = List.copyOf(members);
            }
        }

        /** It grew past the limit. */
        record TooLarge(int limit) implements Result { }

        /** It reached a position whose chunk is not loaded. */
        record Unloaded(BlockPos at) implements Result {
            public Unloaded {
                at = Objects.requireNonNull(at, "at").immutable();
            }
        }

        /** The start is not a member (or not loaded: then {@link Unloaded}). */
        record NotAMember() implements Result { }
    }

    /** By y, then x, then z: a blob's order, whose first is its identity. */
    public static final Comparator<BlockPos> LOWEST_FIRST = Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ);

    private static final int[][] FACES = offsets(Reach.FACES);
    private static final int[][] EDGES = offsets(Reach.EDGES);
    private static final int[][] CORNERS = offsets(Reach.CORNERS);

    private BlobFill() {
    }

    /**
     * Fills from {@code start} through every neighbour (by {@code reach}) the probe answers a member, breadth first.
     * Stops at the first unloaded position ({@link Result.Unloaded}) and as soon as the blob holds more than
     * {@code maxSize} members ({@link Result.TooLarge}), so it never looks at more than {@code maxSize + 1} members.
     *
     * @throws IllegalArgumentException for a limit below 1
     */
    public static Result fill(final BlockPos start, final Probe probe, final Predicate<BlockState> member, final int maxSize, final Reach reach) {
        Objects.requireNonNull(probe, "probe");
        return fillAny(start, probe::at, member, maxSize, reach);
    }

    /** The fill over any kind of state (package-private: plain tests use it without the game's blocks). */
    static <S> Result fillAny(final BlockPos start, final java.util.function.Function<BlockPos, S> probe, final Predicate<S> member, final int maxSize,
            final Reach reach) {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(probe, "probe");
        Objects.requireNonNull(member, "member");
        Objects.requireNonNull(reach, "reach");
        if (maxSize < 1) throw new IllegalArgumentException("a blob's size limit is at least 1, not " + maxSize);
        final BlockPos first = start.immutable();
        final S s0 = probe.apply(first);
        if (s0 == null) return new Result.Unloaded(first);
        if (!member.test(s0)) return new Result.NotAMember();
        final int[][] steps = switch (reach) {
            case FACES -> FACES;
            case EDGES -> EDGES;
            case CORNERS -> CORNERS;
        };
        final Set<BlockPos> seen = new HashSet<>();
        final List<BlockPos> members = new ArrayList<>();
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(first);
        members.add(first);
        queue.add(first);
        while (!queue.isEmpty()) {
            final BlockPos at = queue.poll();
            for (final int[] d : steps) {
                final BlockPos n = at.offset(d[0], d[1], d[2]);
                if (!seen.add(n)) continue;
                final S s = probe.apply(n);
                if (s == null) return new Result.Unloaded(n);
                if (!member.test(s)) continue;
                members.add(n);
                if (members.size() > maxSize) return new Result.TooLarge(maxSize);
                queue.add(n);
            }
        }
        members.sort(LOWEST_FIRST);
        return new Result.Complete(members);
    }

    /**
     * A probe over a level that never loads a chunk: a position outside the build height reads as air, one whose chunk
     * is not loaded as null ({@code Level.isLoaded} asks the chunk source whether it holds the chunk, as a live block
     * subject does).
     */
    public static Probe probe(final Level level) {
        Objects.requireNonNull(level, "level");
        return pos -> {
            if (level.isOutsideBuildHeight(pos)) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            return level.isLoaded(pos) ? level.getBlockState(pos) : null;
        };
    }

    /** The lowest of some positions, by y, then x, then z: a blob's identity. */
    public static BlockPos lowest(final Collection<BlockPos> positions) {
        if (Objects.requireNonNull(positions, "positions").isEmpty()) throw new IllegalArgumentException("no positions");
        return positions.stream().min(LOWEST_FIRST).orElseThrow().immutable();
    }

    private static int[][] offsets(final Reach reach) {
        final List<int[]> out = new ArrayList<>();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    final int axes = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    if (axes == 0) continue;
                    final int most = switch (reach) {
                        case FACES -> 1;
                        case EDGES -> 2;
                        case CORNERS -> 3;
                    };
                    if (axes <= most) out.add(new int[] { dx, dy, dz });
                }
            }
        }
        return out.toArray(new int[0][]);
    }
}
