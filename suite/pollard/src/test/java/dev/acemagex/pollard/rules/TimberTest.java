package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.IntUnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A felled log: 8 blocks of trunk, thinner towards the top, and four limbs of 3 blocks off its fifth, of which the one it falls on is broken. */
class TimberTest {

    private static final ResourceLocation OAK = ResourceLocation.fromNamespaceAndPath("dynamictrees", "oak");
    private static final int TALL = 8;
    private static final int LIMB_UP = 4;
    private static final int LIMB = 3;
    private static final double NEAR = 1e-9;

    private static int thick(final int up) {
        return up < 4 ? 8 : 6;
    }

    /** The tree's blocks, each joined to its neighbours as Dynamic Trees joins them: by the thickness of the thinner. */
    private static List<Timber.Block> tree(final IntUnaryOperator thick) {
        final Map<BlockPos, Integer> radii = new HashMap<>();
        final List<BlockPos> places = new ArrayList<>();
        for (int up = 0; up < TALL; up++) places.add(new BlockPos(0, up, 0));
        places.forEach(p -> radii.put(p, thick.applyAsInt(p.getY())));
        for (final Direction out : Direction.Plane.HORIZONTAL) for (int i = 1; i <= LIMB; i++) {
            final BlockPos p = new BlockPos(0, LIMB_UP, 0).relative(out, i);
            places.add(p);
            radii.put(p, 3);
        }
        final List<Timber.Block> out = new ArrayList<>();
        for (final BlockPos p : places) {
            final int[] joins = new int[6];
            for (final Direction d : Direction.values()) joins[d.get3DDataValue()] = Math.min(radii.get(p), radii.getOrDefault(p.relative(d), 0));
            out.add(Timber.Block.grown(p, radii.get(p), joins, p.getY() == LIMB_UP && p.getX() + p.getZ() != 0 ? 1 : 0));
        }
        return out;
    }

    private static Timber felled(final Direction toward) {
        return felled(toward, Soundness.PLAIN);
    }

    private static Timber felled(final Direction toward, final Soundness soundness) {
        final List<Timber.Block> wood = tree(TimberTest::thick);
        final Limbs limbs = Limbs.of(wood);
        return Timber.felled(OAK, toward, soundness, wood, limbs, limbs.broken(toward, p -> false));
    }

    private static Timber trimmed(final Direction toward) {
        Timber log = felled(toward);
        for (final int limb : log.limbs()) log = log.without(limb);
        return log;
    }

    private static void near(final Vec3 want, final Vec3 is, final String why) {
        assertTrue(want.distanceTo(is) < NEAR, why + ": " + is + ", not " + want);
    }

    private static void near(final AABB want, final AABB is, final String why) {
        near(want.getMinPosition(), is.getMinPosition(), why);
        near(want.getMaxPosition(), is.getMaxPosition(), why);
    }

    // ---- where it lies ---------------------------------------------------------------------------------------------------

    @Test
    void itLiesAlongTheWayItFellWithItsButtHere() {
        for (final Direction toward : Direction.Plane.HORIZONTAL) {
            final Timber log = felled(toward);
            assertEquals(TALL, log.length());
            assertEquals(toward, log.toward());
            final List<AABB> stem = log.boxes(4);
            assertEquals(4, stem.size());
            near(new Vec3(0, 0.5, 0).relative(toward, 1), stem.get(0).getCenter(), "the first box, toward " + toward);
            // the upper half is thinner, and its middle lies as high as the butt's
            near(new Vec3(0, 0.5, 0).relative(toward, 7), stem.get(3).getCenter(), "the last box, toward " + toward);
            assertEquals(1, stem.get(0).getYsize(), NEAR);
            assertEquals(12 / 16.0, stem.get(3).getYsize(), NEAR);
            assertEquals(0, stem.get(0).minY, NEAR, "it lies on its underside");
        }
    }

