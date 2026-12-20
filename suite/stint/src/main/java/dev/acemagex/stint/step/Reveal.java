package dev.acemagex.stint.step;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * How a vein in play is shown (0.5.0's tint, B-171, docs/api-sketch-0.5.md; since 0.8.0 also an outline like a
 * wireframe, docs/api-sketch-0.8.md, section 8): a target file's look, and which faces of each member it covers, by the
 * open-face rule on the outer shell ({@link VeinFaces#exposed}). Pure, so a plain test reaches what the client draws.
 */
public final class Reveal {

    private Reveal() {
    }

    /** A cue on each open face, or lines round the open faces. */
    public enum Style { TINT, OUTLINE }

    /** Which of an outline's edges are drawn: Heddle's {@code FaceOutline.Edges}, named here for common code. */
    public enum Edges { NEAR, FACING, ALL }

    /** An outline's line: Heddle's {@code OutlineWidth}, named here for common code. */
    public enum Width { THIN, MEDIUM, THICK }

    /** A target file's {@code reveal}: its colour (ARGB), and for an outline its edges, whether flat joins are drawn, and its width. */
    public record Look(int colour, Style style, Edges edges, boolean flatJoins, Width width) {
        /** 0.5.0's tint in a colour. */
        public static Look tint(final int colour) {
            return new Look(colour, Style.TINT, Edges.NEAR, false, Width.THIN);
        }

        /** The colour an outline's lines are drawn in: the file's, opaque (a tint's faint alpha would lose a thin line). */
        public int line() {
            return colour | 0xFF000000;
        }
    }

    /** How a record is shown: its target file's look, while the record is not released; none otherwise. */
    public static Optional<Look> look(final Optional<Look> reveal, final boolean released) {
        return released ? Optional.empty() : reveal;
    }

    /**
     * The faces with one taken out: a tier-1 beat shows its cue on the face the player looks at, and the tint, a cue on
     * the same layer, would blend into the beat's colours there; so while the record's beat runs on this client (the
     * caller decides: RevealClient asks Heddle's client timed input) the tint leaves that face.
     */
    public static Map<BlockPos, Set<Direction>> without(final Map<BlockPos, Set<Direction>> faces, final BlockPos pos, final Direction face) {
        final Set<Direction> at = faces.get(pos);
        if (at == null || !at.contains(face)) return faces;
        final Map<BlockPos, Set<Direction>> out = new LinkedHashMap<>(faces);
        final Set<Direction> less = EnumSet.noneOf(Direction.class);
        less.addAll(at);
        less.remove(face);
        out.put(pos, less);
        return out;
    }

    /** Each member's open faces on the outer shell, in member order (an empty set for a member with none, which draws nothing). */
    public static Map<BlockPos, Set<Direction>> faces(final List<BlockPos> members, final Predicate<BlockPos> full) {
        return faces(members, Shell.of(members), full);
    }

    /** The same, for a caller that keeps the members' shell. */
    public static Map<BlockPos, Set<Direction>> faces(final List<BlockPos> members, final Shell shell, final Predicate<BlockPos> full) {
        final Map<BlockPos, Set<Direction>> out = new LinkedHashMap<>();
        for (final BlockPos m : members) out.put(m, EnumSet.noneOf(Direction.class));
        for (final VeinFaces.FaceRef f : VeinFaces.exposed(shell, full)) out.get(f.pos()).add(f.face());
        return out;
    }
}
