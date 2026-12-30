package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.rules.Flood;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.ResourceLocationException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What stands in one real block of tiny ones (docs/tiny-blocks.md): a cube of real block states, {@link #side} to an edge, kept as a
 * list of those that occur and a few bits for each cell. Never changed: a change makes a new one, so the threads that build the
 * terrain may read it at any time. Its shapes are worked out when somebody first asks.
 */
public final class TinyCells {

    /** As many tiny blocks to an edge as one real block may hold. */
    public static final int COARSE = 16;
    public static final int FINE = 32;
    /** More kinds than this in one real block, and a player's computer could no longer take it. */
    private static final int KINDS = 512;
    private static final BlockPos ELSEWHERE = new BlockPos(3, 0, 5);

    public static final TinyCells NONE = of(COARSE, new BlockState[COARSE * COARSE * COARSE]);

    private static final String SIDE = "side";
    private static final String STATES = "states";
    private static final String CELLS = "cells";

    private final int side;
    private final List<BlockState> states;
    private final SimpleBitStorage cells;
    /** Where chests stand, which the terrain can't hold. */
    private final int[] chests;
    private volatile VoxelShape body;
    private volatile VoxelShape outline;
    private volatile VoxelShape ladders;

    private TinyCells(final int side, final List<BlockState> states, final SimpleBitStorage cells) {
        this.side = side;
        this.states = states;
        this.cells = cells;
        this.chests = where(s -> s.getBlock() instanceof ChestBlock);
    }

    /**
     * @param all every cell by {@link #index}; null is air
     */
    public static TinyCells of(final int side, final BlockState[] all) {
        if (side != COARSE && side != FINE || all.length != side * side * side) throw new IllegalArgumentException(side + " to an edge, and " + all.length + " cells");
        final List<BlockState> states = new ArrayList<>(List.of(Blocks.AIR.defaultBlockState()));
        final int[] which = new int[all.length];
        for (int i = 0; i < all.length; i++) {
            if (all[i] == null || all[i].isAir()) continue;
            int at = states.indexOf(all[i]);
            if (at < 0) {
                at = states.size();
                if (at == KINDS) throw new IllegalArgumentException("more than " + KINDS + " kinds");
                states.add(all[i]);
            }
            which[i] = at;
        }
        return new TinyCells(side, List.copyOf(states), new SimpleBitStorage(Math.max(1, Mth.ceillog2(states.size())), all.length, which));
    }

    public int side() {
        return side;
    }

    public int index(final int x, final int y, final int z) {
        return Flood.index(side, x, y, z);
    }

    public BlockPos place(final int index) {
        return new BlockPos(index % side, index / side / side, index / side % side);
    }

    public int size() {
        return side * side * side;
    }

    public BlockState state(final int index) {
        return states.get(cells.get(index));
    }

    /** Air beyond the edge. */
    public BlockState state(final int x, final int y, final int z) {
        return x < 0 || y < 0 || z < 0 || x >= side || y >= side || z >= side ? Blocks.AIR.defaultBlockState() : state(index(x, y, z));
    }

    /** Every state that occurs, air first. */
    public List<BlockState> states() {
        return states;
    }

    /** Which of {@link #states} each cell is. */
    public int[] which() {
        final int[] out = new int[size()];
        cells.unpack(out);
        return out;
    }

    /** What the cells take in memory, in bytes: the bits alone. */
    public int bytes() {
        return cells.getRaw().length * Long.BYTES;
    }

    public TinyCells with(final Map<Integer, BlockState> changed) {
        final BlockState[] all = all();
        changed.forEach((i, s) -> all[i] = s);
        return of(side, all);
    }

    /** Turned about the middle, states and all. */
    public TinyCells turned(final Rotation by) {
        if (by == Rotation.NONE) return this;
        final BlockState[] out = new BlockState[size()];
        final int last = side - 1;
        for (int i = 0; i < out.length; i++) {
            final BlockState s = state(i);
            if (s.isAir()) continue;
            final BlockPos p = place(i);
            final int to = switch (by) {
                case CLOCKWISE_90 -> index(last - p.getZ(), p.getY(), p.getX());
                case CLOCKWISE_180 -> index(last - p.getX(), p.getY(), last - p.getZ());
                default -> index(p.getZ(), p.getY(), last - p.getX());
            };
            out[to] = s.rotate(by);
        }
        return of(side, out);
    }

    private BlockState[] all() {
        final BlockState[] all = new BlockState[size()];
        for (int i = 0; i < all.length; i++) all[i] = state(i);
        return all;
    }

    /** The cells of one kind. */
    public int[] where(final Predicate<BlockState> kind) {
        final boolean[] of = new boolean[states.size()];
        boolean any = false;
        for (int i = 0; i < of.length; i++) any |= of[i] = kind.test(states.get(i));
        if (!any) return new int[0];
        final int[] out = new int[size()];
        int n = 0;
        for (int i = 0; i < out.length; i++) if (of[cells.get(i)]) out[n++] = i;
        return Arrays.copyOf(out, n);
    }

    public int[] chests() {
        return chests;
    }

    /** The strongest lamp in it, 0 to 15. */
    public int brightest() {
        return states.stream().mapToInt(TinyCells::shines).max().orElse(0);
    }

    /** Whether nothing is seen past it: a face against it isn't drawn, and no light goes through. */
    public static boolean solid(final BlockState s) {
        return s.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    static int shines(final BlockState s) {
        return s.getLightEmission(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    // ---- light ------------------------------------------------------------------------------------------------------

    /** What each cell does to light, for {@link Flood}. */
    public byte[] dark() {
        return each(s -> solid(s) ? Flood.SOLID : s.useShapeForLightOcclusion() ? Flood.ENDS : Flood.OPEN);
    }

    /** How strongly each cell shines. */
    public byte[] lamps() {
        return each(s -> (byte) shines(s));
    }

    private interface Of {
        byte is(BlockState state);
    }

    private byte[] each(final Of what) {
        final byte[] of = new byte[states.size()];
        for (int i = 0; i < of.length; i++) of[i] = what.is(states.get(i));
        final byte[] out = new byte[size()];
        for (int i = 0; i < out.length; i++) out[i] = of[cells.get(i)];
        return out;
    }

    // ---- shapes -----------------------------------------------------------------------------------------------------

    /** What one walks on and bumps into. */
    public VoxelShape body() {
        if (body == null) body = LineShape.of(this, s -> s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), LineShape.Use.WALK);
        return body;
    }

    /** What one aims at; the whole block where nothing is left in it, so that it can still be broken. */
    public VoxelShape outline() {
        if (outline == null) {
            final VoxelShape all = LineShape.of(this, TinyCells::outline, LineShape.Use.AIM);
            outline = all.isEmpty() ? Shapes.block() : all;
        }
        return outline;
    }

    /**
     * The same of one tiny block, as if it were a real one. The game sets plants a little aside, by their place in the world; here they
     * are drawn in the middle. A flower's shape goes aside with it and grass's doesn't, so it is asked for in two places.
     */
    public static VoxelShape outline(final BlockState s) {
        final VoxelShape shape = s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (!s.hasOffsetFunction() || shape.isEmpty()) return shape;
        final Vec3 aside = s.getOffset(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        final double other = s.getOffset(EmptyBlockGetter.INSTANCE, ELSEWHERE).x - aside.x;
        final double went = s.getShape(EmptyBlockGetter.INSTANCE, ELSEWHERE).min(Direction.Axis.X) - shape.min(Direction.Axis.X);
        return Math.abs(went) > 1e-6 && Math.abs(went - other) < 1e-6 ? shape.move(-aside.x, -aside.y, -aside.z) : shape;
    }

    /** What one climbs. */
    public VoxelShape ladders() {
        if (ladders == null) ladders = LineShape.of(this, s -> s.getBlock() instanceof LadderBlock ? s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) : Shapes.empty(), LineShape.Use.CLIMB);
        return ladders;
    }

    // ---- saved and sent ---------------------------------------------------------------------------------------------

    public CompoundTag save() {
        final CompoundTag tag = new CompoundTag();
        tag.putInt(SIDE, side);
        final ListTag list = new ListTag();
        for (final BlockState s : states) list.add(NbtUtils.writeBlockState(s));
        tag.put(STATES, list);
        // a copy: in a world of one's own a tag comes to the other side as it is, and an operator may write into one
        tag.putLongArray(CELLS, cells.getRaw().clone());
        return tag;
    }

    /** Whatever can't be read is nothing: air for a block that is gone, and no cells at all when their number is wrong. */
    public static TinyCells load(final CompoundTag tag, final HolderLookup.Provider registries) {
        final int side = tag.getInt(SIDE);
        final ListTag list = tag.getList(STATES, Tag.TAG_COMPOUND);
        if (side != COARSE && side != FINE || list.isEmpty() || list.size() > KINDS) return NONE;
        final HolderGetter<Block> blocks = registries.lookupOrThrow(Registries.BLOCK);
        final List<BlockState> states = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) states.add(read(blocks, list.getCompound(i)));
        final long[] raw = tag.getLongArray(CELLS);
        final int size = side * side * side;
        final int bits = Math.max(1, Mth.ceillog2(states.size()));
        if (raw.length != (size + 64 / bits - 1) / (64 / bits)) return NONE;
        final SimpleBitStorage cells = new SimpleBitStorage(bits, size, raw.clone());
        for (int i = 0; i < size; i++) if (cells.get(i) >= states.size()) return NONE;
        return new TinyCells(side, List.copyOf(states), cells);
    }

    private static BlockState read(final HolderGetter<Block> blocks, final CompoundTag tag) {
        try {
            return NbtUtils.readBlockState(blocks, tag);
        } catch (final ResourceLocationException e) {
            return Blocks.AIR.defaultBlockState();
        }
    }
}
