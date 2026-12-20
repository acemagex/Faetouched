package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.FacePath;
import dev.acemagex.heddle.api.RibbonPoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/**
 * The web of the tier-2 beat (docs/api-sketch-0.2.md, section 6): a closed loop over the vein's exposed faces joining
 * the props in the order set, gap by gap with Heddle's {@link FacePath#between}, and its notches at equal shares of each
 * gap. Worked out once on the server, at the beat's begin, and sent; no client recomputes it. Common code, no game
 * state beyond the {@link FacePath.Surface} it is given.
 *
 * @param points  the loop's points (face anchors), the last joining back to the first prop
 * @param notches each notch's distance along the loop, in blocks, in beat order
 */
public record Web(List<Anchor.Face> points, List<Float> notches) {

    /** At most this many points (a ribbon holds 256; kept well under so the beat's shown data stays under 4 KiB). */
    public static final int MAX_POINTS = 192;
    /** At most this many notches: a scene holds 64 drawings, the ribbon and a crack decal for each notch hit (and a ribbon 64 marks, one a notch). */
    public static final int MAX_NOTCHES = 63;

    public Web {
        points = List.copyOf(points);
        notches = List.copyOf(notches);
        if (points.size() > MAX_POINTS) throw new IllegalArgumentException("a web has at most " + MAX_POINTS + " points, not " + points.size());
        if (notches.size() > MAX_NOTCHES) throw new IllegalArgumentException("a web has at most " + MAX_NOTCHES + " notches, not " + notches.size());
    }

    /** The path over exposed faces from one prop to the next, or empty when there is none within {@code maxGap} blocks. */
    public static Optional<List<RibbonPoint>> gap(final FacePath.Surface surface, final Anchor.Face from, final Anchor.Face to, final double maxGap) {
        if (from.pos().equals(to.pos()) && from.face() == to.face()) return Optional.of(List.of(new RibbonPoint(from), new RibbonPoint(to)));
        return FacePath.between(surface, from, to, maxGap);
    }

    /**
     * The loop through {@code props} (at least two) with {@code perGap} notches each gap, or empty when a gap has no path
     * within {@code maxGap}, or the loop would pass {@link #MAX_POINTS} points or {@link #MAX_NOTCHES} notches. Two props
     * make a there-and-back loop on the one path.
     */
    public static Optional<Web> of(final FacePath.Surface surface, final List<Anchor.Face> props, final int perGap, final double maxGap) {
        Objects.requireNonNull(surface, "surface");
        if (props.size() < 2 || perGap < 1 || (long) props.size() * perGap > MAX_NOTCHES) return Optional.empty();
        final List<Anchor.Face> loop = new ArrayList<>();
        final List<Float> notches = new ArrayList<>();
        double at = 0;
        for (int i = 0; i < props.size(); i++) {
            final Anchor.Face a = props.get(i);
            final Anchor.Face b = props.get((i + 1) % props.size());
            final Optional<List<RibbonPoint>> g = gap(surface, a, b, maxGap);
            if (g.isEmpty()) return Optional.empty();
            final List<Anchor.Face> pts = faces(g.get());
            if (pts == null) return Optional.empty();
            // each gap starts where the last ended: its first point is the last's end, kept once
            for (int j = loop.isEmpty() ? 0 : 1; j < pts.size(); j++) loop.add(pts.get(j));
            if (loop.size() > MAX_POINTS) return Optional.empty();
            final double len = length(pts);
            for (int m = 0; m < perGap; m++) notches.add((float) (at + len * (m + 1) / (perGap + 1)));
            at += len;
        }
        return Optional.of(new Web(loop, notches));
    }

    // ---- 0.8.0: the web wrapped round the whole vein (docs/api-sketch-0.8.md, section 3) ---------------------------

    /** At most this many wrap points (every order of them is tried). */
    public static final int MAX_WRAP = 9;

