package dev.acemagex.pollard.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.Cutting;
import dev.acemagex.pollard.rules.Limbs;
import dev.acemagex.pollard.rules.Soundness;
import dev.acemagex.pollard.rules.Timber;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A log is limbed in one long hold, as its holder sees it: pointed at, cut, a limb down, on to the next. Held to Heddle's rules, since no headless run draws a scene. */
class CutSketchTest {

    private static final UUID ID = new UUID(334, 1);
    private static final TargetIdentity LOG = TargetIdentity.ofEntity(ResourceLocation.fromNamespaceAndPath("pollard", "log"), ID);
    private static final int THICK = 8;
    private static final int LIMB = 3;

    private final FakeScenes heddle = new FakeScenes();
    private final CutSketch sketch = new CutSketch(new Sketch(() -> heddle, FakeScenes.ID), LOG, ID);

    /** A stem this long that has a limb of one block on each of its four sides at every place from here up. */
    private static Timber log(final int tall, final int from) {
        final Map<BlockPos, Integer> radii = new HashMap<>();
        final List<BlockPos> places = new ArrayList<>();
        for (int up = 0; up < tall; up++) places.add(new BlockPos(0, up, 0));
        places.forEach(p -> radii.put(p, THICK));
        for (int up = from; up < tall - 1; up++) for (final Direction out : Direction.Plane.HORIZONTAL) {
            places.add(new BlockPos(0, up, 0).relative(out));
            radii.put(places.getLast(), LIMB);
        }
        final List<Timber.Block> wood = new ArrayList<>();
        for (final BlockPos p : places) {
            final int[] joins = new int[6];
            // two limbs one over the other do not grow on into each other
            for (final Direction d : Direction.values()) if (p.getX() + p.getZ() == 0 || p.relative(d).getX() == 0 && p.relative(d).getZ() == 0) joins[d.get3DDataValue()] = Math.min(radii.get(p), radii.getOrDefault(p.relative(d), 0));
            wood.add(Timber.Block.grown(p, radii.get(p), joins, 0));
        }
        return Timber.felled(ResourceLocation.fromNamespaceAndPath("dynamictrees", "oak"), Direction.NORTH, Soundness.PLAIN, wood, Limbs.of(wood), new BitSet());
    }

    private static Optional<Vec3> foot(final Timber log, final int limb) {
        return log.limb(limb).map(cut -> log.lying(cut.at()));
    }

    /** How far down the sides of the wood a cut is drawn, in blocks. */
    private double deep(final int place) {
        final List<RibbonPoint> points = heddle.drawn(LOG, "kerf." + place);
        return ((Anchor.EntityPoint) points.get(0).at()).local().distanceTo(((Anchor.EntityPoint) points.get(1).at()).local());
    }

    private Set<String> holds() {
        return heddle.get(FakeScenes.ID, LOG).orElseThrow().scene().picks().stream().map(PickVolume::key).collect(Collectors.toSet());
    }

    @Test
    void oneHoldTakesLimbAfterLimb() {
        Timber log = log(4, 2);
        assertEquals(List.of(1, 2, 3, 4), log.limbs());
        final int whole = log.limb(1).orElseThrow().ticks();
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE, false, true, 100);
        final Set<String> held = holds();
        assertTrue(heddle.shows(LOG, "ring.1") && heddle.shows(LOG, "ring.4") && !heddle.shows(LOG, "kerf.1"));

        long now = 100;
        Cutting cutting = Cutting.NONE;
        for (int limb = 1; limb <= 2; limb++) {
            sketch.point(foot(log, limb));
            cutting = cutting.on(limb, now);
            sketch.draw(log, Cuts.LIMBS, cutting, false, true, now);
            double was = 0;
            for (int tick = 1; tick < whole; tick++) {
                assertTrue(sketch.deeper(now + tick).isPresent());
                // the crosshair shakes off the log and back on, and the next limb is pointed at for a moment
                if (tick % 5 == 0) {
                    sketch.point(Optional.empty());
                    sketch.point(foot(log, 3));
                    sketch.point(foot(log, limb));
                }
                assertTrue(deep(limb) > was, "limb " + limb + " is drawn no deeper at tick " + tick);
                was = deep(limb);
            }
            // it drops: the wood is heard of first, what Stint tells a tick later
            now += whole;
            log = log.without(limb);
            sketch.draw(log, Cuts.LIMBS, cutting, false, true, now);
            assertEquals(held, holds(), "what the hold began on is gone with limb " + limb);
            final int off = limb;
            cutting = cutting.without(p -> p == off);
            sketch.draw(log, Cuts.LIMBS, cutting, false, true, now + 1);
            assertFalse(heddle.shows(LOG, "ring." + limb) || heddle.shows(LOG, "kerf." + limb), "limb " + limb + " is off and still drawn");
            assertEquals(held, holds());
        }