    @Test
    void theLimbItFellOnIsGoneAndTheOneOppositeStandsUp() {
        for (final Direction toward : Direction.Plane.HORIZONTAL) {
            final Timber log = felled(toward);
            assertEquals(List.of(1, 2, 3), log.limbs());
            final List<Direction> grow = log.limbs().stream().map(n -> log.lying(log.limb(n).orElseThrow().grows())).toList();
            assertTrue(grow.contains(Direction.UP) && grow.contains(toward.getClockWise()) && grow.contains(toward.getCounterClockWise()), "felled " + toward + " its limbs grow " + grow);
            final AABB whole = log.whole();
            assertEquals(0, whole.minY, NEAR);
            assertEquals(0.5 + LIMB, whole.maxY, 0.51);
            final Timber.Block joint = log.blocks().get(LIMB_UP);
            assertEquals(0, joint.joined(toward), "it still grows on into the limb that broke");
            assertEquals(3, joint.joined(toward.getOpposite()));
        }
    }

    @Test
    void aPointOfTheTreeLiesWhereItCameDown() {
        final Timber log = felled(Direction.EAST);
        near(new Vec3(5, 0.5, 0), log.lying(new Vec3(0, 5, 0)), "a point in the middle of the trunk");
        near(new Vec3(5, 2.5, 0), log.lying(new Vec3(-2, 5, 0)), "a point on the side away from the fall");
        near(new Vec3(5, 0.5, 2), log.lying(new Vec3(0, 5, 2)), "a point beside it");
        assertEquals(Direction.EAST, log.lying(Direction.UP));
        assertEquals(Direction.DOWN, log.lying(Direction.EAST));
        assertEquals(Direction.SOUTH, log.lying(Direction.SOUTH));
    }

    // ---- its wood --------------------------------------------------------------------------------------------------------

    @Test
    void itsWoodIsReckonedByKind() {
        final int stem = 4 * WoodShare.voxels(8) + 4 * WoodShare.voxels(6);
        final int limb = LIMB * WoodShare.voxels(3);
        final Timber log = felled(Direction.NORTH);
        assertEquals("[" + stem + ", " + 3 * limb + "]", Arrays.toString(log.voxels(b -> true)));
        assertEquals("[0, " + limb + "]", Arrays.toString(log.voxels(b -> b.limb() == 2)));
        assertEquals("[" + stem + ", " + 2 * limb + "]", Arrays.toString(log.without(2).voxels(b -> true)));
        assertEquals(List.of(1, 3), log.without(2).limbs(), "the other limbs keep their numbers");
        assertEquals("[" + stem + "]", Arrays.toString(trimmed(Direction.NORTH).voxels(b -> true)));
    }

    /** How well its tree was felled goes with every piece of it, saved and sent; wood like any other says nothing of it. */
    @Test
    void everyPieceIsAsSoundAsTheTree() {
        for (final Soundness soundness : Soundness.values()) {
            Timber log = felled(Direction.EAST, soundness);
            assertEquals(soundness, log.soundness());
            for (final int limb : log.limbs()) log = log.without(limb);
            for (final Timber piece : List.of(log, log.below(3), log.above(3), log.above(3).below(2))) {
                assertEquals(soundness, piece.soundness());
                assertEquals(soundness, Timber.read(piece.write()).orElseThrow().soundness());
                assertEquals(soundness != Soundness.PLAIN, piece.write().contains("soundness"));
            }
        }
        // of a later version that knows a better one, or of nobody's making
        final CompoundTag odd = felled(Direction.EAST).write();
        odd.putByte("soundness", (byte) 9);
        assertEquals(Soundness.CLEAR, Timber.read(odd).orElseThrow().soundness());
        odd.putByte("soundness", (byte) -9);
        assertEquals(Soundness.PLAIN, Timber.read(odd).orElseThrow().soundness());
    }

    // ---- cutting ---------------------------------------------------------------------------------------------------------

    @Test
    void aLimbIsCutOffJustOutOfTheBark() {
        final Timber log = felled(Direction.NORTH);
        for (final int n : log.limbs()) {
            final Timber.Cut cut = log.limb(n).orElseThrow();
            assertEquals(3, cut.radius());
            final double out = cut.at().subtract(0, LIMB_UP + 0.5, 0).length();
            assertTrue(out > 6 / 16.0 && out < 8 / 16.0, "limb " + n + " is cut " + out + " from the middle");
        }
        assertEquals(Optional.empty(), log.limb(0));
        assertEquals(Optional.empty(), log.limb(4));
    }

