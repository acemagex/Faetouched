package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.FacePath;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * A vein's outer shell (0.8.0, docs/api-sketch-0.8.md, section 1): the member faces whose neighbour is not a member and
 * is joined to the world outside the members' box by a run of non-member blocks, face to face, whatever fills them
 * (air or rock). A pocket the members close round is not on it, nor is one open to the outside only across an edge or a
 * corner: no digging ever opens its faces, vein blocks being unbreakable. Worked out from the members alone, so it is
 * the same whatever the player has dug. Pure.
 */
public final class Shell {

    /** Fewer members than this cannot close a pocket (a block has six neighbours). */
    private static final int CLOSING = 6;

    private final List<BlockPos> members;
    private final Set<BlockPos> set;
    private final Set<BlockPos> pockets;

    private Shell(final List<BlockPos> members, final Set<BlockPos> set, final Set<BlockPos> pockets) {
        this.members = members;
        this.set = set;
        this.pockets = pockets;
    }

    public static Shell of(final List<BlockPos> members) {
        final List<BlockPos> list = List.copyOf(members);
        final Set<BlockPos> set = new HashSet<>(list);
        return new Shell(list, set, list.size() < CLOSING ? Set.of() : pockets(set));
    }

    /** The non-member blocks of the members' box that the outside does not reach, flooding the box grown by one. */
    private static Set<BlockPos> pockets(final Set<BlockPos> set) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (final BlockPos m : set) {
            x0 = Math.min(x0, m.getX() - 1);
            y0 = Math.min(y0, m.getY() - 1);
            z0 = Math.min(z0, m.getZ() - 1);
            x1 = Math.max(x1, m.getX() + 1);
            y1 = Math.max(y1, m.getY() + 1);
            z1 = Math.max(z1, m.getZ() + 1);
        }
        final Set<BlockPos> reached = new HashSet<>();
        final ArrayDeque<BlockPos> next = new ArrayDeque<>();
        final BlockPos corner = new BlockPos(x0, y0, z0);
        reached.add(corner);
        next.add(corner);
        while (!next.isEmpty()) {
            final BlockPos p = next.poll();
            for (final Direction d : Direction.values()) {
                final BlockPos q = p.relative(d);
                if (q.getX() < x0 || q.getX() > x1 || q.getY() < y0 || q.getY() > y1 || q.getZ() < z0 || q.getZ() > z1) continue;
                if (set.contains(q) || !reached.add(q)) continue;
                next.add(q);
            }
        }
        // only a pocket's blocks beside a member matter: every other one is reached through them or not asked about
        final Set<BlockPos> out = new HashSet<>();
        for (final BlockPos m : set) {
            for (final Direction d : Direction.values()) {
                final BlockPos q = m.relative(d);
                if (!set.contains(q) && !reached.contains(q)) out.add(q);
            }
        }
        return out;
    }

    /** Whether a block beside a member is neither a member nor in a pocket. */
    public boolean outside(final BlockPos pos) {
        return !set.contains(pos) && !pockets.contains(pos);
    }

    /** Whether a member's face is on the shell. */
    public boolean on(final BlockPos pos, final Direction face) {
        return set.contains(pos) && outside(pos.relative(face));
    }

    /** Every face of the shell, in member order, then face order. */
    public List<VeinFaces.FaceRef> faces() {
        final List<VeinFaces.FaceRef> out = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            for (final Direction d : Direction.values()) if (on(members.get(i), d)) out.add(new VeinFaces.FaceRef(i, members.get(i), d));
        }
        return out;
    }

    /** The surface Heddle's {@link FacePath} walks: members and pocket blocks hide a face beside them, rock never does; only members carry the path. */
    public FacePath.Surface surface() {
        return new FacePath.Surface() {
            @Override
            public boolean opaque(final BlockPos pos) {
                return !outside(pos);
            }

            @Override
            public boolean carries(final BlockPos pos) {
                return set.contains(pos);
            }
        };
    }
}
