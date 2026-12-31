package dev.acemagex.stint.api.marks;

import dev.acemagex.heddle.api.Sheet;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.IntPredicate;
import net.minecraft.world.phys.Vec3;

/**
 * A sheet to be hammered over a stake: its form, and the marks to strike in their order. The sheet's own frame has its middle at the
 * origin, where it rests on the stake and never moves, x across it, z along it and y up; places on it are told as they are
 * while it is flat. Each good blow bends the sheet everywhere a little and most about its mark, until all together give the bow.
 *
 * @param reach how far from a mark's middle a blow still counts as on it, in blocks; along the smith's line of sight up to {@link #LONGEST} times as far
 *
 * <p>Since 0.28.0.
 */
public record MarkPlan(Form form, List<Mark> marks, double reach, Dents dents) {

    /**
     * A sheet on an anvil is seen from low down, and a ring on it looks a third as high as it is wide. So what counts as on a mark is
     * longer toward the eye, up to this. More would cover the marks behind and before it.
     */
    public static final double LONGEST = 2;

    /**
     * @param width  across, in blocks
     * @param length along
     * @param round  0 for square corners, 1 for a disc or an oval
     * @param thick  how thick it is, for the eye
     * @param bowX   how far the finished sheet's left and right edges lie under its middle: up to {@link #MOST_BOW} of its width
     * @param bowZ   the same for its front and back edges, and its length
     */
    public record Form(double width, double length, double round, double thick, double bowX, double bowZ) {
        /** Bent further, a sheet's edge would fold back under it. */
        public static final double MOST_BOW = 0.6;

        public Form {
            if (!(width > 0 && width <= 4 && length > 0 && length <= 4)) throw new IllegalArgumentException("a sheet is up to 4 blocks long and wide, not " + width + " by " + length);
            if (!(round >= 0 && round <= 1)) throw new IllegalArgumentException("round is 0 to 1, not " + round);
            if (!(bowX >= 0 && bowX <= MOST_BOW * width && bowZ >= 0 && bowZ <= MOST_BOW * length)) throw new IllegalArgumentException("a sheet's bow is 0 up to " + MOST_BOW + " of its own width and length");
        }
    }

    /** @param hits the good blows it needs */
    public record Mark(double x, double z, int hits) {
        public Mark {
            if (hits < 1 || hits > 100) throw new IllegalArgumentException("a mark needs 1 to 100 blows, not " + hits);
        }
    }

    /**
     * What a blow beside every mark leaves.
     *
     * @param most  the dents a sheet can have at once; further blows beside the marks leave none
     * @param hits  the good blows that raise one again, once every mark is done
     * @param depth how deep it is, for the eye
     */
    public record Dents(int most, int hits, double depth) {
        public Dents {
            if (most < 0 || most > 16 || hits < 1 || hits > 100) throw new IllegalArgumentException("a sheet has up to 16 dents, each of 1 to 100 blows");
        }
    }

    public MarkPlan {
        Objects.requireNonNull(form, "form");
        Objects.requireNonNull(dents, "dents");
        marks = List.copyOf(marks);
        if (marks.isEmpty() || marks.size() > 32) throw new IllegalArgumentException("a sheet has 1 to 32 marks, not " + marks.size());
        if (!(reach > 0 && reach <= 1)) throw new IllegalArgumentException("reach is above 0 and at most 1, not " + reach);
        for (final Mark m : marks) {
            if (!inside(form, m.x(), m.z())) throw new IllegalArgumentException("the mark at " + m.x() + ", " + m.z() + " is not on the sheet");
        }
    }

    /** All the good blows its marks need. */
    public int blows() {
        return marks.stream().mapToInt(Mark::hits).sum();
    }

    /** The mark to strike now: a place in {@link #marks}, and after those in the state's dents ({@code marks().size()} is the first); empty once all is done. */
    public OptionalInt due(final MarkState state) {
        return from(state, 0);
    }

