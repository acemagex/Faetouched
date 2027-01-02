package dev.acemagex.instinct.world;

import dev.acemagex.instinct.way.Floors;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The land of a level as way-finding reads it: a section of a chunk made into a cube of floors, from what its blocks really are
 * to a body. It loads no chunk: where none is, the land ends. Server thread.
 */
final class Cubes {
    /** What no body may touch. The game's own creatures walk under dripstone, so it is only a thing in the way. */
    private static final Set<PathType> HARM = EnumSet.of(PathType.LAVA, PathType.DAMAGE_FIRE, PathType.DAMAGE_OTHER, PathType.POWDER_SNOW, PathType.STICKY_HONEY);
    private static final int NOTHING = -1;
    private static final int PARTS = -2;
    /** Rock from side to side, as most of the world is: one cube for all of it. */
    static final Floors.Cube ROCK = rock();

    /** What a state of a block is to a body: nothing, one kind from side to side, or some boxes, each with its low and high, its kind and its foot. */
    private record Thing(int whole, int[][] parts) {
        Thing(final int whole) {
            this(whole, new int[0][]);
        }
    }

    private static final Thing AIR = new Thing(NOTHING);
    private static final Thing SOLID = new Thing(Floors.SOLID);
    private static final Thing WATER = new Thing(Floors.WATER);
    private static final Thing STREAM = new Thing(Floors.STREAM);
    private static final Thing FALLS = new Thing(Floors.FALLS);
    private static final Thing HARMS = new Thing(Floors.HARM);
    /** Its shape hangs on where it stands, as bamboo's does: read each time. */
    private static final Thing MOVES = new Thing(NOTHING);

    private final ServerLevel level;
    private final Near near;
    private final Map<BlockState, Thing> things = new Reference2ObjectOpenHashMap<>();
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

    Cubes(final ServerLevel level) {
        this.level = level;
        near = new Near(level);
    }

    /** The cube there, in cubes. */
    Floors.Cube make(final int cx, final int cy, final int cz) {
        final LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
        if (chunk == null) return Floors.Cube.GONE;
        final int i = chunk.getSectionIndexFromSectionY(cy);
        if (i < 0 || i >= chunk.getSectionsCount()) return Floors.Cube.AIR;
        return make(chunk.getSection(i), cx, cy, cz);
    }