    /** Cut in two, both pieces lie where the whole lay, and hold all its wood. */
    @Test
    void theTwoPiecesLieWhereTheLogLay() {
        for (final Direction toward : Direction.Plane.HORIZONTAL) for (int up = 1; up < TALL; up++) {
            final Timber log = trimmed(toward);
            final Timber butt = log.below(up);
            final Timber top = log.above(up);
            assertEquals(up, butt.length());
            assertEquals(TALL - up, top.length());
            assertEquals(log.voxels(b -> true)[0], butt.voxels(b -> true)[0] + top.voxels(b -> true)[0]);
            final List<AABB> lay = log.boxes(TALL);
            final List<AABB> lie = new ArrayList<>(butt.boxes(TALL));
            // the butt's own underside may be higher than the whole log's was
            lie.replaceAll(box -> box.move(0, log.rests() - butt.rests(), 0));
            final Vec3 off = log.offset(up);
            top.boxes(TALL).forEach(box -> lie.add(box.move(off)));
            for (int i = 0; i < TALL; i++) near(lay.get(i), lie.get(i), "cut at " + up + " toward " + toward + ", block " + i);
            assertEquals(0, butt.blocks().get(up - 1).joined(Direction.UP), "the butt still grows on");
            assertTrue(top.blocks().get(0).joined(Direction.DOWN) > 0, "the other piece shows no cut");
        }
    }

    /** Limbed and cut up in any order, every piece chopped by itself, a log gives as much wood as when it is chopped whole, with whatever luck the tool has. */
    @Test
    void howeverItIsCutUpItGivesTheSame() {
        final SplittableRandom random = new SplittableRandom(334);
        for (int i = 0; i < 4000; i++) {
            final int thick = random.nextInt(1, 9);
            final IntUnaryOperator worked = WoodShareTest.worked(random.nextInt(4), 1);
            final int least = random.nextInt(4) == 0 ? WoodShare.LOG : WoodShare.STICK;
            Timber log = Timber.felled(OAK, Direction.NORTH, Soundness.PLAIN, tree(up -> thick), Limbs.of(tree(up -> thick)), new BitSet());
            final int whole = gives(log.wood(), worked, least);
            int given = 0;
            final List<Integer> limbs = new ArrayList<>(log.limbs());
            while (!limbs.isEmpty()) {
                final int limb = limbs.remove(random.nextInt(limbs.size()));
                given += gives(log.off(limb), worked, least);
                log = kept(log.without(limb));
            }
            final List<Timber> pieces = new ArrayList<>(List.of(log));
            for (int cuts = random.nextInt(12); cuts > 0; cuts--) {
                final Timber piece = pieces.remove(random.nextInt(pieces.size()));
                if (piece.length() < 2) {
                    pieces.add(piece);
                    continue;
                }
                final int up = random.nextInt(1, piece.length());
                pieces.add(kept(piece.below(up)));
                pieces.add(kept(piece.above(up)));
            }
            for (final Timber piece : pieces) given += gives(piece.wood(), worked, least);
            assertEquals(whole, given, "a stem of radius " + thick + " in " + pieces.size() + " pieces");
        }
    }

    /** Saved and read back. */
    private static Timber kept(final Timber log) {
        return Timber.read(log.write()).orElseThrow();
    }

    /** What Dynamic Trees gives for a piece, in the smallest things it gives. */
    private static int gives(final WoodShare.Piece piece, final IntUnaryOperator worked, final int least) {
        return Arrays.stream(piece.asked(worked, least)).map(v -> worked.applyAsInt(v) / least).sum();
    }