    /** The one that will be due after that. */
    public OptionalInt next(final MarkState state) {
        final OptionalInt due = due(state);
        return due.isEmpty() ? due : from(state, due.getAsInt() + 1);
    }

    private OptionalInt from(final MarkState state, final int first) {
        for (int k = first; k < marks.size() + state.dents().size(); k++) if (left(state, k) > 0) return OptionalInt.of(k);
        return OptionalInt.empty();
    }

    /** The good blows a mark or a dent still needs. */
    public int left(final MarkState state, final int k) {
        return k < marks.size() ? marks.get(k).hits() - state.hits(k) : dents.hits() - state.dents().get(k - marks.size()).hits();
    }

    /** What a blow did to the marks. */
    public enum Did {
        /** On the due mark, which wants more. */
        GOOD,
        /** On the due mark, which is done now. */
        MARK_DONE,
        /** On the due mark, and nothing is left to do; or a blow anywhere on a sheet that wants none any more, as after its plan was changed. */
        LAST,
        /** On a mark whose turn it isn't: nothing came of it. */
        NOT_ITS_TURN,
        /** Beside every mark: there is a dent. */
        DENT,
        /** Beside every mark, where a dent is already or the sheet has all it can have; or off the sheet. */
        BESIDE;

        public boolean good() {
            return this == GOOD || this == MARK_DONE || this == LAST;
        }
    }

    /** @param after the marks as the blow left them */
    public record Hit(Did did, MarkState after) { }

    /**
     * The oval on the metal within which a blow is on a mark.
     *
     * @param across from its middle to its side, as the smith sees it
     * @param along  from its middle to its far or near end
     */
    public record Area(Vec3 middle, Vec3 across, Vec3 along) {
        /** How many times as long as wide it is. */
        public double longer() {
            return along.length() / across.length();
        }

        public boolean has(final Vec3 at) {
            final Vec3 d = at.subtract(middle);
            final double a = d.dot(across) / across.lengthSqr(), b = d.dot(along) / along.lengthSqr();
            // the metal bends away from the flat oval
            final double off = d.subtract(across.scale(a)).subtract(along.scale(b)).lengthSqr() / across.lengthSqr();
            return a * a + b * b + off <= 1;
        }
    }

    /** The oval about a mark or a dent for one whose eye is there, in the sheet's own frame: round from straight above. */
    public Area area(final MarkState state, final int k, final Vec3 eye) {
        final Vec3 at = place(state, k);
        final Vec3 way = faces(state, k);
        final Vec3 look = eye.subtract(at).normalize();
        final double facing = look.dot(way);
        final double longer = 1 / Math.clamp(facing, 1 / LONGEST, 1.0);
        final Vec3 slope = look.subtract(way.scale(facing));
        final boolean round = longer < 1.01 || slope.lengthSqr() < 1e-6;
        final Vec3 along = (round ? new Vec3(0, 0, 1).subtract(way.scale(way.z)) : slope).normalize();
        return new Area(at, way.cross(along).scale(reach), along.scale(round ? reach : reach * longer));
    }

    /** The way the metal faces at a mark or a dent. */
    private Vec3 faces(final MarkState state, final int k) {
        final double x = k < marks.size() ? marks.get(k).x() : state.dents().get(k - marks.size()).x();
        final double z = k < marks.size() ? marks.get(k).z() : state.dents().get(k - marks.size()).z();
        final double e = 1e-3;
        // slopes and not steps: the game's normalize takes anything shorter than 1e-4 for nothing, and the product of two small steps is
        final double by = 1 / (2 * e);
        final Vec3 down = bent(state, x, z + e).subtract(bent(state, x, z - e)).scale(by);
        final Vec3 right = bent(state, x + e, z).subtract(bent(state, x - e, z)).scale(by);
        return down.cross(right).normalize();
    }

    /** A blow that met the bent sheet at a point of its own frame, by nobody's eye: every mark is as far each way. */
    public Hit strike(final MarkState state, final Vec3 at) {
        return strike(state, at, k -> at.distanceTo(place(state, k)) <= reach);
    }

