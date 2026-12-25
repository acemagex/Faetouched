package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.FacePath;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A vein's exposed faces and where a prop may sit on them (docs/api-sketch-0.2.md, sections 4.1 and 6). A face of a
 * member is exposed when the block beside it is neither a member nor a block whose collision shape is a full block,
 * worked out live from the members and the world. Never loads a chunk: a member in an unloaded chunk has no exposed
 * faces. The rules take a predicate for "full block", so a plain test needs no world. Common code.
 */
public final class VeinFaces {

    private VeinFaces() {
    }

    /** A blob's members, lowest first, as its record holds them; empty for a zone or an entity target. */
    public static List<BlockPos> members(final dev.acemagex.stint.api.StepContext<?, ?> ctx) {
        final var r = ctx.record();
        return r.identity().id() instanceof dev.acemagex.heddle.api.TargetId.AtBlock ? List.copyOf(r.target().members()) : List.of();
    }

    /** A member's face, by member index and face. */
    public record FaceRef(int member, BlockPos pos, Direction face) { }

    /** Why a prop may not go where it was aimed. */
    public enum Refusal { NOT_MEMBER, BURIED, OUTSIDE_GRID, TOO_CLOSE, NO_PATH }

    /** The predicate "is a full block" for a level, never loading a chunk (an unloaded position counts as full). */
    public static Predicate<BlockPos> full(final Level level) {
        return p -> !level.isLoaded(p) || level.getBlockState(p).isCollisionShapeFullBlock((BlockGetter) level, p);
    }

    /** Whether a member's face is exposed. */
    public static boolean exposed(final Set<BlockPos> members, final Predicate<BlockPos> full, final BlockPos pos, final Direction face) {
        if (!members.contains(pos)) return false;
        final BlockPos side = pos.relative(face);
        return !members.contains(side) && !full.test(side);
    }

    /**
     * Every exposed face of the members, in member order, then face order (down, up, north, south, west, east). Since
     * 0.8.0 only those on the outer shell ({@link Shell}): a face looking into a pocket the members close round is open,
     * but no player can ever reach it (the author's answer 110).
     */
    public static List<FaceRef> exposed(final List<BlockPos> members, final Predicate<BlockPos> full) {
        return exposed(Shell.of(members), full);
    }

    /** The same, for a caller that keeps the shell (it changes only with the members, the open faces with the world). */
    public static List<FaceRef> exposed(final Shell shell, final Predicate<BlockPos> full) {
        final List<FaceRef> out = new ArrayList<>();
        for (final FaceRef f : shell.faces()) if (!full.test(f.pos().relative(f.face()))) out.add(f);
        return out;
    }

    /** The surface Heddle's {@link FacePath} walks: a member or a full block hides a face beside it; only members carry the web. */
    public static FacePath.Surface surface(final Set<BlockPos> members, final Predicate<BlockPos> full) {
        return new FacePath.Surface() {
            @Override
            public boolean opaque(final BlockPos pos) {
                return members.contains(pos) || full.test(pos);
            }

            @Override
            public boolean carries(final BlockPos pos) {
                return members.contains(pos);
            }
        };
    }

    /** The centre of a grid cell on a face: cell (cu, cv) of grid × grid, as a face anchor. */
    public static Anchor.Face cell(final BlockPos pos, final Direction face, final int grid, final int cu, final int cv) {
        return new Anchor.Face(pos, face, (cu + 0.5F) / grid, (cv + 0.5F) / grid);
    }

    /** The cell a face point falls in, as {@code { cu, cv }}, each clamped into the grid. */
    public static int[] cellOf(final float u, final float v, final int grid) {
        return new int[] {Math.min(grid - 1, Math.max(0, (int) Math.floor(u * grid))), Math.min(grid - 1, Math.max(0, (int) Math.floor(v * grid)))};
    }

    /**
     * Whether a prop may go at a cell, against the members, the world, the props already set and the web's reach.
     * {@code path} answers whether a web may join two points (FacePath within the step's gap; null to skip the check).
     * {@code closing}: this is the last prop, so it must also join back to the first.
     */
    public static Optional<Refusal> check(final List<BlockPos> members, final Predicate<BlockPos> full, final BlockPos pos, final Direction face,
                                          final int grid, final int cu, final int cv, final double minSpacing, final List<Anchor.Face> set,
                                          final PathCheck path, final boolean closing) {
        return check(new HashSet<>(members), Shell.of(members), full, pos, face, grid, cu, cv, minSpacing, set, path, closing);
    }

    /** The same with the members' set and shell worked out before: for a caller asking about many cells at once. */
    static Optional<Refusal> check(final Set<BlockPos> m, final Shell shell, final Predicate<BlockPos> full, final BlockPos pos, final Direction face,
                                   final int grid, final int cu, final int cv, final double minSpacing, final List<Anchor.Face> set,
                                   final PathCheck path, final boolean closing) {
        if (!m.contains(pos)) return Optional.of(Refusal.NOT_MEMBER);
        if (!exposed(m, full, pos, face) || !shell.on(pos, face)) return Optional.of(Refusal.BURIED);
        if (cu < 0 || cv < 0 || cu >= grid || cv >= grid) return Optional.of(Refusal.OUTSIDE_GRID);
        final Anchor.Face here = cell(pos, face, grid, cu, cv);
        final Vec3 w = here.world();
        for (final Anchor.Face s : set) {
            if (s.world().distanceTo(w) < minSpacing - 1e-6) return Optional.of(Refusal.TOO_CLOSE);
        }
        if (path != null && !set.isEmpty()) {
            if (!path.joins(set.get(set.size() - 1), here)) return Optional.of(Refusal.NO_PATH);
            if (closing && set.size() >= 2 && !path.joins(here, set.get(0))) return Optional.of(Refusal.NO_PATH);
        }
        return Optional.empty();
    }

    /** How many props at least {@code minSpacing} apart could still be set (a greedy count over every cell of every exposed face, stopping at {@code want}). */
    public static int room(final List<BlockPos> members, final Predicate<BlockPos> full, final int grid, final double minSpacing, final int want) {
        final List<Vec3> taken = new ArrayList<>();
        for (final FaceRef f : exposed(members, full)) {
            for (int cu = 0; cu < grid; cu++) {
                for (int cv = 0; cv < grid; cv++) {
                    final Vec3 w = cell(f.pos(), f.face(), grid, cu, cv).world();
                    boolean ok = true;
                    for (final Vec3 t : taken) if (t.distanceTo(w) < minSpacing - 1e-6) ok = false;
                    if (ok) {
                        taken.add(w);
                        if (taken.size() >= want) return taken.size();
                    }
                }
            }
        }
        return taken.size();
    }

    /** Whether a web may join two points. */
    @FunctionalInterface
    public interface PathCheck {
        boolean joins(Anchor.Face from, Anchor.Face to);
    }
}