    @Test
    void theStemIsCutAcrossByItsThickerSide() {
        final Timber log = trimmed(Direction.NORTH);
        assertEquals(8, log.across(4).orElseThrow().radius());
        assertEquals(6, log.across(5).orElseThrow().radius());
        assertEquals(Optional.empty(), log.across(0));
        assertEquals(Optional.empty(), log.across(TALL));
        assertEquals(80, log.across(4).orElseThrow().ticks());
        assertEquals(10, new Timber.Cut(Vec3.ZERO, Direction.UP, 1).ticks());
    }

    @Test
    void whatCannotBeCutIsRefused() {
        final Timber log = trimmed(Direction.NORTH);
        assertThrows(IllegalArgumentException.class, () -> log.below(0));
        assertThrows(IllegalArgumentException.class, () -> log.above(TALL));
        assertThrows(IllegalArgumentException.class, () -> felled(Direction.NORTH).below(2), "it still has its limbs");
        assertThrows(IllegalArgumentException.class, () -> log.without(0));
        final List<Timber.Block> wood = tree(TimberTest::thick);
        assertThrows(IllegalArgumentException.class, () -> Timber.felled(OAK, Direction.UP, Soundness.PLAIN, wood, Limbs.of(wood), new BitSet()));
    }

    // ---- kept and sent ---------------------------------------------------------------------------------------------------

    @Test
    void itIsReadBackAsItWasWritten() {
        final Timber log = felled(Direction.WEST);
        final Timber back = Timber.read(log.write()).orElseThrow();
        assertEquals(log.blocks(), back.blocks());
        assertEquals(log.species(), back.species());
        assertEquals(log.toward(), back.toward());
        near(log.whole(), back.whole(), "all of it");
    }

    @Test
    void whatIsNoLogIsNotRead() {
        assertEquals(Optional.empty(), Timber.read(new CompoundTag()));
        final CompoundTag up = felled(Direction.WEST).write();
        up.putString("toward", "up");
        assertEquals(Optional.empty(), Timber.read(up));
        final CompoundTag torn = felled(Direction.WEST).write();
        torn.putIntArray("wood", Arrays.copyOf(torn.getIntArray("wood"), 4));
        assertEquals(Optional.empty(), Timber.read(torn));
    }

    // ---- what a hand means -----------------------------------------------------------------------------------------------

    @Test
    void theLimbNearestToThePointIsMeant() {
        final Timber log = felled(Direction.NORTH);
        final List<Vec3> feet = log.limbs().stream().map(n -> log.lying(log.limb(n).orElseThrow().at())).toList();
        for (int n = 1; n <= 3; n++) assertEquals(n, Cuts.LIMBS.meant(log, feet.get(n - 1), 0));
        // half way between two, a little nearer to the second: the one being cut stays it
        final Vec3 between = feet.get(0).lerp(feet.get(1), 0.52);
        assertEquals(2, Cuts.LIMBS.meant(log, between, 0));
        assertEquals(1, Cuts.LIMBS.meant(log, between, 1));
        assertEquals(2, Cuts.LIMBS.meant(log, feet.get(1), 1), "clearly at another it is that one");
        assertEquals(0, Cuts.LIMBS.meant(trimmed(Direction.NORTH), feet.get(0), 0));
    }

