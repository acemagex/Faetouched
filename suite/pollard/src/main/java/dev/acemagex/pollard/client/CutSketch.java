package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.Cutting;
import dev.acemagex.pollard.rules.Girth;
import dev.acemagex.pollard.rules.Timber;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One log being cut up, as it is drawn and taken hold of: the places it may be cut at, the one that is meant, and the cuts begun. It asks nothing of the running game, so a test can take it through a whole hold. */
final class CutSketch {

    private static final String HOLD = "hold.";
    private static final String RING = "ring.";
    private static final String KERF = "kerf.";
    private static final int GUIDE = 0x70F2E2B0;
    private static final int MEANT = 0xE0FFF2C0;
    private static final float LINE = 0.04F;
    private static final float OPEN = 0.07F;
    private static final float DARK = 0.85F;
    /** Places past this many show no ring, so that a scene still holds the cuts. */
    private static final int RINGS = 48;
    /** The boxes round the stem in each volume, and the limbs that share one with them. */
    private static final int STEMS = 8;
    private static final int LIMBS = PickShape.Boxes.MAX - STEMS;
    /** The default pose turns a shape about the middle of a block, so a shape round an entity stands this far off. */
    private static final Vec3 PIVOT = PropPose.DEFAULT.pivot();

    private final Sketch sketch;
    private final TargetIdentity at;
    private final UUID log;
    private Timber timber;
    /** What is being done to it now, and how far that has got; none when there is nothing to do. */
    private Cuts cuts;
    private Cutting cutting = Cutting.NONE;
    /** Whether a hold would split the stem along its grain, and not cut it in two; a cut that goes on is not turned into a split. */
    private boolean splits;
    /** The point of the lying log the crosshair is on: one that stays there is not told of again. */
    private Optional<Vec3> on = Optional.empty();
    private int meant;
    private int volumes = 1;

    CutSketch(final Sketch sketch, final TargetIdentity at, final UUID log) {
        this.sketch = sketch;
        this.at = at;
        this.log = log;
    }

    /** Drawn anew, its wood or the work on it being another; only whoever holds the work can take hold of the log. */
    void draw(final Timber wood, final Cuts next, final Cutting now, final boolean wedge, final boolean mine, final double tick) {
        timber = wood;
        splits = wedge && next == Cuts.LENGTHS && (!now.goes() || now.at() == Cuts.ALONG);
        cuts = next;
        cutting = now;
        meant = meant();
        final List<Drawing> lines = new ArrayList<>();
        kerf(cutting.at(), tick).ifPresent(lines::add);
        final List<Integer> places = cuts.places(timber);
        for (final int place : places) if (place != cutting.at()) kerf(place, tick).ifPresent(lines::add);
        if (cutting.at() != Cuts.ALONG) kerf(Cuts.ALONG, tick).ifPresent(lines::add);
        if (mine) (splits ? List.of(Cuts.ALONG) : places).stream().limit(RINGS).forEach(place -> ring(place).ifPresent(lines::add));
        sketch.put(at, mine ? holds() : List.of(), lines);
    }

    /** There is nothing to cut, for now or for good. */
    void clear() {
        cuts = null;
        cutting = Cutting.NONE;
        on = Optional.empty();
        meant = 0;
        sketch.remove(at);
    }

    /** The crosshair is on this point of the lying log, or on none of it: the place that would be cut is brighter than the others. */
    void point(final Optional<Vec3> lies) {
        if (cuts == null) return;
        on = lies;
        final int was = meant;
        meant = meant();
        if (meant == was) return;
        final List<Drawing> rings = new ArrayList<>();
        ring(was).ifPresent(rings::add);
        ring(meant).ifPresent(rings::add);
        sketch.stamp(at, rings);
    }

    /** The place that would be cut, by the rule the server goes by: a length is cut where its hold began, wherever that wanders. */
    private int meant() {
        if (cuts == Cuts.LENGTHS && cutting.goes()) return on.isPresent() ? cutting.at() : 0;
        return on.map(point -> splits ? Cuts.ALONG : cuts.meant(timber, point, cutting.at())).orElse(0);
    }

    /** While somebody cuts: the cut as deep as it is by now. Answers with where that is on the lying log. */
    Optional<Vec3> deeper(final double tick) {
        if (cuts == null || !cutting.goes()) return Optional.empty();
        kerf(cutting.at(), tick).ifPresent(line -> sketch.stamp(at, List.of(line)));
        return cuts.cut(timber, cutting.at()).map(cut -> timber.lying(cut.at()));
    }

    // ---- lines -----------------------------------------------------------------------------------------------------------

    private Optional<Drawing> ring(final int place) {
        return cuts.cut(timber, place).map(cut -> ribbon(RING + place, place == Cuts.ALONG ? timber.grain(1) : timber.girth(cut).round(), LINE, place == meant ? MEANT : GUIDE, Layer.DECAL, Blend.TINT));
    }

    private Optional<Drawing> kerf(final int place, final double tick) {
        final double done = cutting.done(place, tick);
        if (done <= 0) return Optional.empty();
        return cuts.cut(timber, place).map(cut -> {
            final double share = done / cut.ticks();
            return ribbon(KERF + place, place == Cuts.ALONG ? timber.grain(share) : timber.girth(cut).through(share), OPEN, Blend.dark(DARK), Layer.RIBBON, Blend.DARKEN);
        });
    }

    private Drawing ribbon(final String key, final List<Girth.Point> points, final float width, final int argb, final Layer layer, final Blend blend) {
        return new Drawing.Ribbon(key, points.stream().map(p -> new RibbonPoint(new Anchor.EntityPoint(log, -1, p.at(), Vec3.atLowerCornerOf(p.faces().getNormal())))).toList(),
                width, argb, List.of(), layer, blend);
    }

    // ---- what a hand holds -----------------------------------------------------------------------------------------------

    /**
     * The stem and the feet of the limbs. Heddle breaks a hold off when the volume it began on goes from the scene, and a hold
     * goes on along the log while limbs drop off it: so no limb has a volume of its own, and as many volumes stay as there were.
     */
    private List<PickVolume> holds() {
        final List<AABB> stem = timber.boxes(STEMS).stream().map(box -> box.inflate(Cuts.CLEAR).move(PIVOT)).toList();
        final List<AABB> grips = cuts == Cuts.LIMBS ? cuts.places(timber).stream().flatMap(n -> cuts.cut(timber, n).stream()).map(cut -> Cuts.grip(timber, cut).move(PIVOT)).toList() : List.of();
        volumes = Math.max(volumes, Math.ceilDiv(grips.size(), LIMBS));
        final List<PickVolume> out = new ArrayList<>(volumes);
        for (int n = 0; n < volumes; n++) {
            final List<AABB> boxes = new ArrayList<>(stem);
            boxes.addAll(grips.subList(Math.min(grips.size(), n * LIMBS), Math.min(grips.size(), (n + 1) * LIMBS)));
            out.add(new PickVolume(HOLD + n, new Anchor.EntityPoint(log, -1, Vec3.ZERO, new Vec3(0, 1, 0)), PropPose.DEFAULT, new PickShape.Boxes(boxes), PickInput.hold(PickButton.USE)));
        }
        return out;
    }
}