    /**
     * The web a trace follows: a closed loop over the vein's outer shell through {@code wrap} points spread round its box
     * and through every prop wherever it was set, cut into legs at the props (in loop order from the first prop; one leg
     * when at most one prop stands). Empty when a joint has no path within {@code maxGap}, when the loop would pass
     * {@link #MAX_POINTS} points, or when there are fewer than two points to join.
     */
    public static Optional<List<List<Anchor.Face>>> wrapped(final Shell shell, final List<BlockPos> members, final List<Anchor.Face> props, final int wrap,
                                                            final double maxGap) {
        final List<Node> loop = loop(shell, members, props, Math.min(MAX_WRAP, wrap));
        if (loop.size() < 2) return Optional.empty();
        final FacePath.Surface surface = shell.surface();
        final List<List<Anchor.Face>> legs = new ArrayList<>();
        List<Anchor.Face> leg = new ArrayList<>();
        int total = 1;
        // two points: one way only, for the way back would lie on it
        final int joints = loop.size() == 2 ? 1 : loop.size();
        for (int i = 0; i < joints; i++) {
            final Node a = loop.get(i);
            final Node b = loop.get((i + 1) % loop.size());
            final Optional<List<RibbonPoint>> g = gap(surface, a.at, b.at, maxGap);
            if (g.isEmpty()) return Optional.empty();
            final List<Anchor.Face> pts = faces(g.get());
            if (pts == null) return Optional.empty();
            if (!leg.isEmpty() && a.prop) {
                legs.add(List.copyOf(leg));
                leg = new ArrayList<>();
            }
            for (int j = leg.isEmpty() ? 0 : 1; j < pts.size(); j++) leg.add(pts.get(j));
            total += pts.size() - 1;
            if (total > MAX_POINTS) return Optional.empty();
        }
        legs.add(List.copyOf(leg));
        return Optional.of(legs);
    }

    /** A point the loop passes: a prop, or a wrap point. */
    record Node(Anchor.Face at, boolean prop) { }