    /** Whoever looks at a limb with the stem behind it means the limb, and one behind the stem is not seen for what is before it. */
    @Test
    void whatIsSeenIsTheFirstLimbOnTheWay() {
        for (final Direction toward : Direction.Plane.HORIZONTAL) {
            final Timber log = felled(toward);
            for (final int limb : log.limbs()) {
                final Timber.Cut cut = log.limb(limb).orElseThrow();
                final Vec3 foot = log.lying(cut.at());
                final Vec3 eye = foot.relative(log.lying(cut.grows()), 3);
                for (final int other : log.limbs()) {
                    final Vec3 seen = Cuts.LIMBS.seen(log, eye, log.lying(log.limb(other).orElseThrow().at()));
                    if (other == limb || log.lying(cut.grows()).getOpposite() == log.lying(log.limb(other).orElseThrow().grows())) {
                        assertEquals(limb, Cuts.LIMBS.meant(log, seen, 0), "felled " + toward + ", over limb " + limb + " to " + other);
                    }
                }
                final Vec3 far = new Vec3(0, 1, 0).relative(toward, 1);
                near(far, Cuts.LIMBS.seen(log, far.add(0, 2, 0), far), "a stem with nothing before it");
                near(foot, Cuts.LENGTHS.seen(log, eye, foot), "limbs do not matter to one who cuts lengths");
            }
        }
        // the look of the row "limbed": over the limb that stands up at the foot of one at the side
        final Timber log = felled(Direction.NORTH);
        final int up = log.limbs().stream().filter(n -> Math.abs(log.lying(log.limb(n).orElseThrow().at()).x) < 0.1).findFirst().orElseThrow();
        for (final int side : log.limbs()) {
            if (side == up) continue;
            final Vec3 foot = log.lying(log.limb(side).orElseThrow().at());
            assertEquals(up, Cuts.LIMBS.meant(log, Cuts.LIMBS.seen(log, foot.add(-4 * foot.x, 2.4, 0), foot), 0));
            assertEquals(side, Cuts.LIMBS.meant(log, foot, 0));
            // with the first side's limb off as well
            final Timber less = log.without(log.limbs().stream().filter(n -> n != up && n != side).findFirst().orElseThrow());
            assertEquals(up, Cuts.LIMBS.meant(less, Cuts.LIMBS.seen(less, foot.add(-4 * foot.x, 2.4, 0), foot), 0));
        }
    }

    @Test
    void aLengthIsWholeBlocks() {
        final Timber log = trimmed(Direction.WEST);
        assertEquals(3, Cuts.LENGTHS.meant(log, new Vec3(-2.6, 1, 0.4), 0));
        assertEquals(1, Cuts.LENGTHS.meant(log, new Vec3(0.2, 1, 0), 0), "never nothing off the butt");
        assertEquals(TALL - 1, Cuts.LENGTHS.meant(log, new Vec3(-20, 1, 0), 0), "nor off the top");
        assertEquals(0, Cuts.LENGTHS.meant(log.below(1), new Vec3(-0.5, 1, 0), 0), "one block is a length already");
    }