        // let go half way through the third, and taken up once more
        cutting = cutting.on(3, now).still(now + whole / 2, whole);
        sketch.draw(log, Cuts.LIMBS, cutting, false, true, now + whole / 2);
        final double let = deep(3);
        assertTrue(let > 0 && sketch.deeper(now + whole).isEmpty());
        cutting = cutting.on(3, now + whole);
        sketch.draw(log, Cuts.LIMBS, cutting, false, true, now + whole);
        sketch.deeper(now + whole + 3);
        assertTrue(deep(3) > let, "a cut gone on with is drawn no deeper");

        // the last limb is off, and the stem is next: the hold may still be on
        for (final int limb : log.limbs()) log = log.without(limb);
        sketch.draw(log, Cuts.LENGTHS, Cutting.NONE, false, true, now);
        assertEquals(held, holds());
        assertTrue(heddle.shows(LOG, "ring.1") && heddle.shows(LOG, "ring.3") && !heddle.shows(LOG, "ring.4"), "a stem of 4 blocks is cut in 3 places");
        sketch.clear();
        assertTrue(heddle.get(FakeScenes.ID, LOG).isEmpty());
    }

    /** The place whose ring is brighter than the others, 0 for none. */
    private int bright() {
        final List<Integer> bright = IntStream.rangeClosed(1, 4).filter(n -> heddle.shows(LOG, "ring." + n) && heddle.colour(LOG, "ring." + n) == 0xE0FFF2C0).boxed().toList();
        assertTrue(bright.size() < 2, "more than one ring is bright: " + bright);
        return bright.isEmpty() ? 0 : bright.get(0);
    }

    /** What is bright is what the server would cut: the nearest, but while one is being cut that one, as long as no other is clearly nearer. A crosshair that stays is told of once, and the next limb is bright when the one before it is off. */
    @Test
    void theBrightRingIsWhatWouldBeCut() {
        final Timber log = log(4, 2);
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE, false, true, 0);
        assertEquals(0, bright());
        final Vec3 one = foot(log, 1).orElseThrow();
        final Vec3 two = foot(log, 2).orElseThrow();
        final Vec3 between = one.lerp(two, 0.55);
        assertEquals(2, Cuts.LIMBS.meant(log, between, 0));
        sketch.point(Optional.of(one));
        assertEquals(1, bright());
        sketch.point(Optional.of(between));
        assertEquals(2, bright(), "a press would cut the second");
        sketch.point(Optional.of(one));
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE.on(1, 0), false, true, 0);
        sketch.point(Optional.of(between));
        assertEquals(1, bright(), "the hold is still on the first");
        sketch.draw(log.without(1), Cuts.LIMBS, Cutting.NONE.on(1, 0), false, true, 50);
        assertEquals(2, bright(), "the first is off, and the crosshair has not moved");
        sketch.draw(log.without(1), Cuts.LIMBS, Cutting.NONE, false, true, 51);
        assertEquals(2, bright());
        sketch.point(Optional.empty());
        assertEquals(0, bright());
    }

    /** With more limbs than one volume has room for, the hold still begins on what stays, and the cut being made is drawn. */
    @Test
    void aLogWithManyLimbs() {
        Timber log = log(20, 2);
        final List<Integer> limbs = log.limbs();
        assertEquals(68, limbs.size());
        final int last = limbs.getLast();
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE.on(last, 0), false, true, 0);
        final Set<String> held = holds();
        assertEquals(Math.ceilDiv(limbs.size(), PickShape.Boxes.MAX - 8), held.size());
        for (int tick = 1; tick < 10; tick++) sketch.deeper(tick);
        assertTrue(deep(last) > 0);
        for (final int limb : limbs) {
            log = log.without(limb);
            if (!log.limbs().isEmpty()) sketch.draw(log, Cuts.LIMBS, Cutting.NONE, false, true, 10);
            assertEquals(held, holds());
        }
    }

    /** Heddle asks the volume a hold began on before the others, so that one's stem may be told of behind a limb of another: the hold still means what is seen. */
    @Test
    void aHoldMeansWhatIsSeen() {
        final Timber log = log(8, 2);
        assertEquals(20, log.limbs().size());
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE, false, true, 0);
        final List<PickVolume> volumes = heddle.get(FakeScenes.ID, LOG).orElseThrow().scene().picks();
        final Random random = new Random(334);
        int apart = 0;
        for (int n = 0; n < 20_000; n++) {
            final Vec3 eye = new Vec3(random.nextDouble(-3, 3), random.nextDouble(1.2, 3), random.nextDouble(-9, 1));
            // nobody looks out of the inside of a limb
            if (log.limbs().stream().anyMatch(limb -> Cuts.grip(log, log.limb(limb).orElseThrow()).contains(eye))) continue;
            final Vec3 to = log.lying(new Vec3(random.nextDouble(-1.5, 1.5), random.nextDouble(1, 8), random.nextDouble(-1.5, 1.5)));
            final Vec3 end = eye.add(to.subtract(eye).scale(1.5));
            final List<Optional<Vec3>> hits = volumes.stream().map(v -> v.shape().clip(eye.add(PropPose.DEFAULT.pivot()), end.add(PropPose.DEFAULT.pivot())).map(hit -> hit.point().subtract(PropPose.DEFAULT.pivot()))).toList();
            final Optional<Vec3> first = hits.stream().flatMap(Optional::stream).min(Comparator.comparingDouble(eye::distanceToSqr));
            if (first.isEmpty()) continue;
            final int bright = Cuts.LIMBS.meant(log, first.get(), 0);
            for (final Optional<Vec3> held : hits) {
                if (held.isEmpty()) continue;
                if (Cuts.LIMBS.meant(log, held.get(), 0) != bright) apart++;
                assertEquals(bright, Cuts.LIMBS.meant(log, Cuts.LIMBS.seen(log, eye, held.get()), 0), "from " + eye + " to " + end + " held at " + held.get());
            }
        }
        assertTrue(apart > 100, "only " + apart + " looks tell the two apart");
    }

    /** One who only watches holds nothing, and sees the cuts. */
    @Test
    void whoWatchesSeesTheCuts() {
        final Timber log = log(4, 2);
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE.on(2, 0), false, false, 0);
        assertFalse(heddle.shows(LOG, "ring.2"));
        sketch.deeper(5);
        sketch.deeper(10);
        assertTrue(deep(2) > 0 && holds().isEmpty());
    }

    /** With a wedge in the other hand the grain is shown and no ring, and the split runs from the butt to the top as the hold lasts; whoever sees no wedge of their own sees what is split. */
    @Test
    void aWedgeShowsTheGrain() {
        Timber log = log(4, 2);
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE, true, true, 0);
        assertTrue(heddle.shows(LOG, "ring.1") && !heddle.shows(LOG, "ring." + Cuts.ALONG), "a stem with limbs is not split");
        for (final int limb : log.limbs()) log = log.without(limb);
        final int whole = log.along().ticks();
        sketch.draw(log, Cuts.LENGTHS, Cutting.NONE, true, true, 0);
        assertTrue(heddle.shows(LOG, "ring." + Cuts.ALONG) && !heddle.shows(LOG, "ring.1"));
        assertEquals(0x70F2E2B0, heddle.colour(LOG, "ring." + Cuts.ALONG));
        sketch.point(Optional.of(new Vec3(0, 1, -1)));
        assertEquals(0xE0FFF2C0, heddle.colour(LOG, "ring." + Cuts.ALONG));
        final Cutting cutting = Cutting.NONE.on(Cuts.ALONG, 0);
        for (final boolean mine : new boolean[] {true, false}) {
            sketch.draw(log, Cuts.LENGTHS, cutting, mine, mine, 1);
            double was = 0;
            for (int tick = 1; tick <= whole; tick++) {
                assertTrue(sketch.deeper(tick).isPresent());
                final List<RibbonPoint> line = heddle.drawn(LOG, "kerf." + Cuts.ALONG);
                final double far = -((Anchor.EntityPoint) line.getLast().at()).local().z;
                assertEquals(4.0 * tick / whole, far, 1e-9);
                assertTrue(far > was);
                was = far;
            }
        }
        // taken up in the middle of a cut across, the wedge turns nothing round: that cut goes on and is the one meant
        sketch.draw(log, Cuts.LENGTHS, Cutting.NONE.on(2, 0), true, true, 1);
        assertTrue(heddle.shows(LOG, "ring.2") && !heddle.shows(LOG, "ring." + Cuts.ALONG));
        assertEquals(0xE0FFF2C0, heddle.colour(LOG, "ring.2"));
        // the wedge put away: rings again, and the split that was begun is still seen
        sketch.draw(log, Cuts.LENGTHS, cutting.still(3, whole), false, true, 4);
        assertTrue(heddle.shows(LOG, "ring.1") && !heddle.shows(LOG, "ring." + Cuts.ALONG) && heddle.shows(LOG, "kerf." + Cuts.ALONG));
    }
}
