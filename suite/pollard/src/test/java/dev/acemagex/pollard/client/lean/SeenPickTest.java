package dev.acemagex.pollard.client.lean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.pollard.rules.Askew;
import dev.acemagex.pollard.rules.Bend;
import dev.acemagex.pollard.rules.Lean;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.loading.LoadingModList;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What is under the crosshair is what is drawn there. The trees are of the game's own logs and leaves, bent by the rules that bend the drawing. */
class SeenPickTest {

    private static final double REACH = 4.5;
    private static final double NEAR = 1e-6;
    private static final int GROUND = 64;
    private static final BlockPos FOOT = new BlockPos(0, GROUND, 0);
    /** As hard as a tree leans, to the east. */
    private static final Bend EAST = Bend.of(new Lean(Lean.MOST, 1, 0), 8);

    private static BlockState wood;
    private static BlockState leaves;
    private static BlockState stone;
    private static BlockState vine;
    /** Stands for the bark of a trunk thicker than a block, whose middle is a block of {@link #middle}. */
    private static BlockState bark;
    private static BlockState middle;

    @BeforeAll
    static void theGamesRegistries() {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        wood = Blocks.OAK_LOG.defaultBlockState();
        leaves = Blocks.OAK_LEAVES.defaultBlockState();
        stone = Blocks.STONE.defaultBlockState();
        vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.SOUTH, true);
        bark = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        middle = Blocks.SPRUCE_LOG.defaultBlockState();
    }

    /** Blocks, and the bend of the tree some of them are of. */
    private static final class World implements BlockGetter, SeenPick.Trees {

        private final Map<BlockPos, BlockState> blocks = new HashMap<>();
        private final Map<BlockPos, Bend> bends = new HashMap<>();
        private boolean leaning = true;
        private double thick;

        private World put(final BlockPos at, final BlockState state) {
            blocks.put(at, state);
            return this;
        }

        private World tree(final BlockPos foot, final int high, final Bend bend) {
            for (int up = 0; up < high; up++) part(foot.above(up), wood, bend);
            return this;
        }

        private World part(final BlockPos at, final BlockState state, final Bend bend) {
            bends.put(at, bend);
            return put(at, state);
        }

        @Override
        public BlockEntity getBlockEntity(final BlockPos at) {
            return null;
        }

        @Override
        public BlockState getBlockState(final BlockPos at) {
            return blocks.getOrDefault(at, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(final BlockPos at) {
            return getBlockState(at).getFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }

        @Override
        public boolean strays(final BlockState state) {
            return solid(state) || state == leaves || state == vine;
        }

        @Override
        public boolean solid(final BlockState state) {
            return state == wood || state == bark || state == middle;
        }

        @Override
        public Optional<Askew> seen(final BlockState state, final BlockGetter level, final BlockPos at) {
            if (!leaning) return Optional.empty();
            final double up = at.getY() - GROUND;
            return Optional.ofNullable(bends.get(at)).map(bend -> solid(state) ? bend.wood(up) : bend.whole(up + 0.5));
        }

        private ClipContext ray(final Vec3 eye, final Vec3 to) {
            return ray(eye, to, ClipContext.Block.OUTLINE);
        }

        private ClipContext ray(final Vec3 eye, final Vec3 to, final ClipContext.Block by) {
            return new ClipContext(eye, to, by, ClipContext.Fluid.NONE, CollisionContext.empty()) {
                @Override
                public VoxelShape getBlockShape(final BlockState state, final BlockGetter level, final BlockPos at) {
                    if (state != bark && state != middle) return super.getBlockShape(state, level, at);
                    // each piece of the bark has the shape of the whole trunk
                    return Shapes.create(0.5 - thick, 0, 0.5 - thick, 0.5 + thick, 1, 0.5 + thick).move(FOOT.getX() - at.getX(), 0, FOOT.getZ() - at.getZ());
                }
            };
        }

        /** What is under the crosshair of an eye here that looks at that place, before and after the hand's reach is asked. */
        private HitResult seen(final Vec3 eye, final Vec3 toward) {
            final ClipContext ray = ray(eye, eye.add(toward.subtract(eye).normalize().scale(REACH)));
            return SeenPick.of(this, ray, clip(ray), this);
        }

        /** What is struck where a creature was found that far along. */
        private HitResult creature(final Vec3 eye, final Vec3 toward, final HitResult found) {
            return SeenPick.creature(found, seen(eye, toward), this, ray(eye, found.getLocation(), ClipContext.Block.COLLIDER), this, REACH);
        }

        private BlockHitResult look(final Vec3 eye, final Vec3 toward) {
            return (BlockHitResult) SeenPick.stands(seen(eye, toward), eye, REACH);
        }
    }

    private static Vec3 middle(final BlockPos at) {
        return Vec3.atCenterOf(at);
    }

    private static void is(final BlockPos at, final Direction face, final BlockHitResult hit) {
        assertEquals(HitResult.Type.BLOCK, hit.getType());
        assertEquals(at, hit.getBlockPos());
        assertEquals(face, hit.getDirection());
        // what the server asks of a click
        final Vec3 from = hit.getLocation().subtract(middle(at));
        for (final double way : new double[] {from.x, from.y, from.z}) assertTrue(Math.abs(way) <= 0.5 + NEAR, "the place lies outside the block: " + from);
    }

    // ---- a leaning trunk ----

    /** Eight blocks up the trunk is drawn 0.8 of a block to the east: its middle is before the next block's place. */
    @Test
    void theWoodThatIsSeenIsPickedThoughItIsBeforeAnotherBlocksPlace() {
        final World world = new World().tree(FOOT, 12, EAST);
        final BlockPos at = FOOT.above(8);
        final Vec3 seen = middle(at).add(EAST.at(8.5));
        assertEquals(1, (int) Math.floor(seen.x), "this looks at the trunk's own place");
        final Vec3 eye = seen.add(0, 0, -3);
        assertEquals(HitResult.Type.MISS, world.clip(world.ray(eye, eye.add(0, 0, REACH))).getType(), "the game finds it by itself");
        final BlockHitResult hit = world.look(eye, seen);
        is(at, Direction.NORTH, hit);
        assertEquals(0, hit.getLocation().distanceTo(new Vec3(0.5, at.getY() + 0.5, 0)), 0.01);
        // the game tells what is nearer by the place that is seen
        assertEquals(0, world.seen(eye, seen).getLocation().distanceTo(new Vec3(seen.x, seen.y, 0)), 0.01);
    }

    @Test
    void whereTheTrunkStandsAndNothingIsSeenNothingIsPicked() {
        final World world = new World().tree(FOOT, 12, EAST);
        final Vec3 left = new Vec3(0.3, GROUND + 8.5, 0.5);
        final Vec3 eye = left.add(0, 0, -3);
        assertEquals(FOOT.above(8), world.clip(world.ray(eye, eye.add(0, 0, REACH))).getBlockPos(), "the game would not have picked it either");
        assertEquals(HitResult.Type.MISS, world.look(eye, left).getType());
        // what is seen there is what is behind it
        world.put(FOOT.offset(0, 8, 1), stone);
        is(FOOT.offset(0, 8, 1), Direction.NORTH, world.look(eye, left));
    }

    @Test
    void whatIsNearerIsPicked() {
        final World world = new World().tree(FOOT, 12, EAST);
        final BlockPos at = FOOT.above(8);
        final Vec3 seen = middle(at).add(EAST.at(8.5));
        // seen from the east, a block at the trunk's side stands within the wood that is seen
        final BlockPos beside = at.east();
        world.put(beside, stone);
        is(beside, Direction.EAST, world.look(seen.add(3, 0, 0), seen));
        is(beside, Direction.NORTH, world.look(new Vec3(1.9, seen.y, -3), new Vec3(1.9, seen.y, 0)));
        world.put(beside, Blocks.AIR.defaultBlockState());
        // and one behind it, or in the next place on the way, is hidden by it
        world.put(at.west(), stone);
        is(at, Direction.EAST, world.look(seen.add(3, 0, 0), seen));
        world.put(at.offset(1, 0, -1), stone);
        is(at.offset(1, 0, -1), Direction.NORTH, world.look(seen.add(0, 0, -3), seen));
    }

    /** A hand reaches no farther than before: neither the place that is seen nor the block may be out of it. */
    @Test
    void aHandReachesNoFartherThanItDid() {
        final World world = new World().tree(FOOT, 12, EAST);
        final double y = GROUND + 8.5;
        final double side = 1 + EAST.out(8.5);
        final BlockPos at = FOOT.above(8);
        // from the east the wood is seen nearer than it stands
        assertTrue(side + REACH - 0.1 - 1 > REACH);
        final Vec3 eye = new Vec3(side + REACH - 0.1, y, 0.5);
        assertInstanceOf(SeenPick.Hit.class, world.seen(eye, middle(at)));
        final BlockHitResult far = world.look(eye, middle(at));
        assertEquals(HitResult.Type.MISS, far.getType());
        is(at, Direction.EAST, world.look(new Vec3(1 + REACH - 0.01, y, 0.5), middle(at)));
        // from the west it is seen farther off, though the block is near enough
        final Vec3 west = new Vec3(EAST.out(8.5) - REACH - 0.1, y, 0.5);
        assertTrue(-west.x < REACH);
        assertEquals(HitResult.Type.MISS, world.look(west, middle(at)).getType());
        is(at, Direction.WEST, world.look(west.add(0.2, 0, 0), middle(at)));
    }

    /** The game looks for creatures up to the first thing, but with Cut Through it looks on, past wood that leans off its place. */
    @Test
    void aCreatureBehindTheWoodThatIsSeenIsNotStruck() {
        final World world = new World().tree(FOOT, 12, EAST);
        final BlockPos at = FOOT.above(8);
        final Vec3 seen = middle(at).add(EAST.at(8.5));
        final Vec3 eye = seen.add(0, 0, -2.5);
        final HitResult behind = new EntityHitResult(null, seen.add(0, 0, 0.7));
        final HitResult before = new EntityHitResult(null, seen.add(0, 0, -0.8));
        is(at, Direction.NORTH, (BlockHitResult) world.creature(eye, seen, behind));
        assertSame(before, world.creature(eye, seen, before));
        // a vine on the wood, which one can walk through: it is what is looked at, and the wood behind it hides the creature still
        world.part(at.north(), vine, EAST);
        is(at.north(), Direction.NORTH, (BlockHitResult) world.creature(eye, seen, behind));
        assertSame(before, world.creature(eye, seen, before));
        // and so with what is of no tree
        final BlockPos web = BlockPos.containing(seen.add(0, 0, -1));
        world.put(web, Blocks.COBWEB.defaultBlockState());
        is(web, Direction.NORTH, (BlockHitResult) world.creature(eye, seen, behind));
        // where the trunk stands and is not seen, it hides nothing
        final Vec3 left = new Vec3(0.3, seen.y, 0.5);
        final HitResult there = new EntityHitResult(null, left.add(0, 0, 0.7));
        assertSame(there, world.creature(left.add(0, 0, -2.5), left, there));
    }

    /** The place that is seen may be farther off than the one the server hears of; a hand must reach both. */
    @Test
    void whatIsSeenOutOfReachIsNotPicked() {
        final World world = new World().tree(FOOT, 12, EAST);
        final Vec3 seen = middle(FOOT.above(8)).add(EAST.at(8.5));
        final Vec3 eye = seen.add(-3.4, 0, 0);
        final HitResult hit = world.seen(eye, seen);
        is(FOOT.above(8), Direction.WEST, (BlockHitResult) SeenPick.stands(hit, eye, 3));
        assertEquals(HitResult.Type.MISS, SeenPick.stands(hit, eye, 2.5).getType());
    }

    // ---- an eye inside of what is seen ----

    /** On a ladder on the side a trunk leans to, one's head is in wood that is seen only: there the trunk is found where it stands. */
    @Test
    void withinTheWoodThatIsSeenTheBlocksGoAsTheyStand() {
        final World world = new World().tree(FOOT, 12, EAST);
        final Vec3 eye = new Vec3(1.4, GROUND + 8.5, 0.5);
        is(FOOT.above(9), Direction.EAST, world.look(eye, new Vec3(0.9, GROUND + 9.4, 0.5)));
    }

    @Test
    void leavesThatOnlySeemToBeRoundTheHeadAreSeenThrough() {
        final BlockPos at = FOOT.offset(3, 8, 0);
        final World world = new World().part(at, leaves, EAST).part(at.north(2), leaves, EAST);
        final Vec3 eye = new Vec3(4.4, GROUND + 8.5, 0.5);
        is(at.north(2), Direction.SOUTH, world.look(eye, eye.add(0, 0, -1)));
        // and those that stand there are picked, as in the game
        final Vec3 both = new Vec3(3.9, GROUND + 8.5, 0.5);
        final BlockHitResult inside = world.look(both, both.add(0, 0, -1));
        assertEquals(at, inside.getBlockPos());
        assertTrue(inside.isInside());
    }

    // ---- a trunk thicker than a block ----

    /** All nine blocks of it have the shape of the whole trunk; the server refuses a place more than a block from the middle of the one that is named. */
    @Test
    void ofAThickTrunkTheBlockThatHoldsThePlaceIsPicked() {
        // the sides of the thickest lie on the edges of its blocks
        for (final int thick : new int[] {12, 24}) {
            final double half = thick / 16.0;
            final World world = new World();
            world.thick = half;
            final Bend bend = Bend.of(new Lean(Lean.MOST, 0.8, 0.6), thick);
            for (int up = 0; up < 10; up++) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) world.part(FOOT.offset(x, up, z), x == 0 && z == 0 ? middle : bark, bend);
                }
            }
            final Vec3 by = bend.at(6.5);
            for (double x = 0.53 - half; x < 0.5 + half; x += 0.1) {
                final Vec3 seen = new Vec3(x, GROUND + 6.5, 0.5 - half).add(by);
                is(new BlockPos((int) Math.floor(x), GROUND + 6, -1), Direction.NORTH, world.look(seen.add(1.5, 0.6, -2), seen));
                final Vec3 other = new Vec3(0.5 + half, GROUND + 6.5, x).add(by);
                is(new BlockPos(1, GROUND + 6, (int) Math.floor(x)), Direction.EAST, world.look(other.add(2, 0.6, -1.5), other));
            }
        }
    }

    // ---- against the game's own pick, and against looking at every block ----

    /** A few trees near each other with leaves on them, and stones among them. */
    private static World wood(final Random random) {
        final World world = new World();
        for (int i = 0; i < 40; i++) world.put(new BlockPos(random.nextInt(9) - 4, GROUND + random.nextInt(14), random.nextInt(9) - 4), stone);
        for (int i = 0; i < 4; i++) {
            final BlockPos foot = new BlockPos(random.nextInt(7) - 3, GROUND, random.nextInt(7) - 3);
            final double way = random.nextDouble() * 2 * Math.PI;
            final Bend bend = Bend.of(new Lean(Lean.MOST * random.nextDouble(), Math.sin(way), -Math.cos(way)), 8);
            world.tree(foot, 14, bend);
            for (int j = 0; j < 30; j++) world.part(foot.offset(random.nextInt(5) - 2, 7 + random.nextInt(7), random.nextInt(5) - 2), leaves, bend);
        }
        return world;
    }

    private static Vec3 somewhere(final Random random) {
        return new Vec3(random.nextDouble() * 10 - 5, GROUND + random.nextDouble() * 14, random.nextDouble() * 10 - 5);
    }

    /** With the trees upright, as with {@code leaning_trees = false}, the hit is the game's to the last. */
    @Test
    void uprightTreesArePickedAsTheGamePicksThem() {
        final Random random = new Random(7);
        int trees = 0;
        for (int i = 0; i < 40; i++) {
            final World world = wood(random);
            world.leaning = false;
            for (int j = 0; j < 200; j++) {
                final Vec3 eye = somewhere(random);
                final Vec3 to = somewhere(random);
                final ClipContext ray = world.ray(eye, eye.add(to.subtract(eye).normalize().scale(REACH)));
                final BlockHitResult own = world.clip(ray);
                final BlockHitResult hit = world.look(eye, to);
                assertEquals(own.getType(), hit.getType());
                if (own.getType() == HitResult.Type.MISS) continue;
                assertEquals(own.getBlockPos(), hit.getBlockPos());
                assertEquals(own.getDirection(), hit.getDirection());
                assertEquals(own.isInside(), hit.isInside());
                assertTrue(own.getLocation().distanceTo(hit.getLocation()) < NEAR);
                if (world.strays(world.getBlockState(own.getBlockPos()))) trees++;
            }
        }
        assertTrue(trees > 2000, "only " + trees + " looks met a tree");
    }

    /** Going along the ray finds what asking every block there is finds. */
    @Test
    void nothingNearerIsPassedBy() {
        final Random random = new Random(11);
        int strayed = 0;
        for (int i = 0; i < 40; i++) {
            final World world = wood(random);
            for (int j = 0; j < 200; j++) {
                final Vec3 eye = somewhere(random);
                final ClipContext ray = world.ray(eye, eye.add(somewhere(random).subtract(eye).normalize().scale(REACH)));
                BlockPos nearest = null;
                double share = 1;
                boolean within = false;
                for (final Map.Entry<BlockPos, BlockState> block : world.blocks.entrySet()) {
                    final BlockPos at = block.getKey();
                    final Askew by = world.seen(block.getValue(), world, at).orElse(new Askew(Vec3.ZERO, Vec3.ZERO));
                    final Vec3 from = by.stands(ray.getFrom(), at);
                    final BlockHitResult hit = Shapes.block().clip(from, by.stands(ray.getTo(), at), at);
                    if (hit != null && hit.isInside()) within = true;
                    if (hit == null || hit.getLocation().distanceTo(from) / by.stands(ray.getTo(), at).distanceTo(from) >= share) continue;
                    share = hit.getLocation().distanceTo(from) / by.stands(ray.getTo(), at).distanceTo(from);
                    nearest = at;
                }
                if (within) continue;
                final BlockHitResult hit = (BlockHitResult) SeenPick.of(world, ray, world.clip(ray), world);
                if (nearest == null) {
                    assertEquals(HitResult.Type.MISS, hit.getType());
                    continue;
                }
                // two trees may show leaves in one place: then either is right
                assertTrue(hit.getLocation().distanceTo(eye.add(ray.getTo().subtract(eye).scale(share))) < NEAR);
                if (hit.getBlockPos().equals(nearest) && !world.clip(ray).getBlockPos().equals(nearest)) strayed++;
            }
        }
        assertTrue(strayed > 500, "only " + strayed + " looks met a tree elsewhere than it stands");
    }

    // ---- the drawing, the pick and the outline ----

    private static BakedQuad side(final float[][] corners) {
        final int[] all = new int[32];
        for (int c = 0; c < 4; c++) {
            for (int i = 0; i < 3; i++) all[c * 8 + i] = Float.floatToRawIntBits(corners[c][i]);
        }
        return new BakedQuad(all, -1, Direction.NORTH, null, true, true);
    }

    private static Vec3 corner(final BakedQuad face, final int c) {
        final int[] all = face.getVertices();
        return new Vec3(Float.intBitsToFloat(all[c * 8]), Float.intBitsToFloat(all[c * 8 + 1]), Float.intBitsToFloat(all[c * 8 + 2]));
    }

    /** One face of a trunk, moved as the drawing moves it: looked at, it is picked; and the outline goes round it. */
    @Test
    void whatIsDrawnIsPickedAndOutlined() {
        final float[][] upright = {{0, 1, 0}, {0, 0, 0}, {1, 0, 0}, {1, 1, 0}};
        final Bend bend = Bend.of(new Lean(Lean.MOST, 0.6, -0.8), 8);
        final World world = new World().tree(FOOT, 30, bend);
        for (int up = 0; up < 30; up++) {
            final BlockPos at = FOOT.above(up);
            final Askew by = world.seen(wood, world, at).orElseThrow();
            final BakedQuad face = Shear.moved(side(upright), by::slant);
            final Vec3[] drawn = new Vec3[4];
            for (int c = 0; c < 4; c++) drawn[c] = Vec3.atLowerCornerOf(at).add(by.low()).add(corner(face, c));
            final Vec3 centre = drawn[0].add(drawn[1]).add(drawn[2]).add(drawn[3]).scale(0.25);
            for (int c = 0; c < 4; c++) {
                final Vec3 in = drawn[c].lerp(centre, 0.02);
                is(at, Direction.NORTH, world.look(in.add(0.3, 0.2, -2), in));
                final Vec3 out = drawn[c].lerp(centre, -0.02);
                final BlockHitResult past = world.look(out.add(0, 0, -2), out);
                assertTrue(past.getType() == HitResult.Type.MISS || !past.getBlockPos().equals(at), "picked beside the wood at " + up);
            }

            final Vec3 camera = centre.add(1, 2, -3);
            final PoseStack pose = new PoseStack();
            final Vec3 from = Vec3.atLowerCornerOf(at).subtract(camera);
            SeenBlock.onto(pose, by.about(from.x, from.y, from.z));
            for (int c = 0; c < 4; c++) {
                final Vector3f line = new Vector3f((float) from.x + upright[c][0], (float) from.y + upright[c][1], (float) from.z + upright[c][2]);
                final Vector3f shown = pose.last().pose().transformPosition(line);
                assertEquals(0, new Vec3(shown).add(camera).distanceTo(drawn[c]), 1e-5);
            }
            // the way a line goes, by which the game gives it its breadth
            final Vector3f edge = pose.last().transformNormal(0, 1, 0, new Vector3f());
            assertEquals(0, new Vec3(edge).distanceTo(drawn[0].subtract(drawn[1]).normalize()), 1e-5);
        }
    }

    @Test
    void whatIsNoLookAtATreeStaysTheGamesOwn() {
        final World world = new World().put(FOOT, stone);
        final Vec3 eye = middle(FOOT).add(0, 0, -3);
        final ClipContext ray = world.ray(eye, middle(FOOT));
        final BlockHitResult own = world.clip(ray);
        assertNotNull(own);
        assertSame(own, SeenPick.of(world, ray, own, world));
        assertSame(own, SeenPick.stands(own, eye, 1));
    }

    // ---- what a tooltip names that looks for itself ----

    /** One look of the game's and what Jade makes of it: along its own ray to the place that was hit, at blocks as they stand. */
    private record Told(World world, Vec3 eye, HitResult given, HitResult now, HitResult found, AABB creature) {

        private static Told of(final World world, final Vec3 eye, final Vec3 toward) {
            final HitResult given = world.seen(eye, toward);
            final HitResult now = SeenPick.stands(given, eye, REACH);
            return new Told(world, eye, given, now, world.clip(far(world, eye, now.getLocation())), null);
        }

        private static ClipContext far(final World world, final Vec3 eye, final Vec3 place) {
            return new ClipContext(eye, eye.add(place.subtract(eye).normalize().scale(REACH)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, CollisionContext.empty());
        }

        private Told found(final HitResult other) {
            return new Told(world, eye, given, now, other, null);
        }

        /** Whether a creature that Jade found there is named. */
        private boolean names(final Vec3 middle, final double half) {
            final HitResult hit = new EntityHitResult(null, middle);
            return new Told(world, eye, given, now, hit, AABB.ofSize(middle, 2 * half, 2 * half, 2 * half)).name() == hit;
        }

        private HitResult name() {
            return SeenAgain.name(found, creature, now, given, world, far(world, eye, SeenAgain.place(now, given)), world);
        }
    }

    @Test
    void aTooltipNamesTheSeenWoodAndNotWhatIsOnTheWayToItsOwnPlace() {
        final World world = new World().tree(FOOT, 12, EAST);
        final BlockPos at = FOOT.above(8);
        final Vec3 seen = middle(at).add(EAST.at(8.5));
        final BlockPos beside = at.north();
        world.put(beside, stone);
        final Told told = Told.of(world, seen.add(0, 0, -3), seen);
        assertEquals(beside, ((BlockHitResult) told.found).getBlockPos(), "Jade is right by itself");
        is(at, Direction.NORTH, (BlockHitResult) told.name());
        assertEquals(0, told.name().getLocation().distanceTo(told.now.getLocation()), NEAR);
    }

    @Test
    void aTooltipNamesWhatIsSeenPastTheEmptyPlaceOfATrunk() {
        final World world = new World().tree(FOOT, 12, EAST);
        final Vec3 left = new Vec3(0.3, GROUND + 8.5, 0.5);
        final Vec3 eye = left.add(0, 0, -3);
        final Told sky = Told.of(world, eye, left);
        assertEquals(FOOT.above(8), ((BlockHitResult) sky.found).getBlockPos(), "Jade is right by itself");
        assertEquals(HitResult.Type.MISS, sky.name().getType());
        world.put(FOOT.offset(0, 8, 1), stone);
        is(FOOT.offset(0, 8, 1), Direction.NORTH, (BlockHitResult) Told.of(world, eye, left).name());
    }

    @Test
    void aTooltipThatIsRightStaysAsItIs() {
        final World world = new World().tree(FOOT, 12, EAST);
        final Vec3 seen = middle(FOOT.above(8)).add(EAST.at(8.5));
        final Told wood = Told.of(world, seen.add(0, 0, -3), seen);
        assertEquals(FOOT.above(8), ((BlockHitResult) wood.found).getBlockPos());
        assertSame(wood.found, wood.name());
        // where no tree has a say, whatever was found stays
        final World bare = new World().put(FOOT, stone);
        final Told other = Told.of(bare, middle(FOOT).add(0, 0, -3), middle(FOOT)).found(new BlockHitResult(Vec3.ZERO, Direction.UP, BlockPos.ZERO, false));
        assertSame(other.found, other.name());
        // and the switch off, or the mixins out, leaves nothing to go by
        assertNull(SeenAgain.place(wood.now, null));
    }

    @Test
    void aTooltipNamesTheWaterBeforeTheSeenWood() {
        final World world = new World().tree(FOOT, 12, EAST);
        final BlockPos at = FOOT.above(8);
        final Vec3 seen = middle(at).add(EAST.at(8.5));
        final BlockPos before = at.offset(1, 0, -1);
        world.put(before, Blocks.WATER.defaultBlockState());
        final Told told = Told.of(world, seen.add(0, 0, -3), seen);
        assertEquals(at, ((BlockHitResult) told.now).getBlockPos(), "a hand reaches through water");
        assertEquals(before, ((BlockHitResult) told.name()).getBlockPos());
    }

    @Test
    void aTooltipNamesACreatureOnlyWhereItIsBeforeWhatIsSeen() {
        final World world = new World().tree(FOOT, 12, EAST);
        final Vec3 seen = middle(FOOT.above(8)).add(EAST.at(8.5));
        final Told told = Told.of(world, seen.add(0, 0, -3), seen);
        // on the way to the trunk's own place, and out of the way to the wood that is seen
        final Vec3 aside = new Vec3(0.6, seen.y, -0.3);
        assertFalse(told.names(aside, 0.4));
        assertTrue(told.names(seen.add(0, 0, -1.5), 0.4));
        assertFalse(told.names(seen.add(0, 0, 1), 0.4), "it is behind the wood");
        // Jade takes what is small for larger than it is
        assertTrue(told.names(seen.add(0.3, 0, -1.5), 0.1));
        assertFalse(told.names(seen.add(0.3, 0, -1.5), 0.2));
        // one looks out of its box, as when riding along on something large: Jade takes that at once
        assertTrue(told.names(told.eye, 1));
        // where nothing is seen beside its place, Jade looked the right way
        final Vec3 left = new Vec3(0.3, GROUND + 8.5, 0.5);
        assertTrue(Told.of(world, left.add(0, 0, -3), left).names(aside, 0.4));
    }
}