    @Test
    void limbsComeOffBeforeItIsCutIntoLengths() {
        assertEquals(Optional.of(Cuts.LIMBS), Cuts.next(felled(Direction.NORTH)));
        assertEquals(Optional.empty(), Cuts.LENGTHS.cut(felled(Direction.NORTH), 3));
        assertEquals(Optional.of(Cuts.LENGTHS), Cuts.next(trimmed(Direction.NORTH)));
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7), Cuts.LENGTHS.places(trimmed(Direction.NORTH)));
        assertEquals(Optional.empty(), Cuts.next(trimmed(Direction.NORTH).below(1)));
    }

    // ---- splitting -------------------------------------------------------------------------------------------------------

    /** A trimmed stem whose blocks are this thick from the butt up. */
    private static Timber stem(final Direction toward, final int... radii) {
        final List<Timber.Block> wood = new ArrayList<>();
        for (int up = 0; up < radii.length; up++) {
            final int[] joins = new int[6];
            if (up > 0) joins[Direction.DOWN.get3DDataValue()] = Math.min(radii[up], radii[up - 1]);
            if (up + 1 < radii.length) joins[Direction.UP.get3DDataValue()] = Math.min(radii[up], radii[up + 1]);
            wood.add(Timber.Block.grown(new BlockPos(0, up, 0), radii[up], joins, 0));
        }
        return Timber.felled(OAK, toward, Soundness.PLAIN, wood, Limbs.of(wood), new BitSet());
    }

    /** What a length gives beside the pieces it is split into. */
    private static int left(final Timber length, final Timber.Riven riven, final IntUnaryOperator worked, final int least) {
        return Arrays.stream(length.wood().asked(worked, least, riven.paid())).map(v -> worked.applyAsInt(v) / least).sum();
    }

    /** One piece for each 4 pixels of radius in every whole 2 blocks, by the thinnest of them; the wood that is not in a piece is left. */
    @Test
    void aStemIsSplitByItsThickness() {
        for (final int[] radii : new int[][] {{8, 8}, {3, 3}, {4, 4}, {11, 9, 9}, {24, 23, 16, 7, 5}, {8, 8, 3, 3}, {8}}) {
            final Timber stem = stem(Direction.NORTH, radii);
            int pieces = 0;
            int left = Arrays.stream(radii).map(r -> r * r * 64).sum();
            for (int up = 0; up + 2 <= radii.length; up += 2) {
                final int here = Math.min(radii[up], radii[up + 1]) / 4;
                pieces += here;
                left -= here * 2 * WoodShare.voxels(4);
            }
            final Timber.Riven riven = stem.riven(2, 4, v -> v, WoodShare.STICK);
            assertEquals(pieces, riven.pieces(), Arrays.toString(radii));
            assertEquals(left / WoodShare.STICK, left(stem, riven, v -> v, WoodShare.STICK), Arrays.toString(radii));
        }
    }

    /**
     * Cut up at random with one tool, lucky or not, some lengths split and the others chopped, on servers that give more or less
     * for wood: where wood gives sticks it all comes to what the whole log gives there, and where it gives whole logs only, or a
     * piece is no whole number of sticks, never to more.
     */
    @Test
    void splittingMakesNoWood() {
        final SplittableRandom random = new SplittableRandom(349);
        int split = 0;
        for (int i = 0; i < 60_000; i++) {
            final int least = random.nextBoolean() ? WoodShare.LOG : WoodShare.STICK;
            final int radius = i % 4 == 0 ? random.nextInt(1, 9) : 4;
            final int along = i % 4 == 0 ? random.nextInt(2, 5) : 2;
            final int piece = along * WoodShare.voxels(radius);
            final double gives = new double[] {1, 1, 0.5, 0.25, 2, 0.37, 0}[random.nextInt(7)];
            final double luck = 1 + 0.25 * random.nextInt(4);
            final IntUnaryOperator worked = v -> (int) ((int) (v * luck) * gives);
            final Timber log = stem(Direction.NORTH, random.ints(random.nextInt(2, 17), 1, 17).toArray());
            final List<Timber> lengths = new ArrayList<>(List.of(log));
            for (int cuts = random.nextInt(5); cuts > 0; cuts--) {
                final Timber length = lengths.remove(random.nextInt(lengths.size()));
                if (length.length() < 2) {
                    lengths.add(length);
                    continue;
                }
                final int up = random.nextInt(1, length.length());
                lengths.add(kept(length.below(up)));
                lengths.add(kept(length.above(up)));
            }
            int given = 0;
            for (final Timber length : lengths) {
                final Timber.Riven riven = random.nextBoolean() ? length.riven(along, radius, worked, least) : new Timber.Riven(0, new int[0]);
                split += riven.pieces();
                given += riven.pieces() * piece + left(length, riven, worked, least) * least;
            }
            final int whole = gives(log.wood(), worked, least) * least;
            final String what = gives + " for wood, luck " + luck + ", pieces of " + along + " by " + radius;
            if (least == WoodShare.STICK && piece % least == 0) assertEquals(whole, given, what);
            else assertTrue(given <= whole, given + " of " + whole + ", " + what);
        }
        assertTrue(split > 30_000, "only " + split + " pieces");
    }

    /** What a tool's luck and a server's setting bring is wood beside the pieces, and what a server gives less for wood is less of either. */
    @Test
    void aSplitGivesWhatChoppingGives() {
        final Timber stem = stem(Direction.NORTH, 8, 8, 8, 8, 8, 8, 8, 8);
        final double[] gives = {0.25, 0.5, 1, 1.75, 2};
        final int[] pieces = {4, 8, 8, 8, 8};
        final int[] sticks = {0, 0, 32, 80, 96};
        for (int i = 0; i < gives.length; i++) {
            final double much = gives[i];
            final IntUnaryOperator worked = v -> (int) (v * much);
            final Timber.Riven riven = stem.riven(2, 4, worked, WoodShare.STICK);
            assertEquals(pieces[i], riven.pieces(), much + " for wood");
            assertEquals(sticks[i], left(stem, riven, worked, WoodShare.STICK), much + " for wood");
        }
    }

    /** Wood that gives whole logs only: with luck the one log here is of the butt's length, without it of the other's. It is given once. */
    @Test
    void aLogIsNotOfTwoLengths() {
        final IntUnaryOperator lucky = v -> (int) (v * 1.25);
        final Timber log = stem(Direction.NORTH, 6, 5, 4, 4);
        int given = 0;
        for (final Timber length : List.of(kept(log.below(2)), kept(log.above(2)))) {
            final Timber.Riven riven = length.riven(2, 4, lucky, WoodShare.LOG);
            given += riven.pieces() * 2 * WoodShare.voxels(4) + left(length, riven, lucky, WoodShare.LOG) * WoodShare.LOG;
        }
        assertTrue(given <= gives(log.wood(), lucky, WoodShare.LOG) * WoodShare.LOG, given + " given");
    }

    /** A whole log of wood that gives no sticks is split into as many pieces as any other. */
    @Test
    void woodWithoutSticksIsSplitToo() {
        for (final int thick : new int[] {8, 12, 16}) {
            final Timber.Riven riven = stem(Direction.NORTH, thick, thick, thick, thick).riven(2, 4, v -> v, WoodShare.LOG);
            assertEquals(thick / 4 * 2, riven.pieces());
        }
        assertEquals(0, stem(Direction.NORTH, 4, 4).riven(2, 4, v -> v, WoodShare.LOG).pieces(), "half a log");
    }

    /** The grain runs up the end of the butt and along the top of the stem, one line for wood of one thickness and a step where it grows thinner. */
    @Test
    void theGrainRunsAlongTheTop() {
        for (final Direction toward : Direction.Plane.HORIZONTAL) {
            final Timber stem = stem(toward, 8, 8, 8, 4);
            final Vec3 out = Vec3.atLowerCornerOf(toward.getNormal());
            assertEquals(List.of(Vec3.ZERO, new Vec3(0, 1, 0), new Vec3(0, 1, 0), out.scale(3).add(0, 1, 0), out.scale(3).add(0, 0.75, 0), out.scale(4).add(0, 0.75, 0)), stem.grain(1).stream().map(p -> p.at().add(0, 0, 0)).toList());
            assertEquals(out.scale(2).add(0, 1, 0), stem.grain(0.5).getLast().at());
            assertEquals(2, stem.grain(0).size());
        }
    }

    // ---- laid another way ------------------------------------------------------------------------------------------------

    /** Turned it is the same log with the same side down: every block of it lies where it did, seen from its butt along its stem. */
    @Test
    void turnedItIsTheSameLogAnotherWay() {
        for (final Direction from : Direction.Plane.HORIZONTAL) {
            final Timber log = trimmed(from);
            final Timber limbed = felled(from);
            assertEquals(log.write(), log.turned(from).write());
            for (final Direction way : Direction.Plane.HORIZONTAL) {
                final Timber turned = log.turned(way);
                assertEquals(way, turned.toward());
                assertEquals(log.length(), turned.length());
                assertEquals(log.rests(), turned.rests(), NEAR);
                assertEquals(Arrays.stream(log.voxels(b -> true)).sum(), Arrays.stream(turned.voxels(b -> true)).sum());
                assertEquals(log.write(), turned.turned(from).write(), "turned back it is as it was");
                // as if it had fallen that way: its stem has no side of its own
                final List<AABB> want = trimmed(way).boxes(4);
                for (int i = 0; i < 4; i++) near(want.get(i), turned.boxes(4).get(i), "box " + i + " from " + from + " to " + way);
                assertEquals(limbed.rests(), limbed.turned(way).rests(), NEAR, "with limbs the same side is down");
                assertEquals(limbed.write(), limbed.turned(way).turned(from).write());
            }
        }
        assertThrows(IllegalArgumentException.class, () -> trimmed(Direction.NORTH).turned(Direction.UP));
    }
}