    /** The same by a smith whose eye is there, in the sheet's own frame: it counts where they see it on the mark ({@link #area}). */
    public Hit strike(final MarkState state, final Vec3 at, final Vec3 eye) {
        return strike(state, at, k -> area(state, k, eye).has(at));
    }

    private Hit strike(final MarkState state, final Vec3 at, final IntPredicate on) {
        final OptionalInt due = due(state);
        if (due.isEmpty()) return new Hit(Did.LAST, state);
        if (on.test(due.getAsInt())) {
            final MarkState after = struck(state, due.getAsInt());
            return new Hit(due(after).isEmpty() ? Did.LAST : left(after, due.getAsInt()) == 0 ? Did.MARK_DONE : Did.GOOD, after);
        }
        for (int k = 0; k < marks.size(); k++) if (on.test(k)) return new Hit(Did.NOT_ITS_TURN, state);
        for (int k = 0; k < state.dents().size(); k++) if (on.test(marks.size() + k)) return new Hit(Did.BESIDE, state);
        if (state.dents().stream().filter(d -> d.hits() < dents.hits()).count() >= dents.most() || state.dents().size() >= MarkState.MOST) return new Hit(Did.BESIDE, state);
        final Vec3 flat = flat(state, at);
        // a point off the sheet has no place on the flat one: a dent there could never be raised
        if (!(square(bent(state, flat.x, flat.z).x - at.x, bent(state, flat.x, flat.z).z - at.z) < 1e-6) || !inside(form, flat.x, flat.z)) return new Hit(Did.BESIDE, state);
        final List<MarkState.Dent> all = new ArrayList<>(state.dents());
        all.add(new MarkState.Dent((float) flat.x, (float) flat.z, 0));
        return new Hit(Did.DENT, new MarkState(state.hits(), all));
    }

    private MarkState struck(final MarkState state, final int k) {
        if (k >= marks.size()) {
            final List<MarkState.Dent> all = new ArrayList<>(state.dents());
            final MarkState.Dent d = all.get(k - marks.size());
            all.set(k - marks.size(), new MarkState.Dent(d.x(), d.z(), d.hits() + 1));
            return new MarkState(state.hits(), all);
        }
        final List<Integer> hits = new ArrayList<>();
        for (int i = 0; i < marks.size(); i++) hits.add(state.hits(i) + (i == k ? 1 : 0));
        return new MarkState(hits, state.dents());
    }

    // ---------------------------------------------------------------- the bend

    /** Of a mark's work, how much bends the whole sheet; the rest bends it about the mark. */
    private static final double EVERYWHERE = 0.3;
    /** The squares the sheet is made of, each way. */
    private static final int SQUARES = 16;

    /** Where a mark or a dent lies on the sheet as it is bent. */
    public Vec3 place(final MarkState state, final int k) {
        if (k < marks.size()) return bent(state, marks.get(k).x(), marks.get(k).z());
        final MarkState.Dent d = state.dents().get(k - marks.size());
        return bent(state, d.x(), d.z());
    }

    /** Where a place of the flat sheet has come to. */
    public Vec3 bent(final MarkState state, final double x, final double z) {
        final double done = done(state, x, z);
        final double hx = form.width() / 2, hz = form.length() / 2;
        final double y = -done * (form.bowX() * (x / hx) * (x / hx) + form.bowZ() * (z / hz) * (z / hz));
        // metal that goes down comes in: a bent sheet is as long along its bend as it was flat
        return new Vec3(x / (1 + longer(form.bowX() * done, hx, x)), y - dented(state, x, z), z / (1 + longer(form.bowZ() * done, hz, z)));
    }

    private static double longer(final double drop, final double half, final double at) {
        return 2.0 / 3 * (drop / half) * (drop / half) * (at / half) * (at / half);
    }