    /** The loop's points in order: the shortest tour of the wrap points, the props spliced in where each adds least, begun at the first prop. */
    static List<Node> loop(final Shell shell, final List<BlockPos> members, final List<Anchor.Face> props, final int wrap) {
        final List<Node> out = new ArrayList<>();
        for (final Anchor.Face w : tour(wraps(shell, members, props, wrap))) out.add(new Node(w, false));
        for (final Anchor.Face p : props) {
            final Vec3 at = p.world();
            int best = out.size();
            double bestD = Double.MAX_VALUE;
            for (int i = 0; i < out.size(); i++) {
                final Vec3 a = out.get(i).at.world();
                final Vec3 b = out.get((i + 1) % out.size()).at.world();
                final double d = a.distanceTo(at) + at.distanceTo(b) - a.distanceTo(b);
                if (d < bestD - 1e-9) {
                    bestD = d;
                    best = i + 1;
                }
            }
            out.add(best, new Node(p, true));
        }
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).prop && out.get(i).at.equals(props.get(0))) {
                java.util.Collections.rotate(out, -i);
                break;
            }
        }
        return out;
    }

    /** The wrap points: the lattice round the box's centre, each on the centre of a shell face of its own, less those on a prop's face. */
    static List<Anchor.Face> wraps(final Shell shell, final List<BlockPos> members, final List<Anchor.Face> props, final int wrap) {
        if (wrap <= 0 || members.isEmpty()) return List.of();
        final List<Anchor.Face> centres = new ArrayList<>();
        for (final VeinFaces.FaceRef f : shell.faces()) centres.add(new Anchor.Face(f.pos(), f.face(), 0.5F, 0.5F));
        final Vec3[] box = Ideals.box(members);
        final List<Anchor.Face> out = new ArrayList<>(Ideals.onto(centres, box[0].add(box[1]).scale(0.5), Ideals.half(members), wrap));
        out.removeIf(w -> props.stream().anyMatch(p -> p.pos().equals(w.pos()) && p.face() == w.face()));
        return out;
    }

    /** The points in the order of their shortest closed tour by straight-line distance, the first kept first (a tie keeps the earlier order). */
    static List<Anchor.Face> tour(final List<Anchor.Face> points) {
        final int n = points.size();
        if (n <= 3) return points;
        final double[][] d = new double[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) d[i][j] = points.get(i).world().distanceTo(points.get(j).world());
        final int[] order = new int[n];
        final int[] best = new int[n];
        final double[] bestLength = {Double.MAX_VALUE};
        tour(d, order, 1, 1, 0, best, bestLength);
        final List<Anchor.Face> out = new ArrayList<>(n);
        for (final int i : best) out.add(points.get(i));
        return out;
    }

    private static void tour(final double[][] d, final int[] order, final int placed, final int used, final double length, final int[] best, final double[] bestLength) {
        if (length >= bestLength[0] - 1e-9) return;
        if (placed == d.length) {
            final double all = length + d[order[placed - 1]][0];
            if (all < bestLength[0] - 1e-9) {
                bestLength[0] = all;
                System.arraycopy(order, 0, best, 0, best.length);
            }
            return;
        }
        for (int i = 1; i < d.length; i++) {
            if ((used & (1 << i)) != 0) continue;
            order[placed] = i;
            tour(d, order, placed + 1, used | (1 << i), length + d[order[placed - 1]][i], best, bestLength);
        }
    }

    /** The loop's length in blocks. */
    public double length() {
        return length(points);
    }

    /** Where a distance along the loop lies: a face anchor on the face the stretch lies on (clamped to the loop). */
    public Anchor.Face at(final double distance) {
        return at(points, distance);
    }

    /** The block a notch lies on (the block whose face carries the stretch at its distance). */
    public BlockPos notchBlock(final int notch) {
        return at(notches.get(notch)).pos();
    }

    static Anchor.Face at(final List<Anchor.Face> pts, final double distance) {
        if (pts.size() == 1) return pts.get(0);
        double left = Math.max(0, distance);
        for (int i = 1; i < pts.size(); i++) {
            final Anchor.Face a = pts.get(i - 1);
            final Anchor.Face b = pts.get(i);
            final double seg = a.world().distanceTo(b.world());
            if (left <= seg || i == pts.size() - 1) {
                // a stretch between two points lies on the face of its end point (FacePath: an edge point is given on the face it leaves first)
                final double t = seg < 1e-9 ? 1 : Math.min(1, left / seg);
                final Vec3 w = a.world().lerp(b.world(), t);
                return AnchorFrames.faceAnchor(b.pos(), b.face(), w);
            }
            left -= seg;
        }
        return pts.get(pts.size() - 1);
    }

    static double length(final List<Anchor.Face> pts) {
        double sum = 0;
        for (int i = 1; i < pts.size(); i++) sum += pts.get(i - 1).world().distanceTo(pts.get(i).world());
        return sum;
    }

    private static List<Anchor.Face> faces(final List<RibbonPoint> pts) {
        final List<Anchor.Face> out = new ArrayList<>(pts.size());
        for (final RibbonPoint p : pts) {
            if (!(p.at() instanceof Anchor.Face f)) return null;
            out.add(f);
        }
        return out;
    }

    // ---- the stored and shown form: packed, so a web of 192 points is about 3 KiB of NBT at most ------------------

    /** Writes the web into a tag: {@code web_pos} (longs), {@code web_face} (bytes), {@code web_uv} (ints, u and v as 16 bits each), {@code notches} (floats as ints). */
    public void write(final CompoundTag t) {
        final long[] pos = new long[points.size()];
        final byte[] face = new byte[points.size()];
        final int[] uv = new int[points.size()];
        for (int i = 0; i < points.size(); i++) {
            final Anchor.Face f = points.get(i);
            pos[i] = f.pos().asLong();
            face[i] = (byte) f.face().get3DDataValue();
            uv[i] = (unit16(f.u()) << 16) | unit16(f.v());
        }
        final int[] n = new int[notches.size()];
        for (int i = 0; i < n.length; i++) n[i] = Float.floatToIntBits(notches.get(i));
        t.putLongArray("web_pos", pos);
        t.putByteArray("web_face", face);
        t.putIntArray("web_uv", uv);
        t.putIntArray("notches", n);
    }

    /** Reads a web written by {@link #write}, or empty when the tag holds none or a broken one. */
    public static Optional<Web> read(final CompoundTag t) {
        if (!t.contains("web_pos")) return Optional.empty();
        final long[] pos = t.getLongArray("web_pos");
        final byte[] face = t.getByteArray("web_face");
        final int[] uv = t.getIntArray("web_uv");
        final int[] n = t.getIntArray("notches");
        if (pos.length != face.length || pos.length != uv.length || pos.length > MAX_POINTS || n.length > MAX_NOTCHES) return Optional.empty();
        final List<Anchor.Face> pts = new ArrayList<>(pos.length);
        for (int i = 0; i < pos.length; i++) {
            if (face[i] < 0 || face[i] > 5) return Optional.empty();
            pts.add(new Anchor.Face(BlockPos.of(pos[i]), Direction.from3DDataValue(face[i]), fromUnit16(uv[i] >>> 16), fromUnit16(uv[i] & 0xFFFF)));
        }
        final List<Float> notches = new ArrayList<>(n.length);
        for (final int bits : n) {
            final float f = Float.intBitsToFloat(bits);
            if (!Float.isFinite(f) || f < 0) return Optional.empty();
            notches.add(f);
        }
        return Optional.of(new Web(pts, notches));
    }

    static int unit16(final float u) {
        return Math.round(Math.max(0, Math.min(1, u)) * 65535);
    }

    static float fromUnit16(final int s) {
        return (s & 0xFFFF) / 65535F;
    }
}