    /** The cube of a section that lies there. */
    Floors.Cube make(final LevelChunkSection section, final int cx, final int cy, final int cz) {
        if (section.hasOnlyAir()) return Floors.Cube.AIR;
        if (!section.maybeHas(s -> things.get(s) != SOLID)) return ROCK;
        final Floors.Maker m = new Floors.Maker();
        boolean rock = true; // a section made by the game a moment ago still lists the air it began as
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                BlockState last = null;
                Thing thing = AIR;
                int run = NOTHING;
                int from = 0;
                for (int y = 0; y < 16; y++) {
                    final BlockState state = section.getBlockState(x, y, z);
                    if (state != last) {
                        thing = thing(state, cx << 4 | x, cy << 4 | y, cz << 4 | z);
                        last = state;
                    }
                    if (thing.whole == run && run != PARTS) continue;
                    if (run >= 0) m.add(x, z, from * Floors.BLOCK, y * Floors.BLOCK, run);
                    run = thing.whole;
                    from = y;
                    if (run == PARTS) for (final int[] p : thing.parts) m.add(x, z, y * Floors.BLOCK + p[0], y * Floors.BLOCK + p[1], p[2], p[3], p[4], p[5], p[6]);
                }
                if (run >= 0) m.add(x, z, from * Floors.BLOCK, 16 * Floors.BLOCK, run);
                rock &= run == Floors.SOLID && from == 0;
            }
        }
        return rock ? ROCK : m.done();
    }

    private Thing thing(final BlockState state, final int x, final int y, final int z) {
        Thing t = things.get(state);
        if (t == null) {
            t = state.getBlock().hasDynamicShape() ? MOVES : read(state, at.set(x, y, z));
            things.put(state, t);
        }
        return t == MOVES ? read(state, at.set(x, y, z)) : t;
    }

    /** Whether what is there does harm to whoever touches it. */
    static boolean harms(final BlockGetter level, final BlockPos pos) {
        return HARM.contains(Kinds.of(level, pos));
    }

    private Thing read(final BlockState state, final BlockPos pos) {
        if (harms(near, pos)) return HARMS;
        final FluidState fluid = state.getFluidState();
        final boolean wet = fluid.is(FluidTags.WATER);
        final int water = falls(fluid) ? Floors.FALLS : fluid.isSource() && !state.is(Blocks.BUBBLE_COLUMN) ? Floors.WATER : Floors.STREAM;
        final VoxelShape shape = state.getCollisionShape(near, pos);
        if (shape.isEmpty()) return !wet ? AIR : water == Floors.WATER ? WATER : water == Floors.FALLS ? FALLS : STREAM;
        final List<AABB> boxes = shape.toAabbs(); // not the game's own question whether it fills its block: for a shape made anew each time that is slow
        if (boxes.size() == 1 && whole(boxes.get(0))) return SOLID;
        final List<int[]> parts = new ArrayList<>();
        for (final AABB b : boxes) {
            final int low = Math.max(0, down(b.minY));
            final int high = Math.min(Floors.BLOCK * 3 / 2, up(b.maxY)); // a fence's height is the most that a cube holds
            if (low < Floors.BLOCK && high > low) parts.add(new int[] {low, high, Floors.SOLID, within(down(b.minX)), within(down(b.minZ)), within(up(b.maxX)), within(up(b.maxZ))});
        }
        parts.sort(Comparator.comparingInt(p -> p[0]));
        if (wet) parts.add(new int[] {parts.isEmpty() ? 0 : parts.get(parts.size() - 1)[0], Floors.BLOCK, water, 0, 0, Floors.BLOCK, Floors.BLOCK}); // last, so that it is met before the ground in it
        return new Thing(PARTS, parts.toArray(int[][]::new));
    }

    /** Whether that is water on its way down, which carries nobody. */
    static boolean falls(final FluidState fluid) {
        return !fluid.isSource() && fluid.hasProperty(FlowingFluid.FALLING) && fluid.getValue(FlowingFluid.FALLING);
    }

    private static boolean whole(final AABB b) {
        return b.minX <= 0 && b.minY <= 0 && b.minZ <= 0 && b.maxX >= 1 && b.maxY == 1 && b.maxZ >= 1;
    }

    private static int down(final double v) {
        return (int) Math.floor(v * Floors.BLOCK + 1e-3);
    }

    private static int up(final double v) {
        return (int) Math.ceil(v * Floors.BLOCK - 1e-3);
    }

    private static int within(final int v) {
        return Math.max(0, Math.min(Floors.BLOCK, v));
    }

    private static Floors.Cube rock() {
        final Floors.Maker m = new Floors.Maker();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) m.add(x, z, 0, 16 * Floors.BLOCK, Floors.SOLID);
        return m.done();
    }

    /** The level as a block sees it that asks for its neighbours: beyond the land that is loaded there is nothing, and none is loaded for it. */
    private record Near(ServerLevel level) implements BlockGetter {
        @Nullable
        private LevelChunk chunk(final BlockPos pos) {
            return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        }

        @Override
        @Nullable
        public BlockEntity getBlockEntity(final BlockPos pos) {
            final LevelChunk c = chunk(pos);
            return c == null ? null : c.getBlockEntity(pos);
        }

        @Override
        public BlockState getBlockState(final BlockPos pos) {
            final LevelChunk c = level.isOutsideBuildHeight(pos) ? null : chunk(pos);
            return c == null ? Blocks.VOID_AIR.defaultBlockState() : c.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(final BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }
    }

    /** The game's own word on what a block is to whoever walks, which it keeps to its heirs. */
    private static final class Kinds extends WalkNodeEvaluator {
        static PathType of(final BlockGetter level, final BlockPos pos) {
            return getPathTypeFromState(level, pos);
        }
    }
}