    /** The same the other way: where on the flat sheet a point of the bent one was. */
    Vec3 flat(final MarkState state, final Vec3 at) {
        double x = at.x, z = at.z;
        for (int n = 0; n < 12; n++) {
            final Vec3 is = bent(state, x, z);
            x += at.x - is.x;
            z += at.z - is.z;
        }
        return new Vec3(x, 0, z);
    }

    /** How far the bow has come at a place, 0 to 1. */
    private double done(final MarkState state, final double x, final double z) {
        // each mark's say fades with its distance: over half the way from the middle to the edge
        final double wide = Math.min(form.width(), form.length()) / 4;
        double nearest = Double.MAX_VALUE;
        for (final Mark m : marks) nearest = Math.min(nearest, square(x - m.x(), z - m.z()));
        double say = 0, here = 0, all = 0, needs = 0;
        for (int k = 0; k < marks.size(); k++) {
            final Mark m = marks.get(k);
            final double share = (double) Math.min(state.hits(k), m.hits()) / m.hits();
            final double w = Math.exp((nearest - square(x - m.x(), z - m.z())) / (2 * wide * wide));
            say += w;
            here += w * share;
            all += share * m.hits();
            needs += m.hits();
        }
        return EVERYWHERE * all / needs + (1 - EVERYWHERE) * here / say;
    }

    private double dented(final MarkState state, final double x, final double z) {
        double deep = 0;
        final double wide = reach / 2;
        for (final MarkState.Dent d : state.dents()) {
            final double left = Math.max(0, 1 - (double) d.hits() / dents.hits());
            deep += left * dents.depth() * Math.exp(-square(x - d.x(), z - d.z()) / (2 * wide * wide));
        }
        return deep;
    }

    private static double square(final double x, final double z) {
        return x * x + z * z;
    }

    /** The sheet as the blows have bent it. Working it out takes some thousandths of a millisecond a point: keep it while the state is the same. */
    public Sheet sheet(final MarkState state) {
        return Sheet.of(SQUARES, SQUARES, form.thick(), (u, v) -> {
            final Vec3 p = outline(form, 2 * u - 1, 2 * v - 1);
            return bent(state, p.x, p.z);
        });
    }

    /** A point of the square from -1 to 1 on the sheet's own outline: the corners drawn in as far as it is round. */
    private static Vec3 outline(final Form f, final double u, final double v) {
        final double x = u + (u * Math.sqrt(1 - v * v / 2) - u) * f.round();
        final double z = v + (v * Math.sqrt(1 - u * u / 2) - v) * f.round();
        return new Vec3(x * f.width() / 2, 0, z * f.length() / 2);
    }

    private static boolean inside(final Form f, final double x, final double z) {
        final double u = x / (f.width() / 2), v = z / (f.length() / 2);
        if (Math.abs(u) > 1 || Math.abs(v) > 1) return false;
        // between a square and a disc the outline lies between theirs
        return f.round() == 0 || Math.sqrt(square(u, v)) <= 1 + (1 - f.round()) * (Math.sqrt(2) - 1);
    }

    // ---------------------------------------------------------------- which way round

    /** Whether the due mark can be seen from an eye, and if not, which way to turn the sheet. */
    public enum Side {
        SEEN,
        /** Turn it so that its near edge goes to the left. */
        TURN_LEFT,
        /** Turn it so that its near edge goes to the right. */
        TURN_RIGHT
    }

    /** Asked for a mark or a dent; {@code eye} is in the sheet's own frame, turned as the sheet is. */
    public Side side(final Sheet sheet, final MarkState state, final int k, final Vec3 eye) {
        final Vec3 at = place(state, k);
        final Vec3 way = sheet.at(at.x, at.z).map(Sheet.Spot::normal).orElse(new Vec3(0, 1, 0));
        // under 6 degrees above the metal a mark is a line
        if (way.dot(eye.subtract(at).normalize()) > 0.1) return Side.SEEN;
        // seen from above with the eye at the foot of the picture: a mark to the right comes round by its near edge going left
        return eye.x * at.z - eye.z * at.x > 0 ? Side.TURN_RIGHT : Side.TURN_LEFT;
    }
}
