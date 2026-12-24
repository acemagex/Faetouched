package dev.acemagex.pollard.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.Cutting;
import dev.acemagex.pollard.rules.Limbs;
import dev.acemagex.pollard.rules.Timber;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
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
        return Timber.felled(ResourceLocation.fromNamespaceAndPath("dynamictrees", "oak"), Direction.NORTH, wood, Limbs.of(wood), new BitSet());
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
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE, true, 100);
        final Set<String> held = holds();
        assertTrue(heddle.shows(LOG, "ring.1") && heddle.shows(LOG, "ring.4") && !heddle.shows(LOG, "kerf.1"));

        long now = 100;
        Cutting cutting = Cutting.NONE;
        for (int limb = 1; limb <= 2; limb++) {
            sketch.point(foot(log, limb));
            cutting = cutting.on(limb, now);
            sketch.draw(log, Cuts.LIMBS, cutting, true, now);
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
            sketch.draw(log, Cuts.LIMBS, cutting, true, now);
            assertEquals(held, holds(), "what the hold began on is gone with limb " + limb);
            final int off = limb;
            cutting = cutting.without(p -> p == off);
            sketch.draw(log, Cuts.LIMBS, cutting, true, now + 1);
            assertFalse(heddle.shows(LOG, "ring." + limb) || heddle.shows(LOG, "kerf." + limb), "limb " + limb + " is off and still drawn");
            assertEquals(held, holds());
        }

        // let go half way through the third, and taken up once more
        cutting = cutting.on(3, now).still(now + whole / 2, whole);
        sketch.draw(log, Cuts.LIMBS, cutting, true, now + whole / 2);
        final double let = deep(3);
        assertTrue(let > 0 && sketch.deeper(now + whole).isEmpty());
        cutting = cutting.on(3, now + whole);
        sketch.draw(log, Cuts.LIMBS, cutting, true, now + whole);
        sketch.deeper(now + whole + 3);
        assertTrue(deep(3) > let, "a cut gone on with is drawn no deeper");

        // the last limb is off, and the stem is next: the hold may still be on
        for (final int limb : log.limbs()) log = log.without(limb);
        sketch.draw(log, Cuts.LENGTHS, Cutting.NONE, true, now);
        assertEquals(held, holds());
        assertTrue(heddle.shows(LOG, "ring.1") && heddle.shows(LOG, "ring.3") && !heddle.shows(LOG, "ring.4"), "a stem of 4 blocks is cut in 3 places");
        sketch.clear();
        assertTrue(heddle.get(FakeScenes.ID, LOG).isEmpty());
    }

    /** With more limbs than one volume has room for, the hold still begins on what stays, and the cut being made is drawn. */
    @Test
    void aLogWithManyLimbs() {
        Timber log = log(20, 2);
        final List<Integer> limbs = log.limbs();
        assertEquals(68, limbs.size());
        final int last = limbs.getLast();
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE.on(last, 0), true, 0);
        final Set<String> held = holds();
        assertEquals(Math.ceilDiv(limbs.size(), PickShape.Boxes.MAX - 8), held.size());
        for (int tick = 1; tick < 10; tick++) sketch.deeper(tick);
        assertTrue(deep(last) > 0);
        for (final int limb : limbs) {
            log = log.without(limb);
            if (!log.limbs().isEmpty()) sketch.draw(log, Cuts.LIMBS, Cutting.NONE, true, 10);
            assertEquals(held, holds());
        }
    }

    /** One who only watches holds nothing, and sees the cuts. */
    @Test
    void whoWatchesSeesTheCuts() {
        final Timber log = log(4, 2);
        sketch.draw(log, Cuts.LIMBS, Cutting.NONE.on(2, 0), false, 0);
        assertFalse(heddle.shows(LOG, "ring.2"));
        sketch.deeper(5);
        sketch.deeper(10);
        assertTrue(deep(2) > 0 && holds().isEmpty());
    }
}
