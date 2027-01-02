package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.rules.Flood;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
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
import org.jetbrains.annotations.Nullable;

/**
 * What stands in one real block of tiny ones (docs/tiny-blocks.md): a cube of real block states, {@link #SIDE} to an edge, and small
 * pieces half as large among them. Kept as a list of the {@linkplain Cell kinds} of tiny block that occur and a few bits for each that
 * say which it is. Where a block stands is a {@link Spot}. Never changed: a change makes a new one, so the threads that build the
 * terrain may read it at any time. Its shapes are worked out when somebody first asks.
 *
 * <p>In a real block that somebody carved (docs/tiny-carving.md) some of them are its rest, all of one state. No tiny block of the same
 * kind stands beside them: set back, it is a part of the rest again.
 */
public final class TinyCells {

    /** Tiny blocks to an edge of a real one. */
    public static final int SIDE = Flood.SIDE;
    /** And in the whole of it. */
    public static final int SIZE = SIDE * SIDE * SIDE;
    /**
     * More block states than this, over all kinds, and no player could come near any more: the game reads at most 2 MB of a block entity with
     * its chunk, and a state with many properties counts about 750 bytes there.
     */
    private static final int MOST = 1024;
    private static final BlockPos ELSEWHERE = new BlockPos(3, 0, 5);

    public static final TinyCells NONE = of(new Cell[SIZE]);

    private static final String STATES = "states";
    private static final String SMALL = "small";
    private static final String PART = "part";
    private static final String CELLS = "cells";
    private static final String REST = "rest";

    /** With so many solid ones it darkens the corners beside it, as a real block does. */
    private static final int THICK = SIZE * 3 / 4;

    private final List<Cell> kinds;
    private final SimpleBitStorage cells;
    /** Where chests stand, which the terrain can't hold. */
    private final int[] chests;
    /** What is left of a real block, and how much. */
    @Nullable
    private final BlockState rest;
    private final int left;
    /** Which sides are {@link #shut}, a bit for each; and above them whether it is {@link #thick}. */
    private volatile int sides = -1;
    private volatile VoxelShape body;
    private volatile VoxelShape outline;
    private volatile VoxelShape ladders;
    private volatile VoxelShape holds;

    private TinyCells(final List<Cell> kinds, final SimpleBitStorage cells) {
        this.kinds = kinds;
        this.cells = cells;
        this.chests = where(s -> s.getBlock() instanceof ChestBlock);
        this.rest = kinds.stream().filter(Cell::rest).map(Cell::whole).findFirst().orElse(null);
        int n = 0;
        for (int i = 0; rest != null && i < SIZE; i++) if (kind(i).rest()) n++;
        this.left = n;
    }

    /**
     * @param all every tiny block by {@link Flood#index}; null is air
     */
    private static TinyCells of(final Cell[] all) {
        final List<Cell> kinds = new ArrayList<>(List.of(Cell.AIR));
        final Map<Cell, Integer> at = new HashMap<>(Map.of(Cell.AIR, 0));
        final int[] which = new int[SIZE];
        final int[] states = {0};
        for (int i = 0; i < SIZE; i++) {
            if (all[i] == null) continue;
            which[i] = at.computeIfAbsent(all[i], k -> {
                states[0] += k.count();
                if (states[0] > MOST) throw new IllegalArgumentException("more than " + MOST + " block states");
                kinds.add(k);
                return kinds.size() - 1;
            });
        }
        return new TinyCells(List.copyOf(kinds), new SimpleBitStorage(bits(kinds.size()), SIZE, which));
    }

    /**
     * @param all what stands where, by {@link Spot}
     */
    public static TinyCells of(final Map<Integer, BlockState> all) {
        return NONE.with(all);
    }

    /** A real block with nothing missing yet. */
    public static TinyCells uncut(final BlockState real) {
        final Cell[] all = new Cell[SIZE];
        Arrays.fill(all, Cell.AIR.rest(real));
        return of(all);
    }

    private static int bits(final int kinds) {
        return Math.max(1, Mth.ceillog2(kinds));
    }

    /** Air beyond the edge. */
    public BlockState state(final int spot) {
        return spot < 0 || spot >= Spot.ALL ? Blocks.AIR.defaultBlockState() : kind(Spot.cell(spot)).at(Spot.part(spot));
    }

    /** What is left of a real block that was carved here, or null. */
    @Nullable
    public BlockState rest() {
        return rest;
    }

    /** Whether this is a part of it. */
    public boolean rest(final int spot) {
        return spot >= 0 && spot < SIZE && kind(spot).rest();
    }

    /** How many parts of it are left: {@link #SIZE} when nothing is missing. */
    public int left() {
        return left;
    }

    /** The same when what is left of the real block became another one, or crumbled: then that is null. */
    public TinyCells became(@Nullable final BlockState next) {
        if (rest == null || next == rest) return this;
        final Map<Integer, BlockState> out = new HashMap<>();
        forEach((spot, s) -> {
            if (!rest(spot)) out.put(spot, s);
            else if (next != null) out.put(spot, next);
        });
        return NONE.with(out, next);
    }

    /** Whether small pieces stand in a tiny block. */
    public boolean furnished(final int cell) {
        return !kind(cell).small().isEmpty();
    }

    private Cell kind(final int cell) {
        return kinds.get(cells.get(cell));
    }

    /** Every kind that occurs, air first. */
    List<Cell> kinds() {
        return kinds;
    }

    public int count() {
        return kinds.size();
    }

    /** Which of {@link #kinds} each tiny block is. */
    int[] which() {
        final int[] out = new int[SIZE];
        cells.unpack(out);
        return out;
    }

    /** For tests: how many rooms the grid of its shape has. */
    public int rooms() {
        return body() instanceof LineShape l ? l.rooms() : 0;
    }

    /** What the cells take in memory, in bytes: the bits alone. */
    public int bytes() {
        return cells.getRaw().length * Long.BYTES;
    }

    /** What a walk over all that stands in it is told. */
    public interface Each {
        void at(int spot, BlockState state);
    }

    /** All that stands in it, air left out. */
    public void forEach(final Each what) {
        final int[] which = which();
        for (int i = 0; i < SIZE; i++) {
            final Cell c = kinds.get(which[i]);
            if (!c.whole().isAir()) what.at(i, c.whole());
            for (int p = 1; p <= c.small().size(); p++) if (!c.at(p).isAir()) what.at(i + SIZE * p, c.at(p));
        }
    }

    /** How many blocks stand in it, whole and small. */
    public int standing() {
        final int[] out = {0};
        forEach((spot, s) -> out[0]++);
        return out[0];
    }

    /** Every block that occurs, each once. */
    public List<BlockState> blocks() {
        return kinds.stream().flatMap(Cell::blocks).distinct().toList();
    }

    /**
     * @param changed what stands where from now on, by {@link Spot}. What is of the same kind as the rest becomes a part of it
     */
    public TinyCells with(final Map<Integer, BlockState> changed) {
        return with(changed, rest);
    }

    private TinyCells with(final Map<Integer, BlockState> changed, @Nullable final BlockState rest) {
        final Cell[] all = new Cell[SIZE];
        for (int i = 0; i < SIZE; i++) all[i] = kind(i);
        changed.forEach((spot, s) -> {
            final int i = Spot.cell(spot);
            all[i] = Spot.part(spot) == 0 && rest != null && s.is(rest.getBlock()) ? all[i].rest(rest) : all[i].with(Spot.part(spot), s);
        });
        return of(all);
    }

    /** Turned about the middle, states and all. */
    public TinyCells turned(final Rotation by) {
        if (by == Rotation.NONE) return this;
        final Map<Integer, BlockState> out = new HashMap<>();
        forEach((spot, s) -> out.put(Spot.turned(spot, by), s.rotate(by)));
        return NONE.with(out, rest == null ? null : rest.rotate(by));
    }

    /** The spots of one kind of block, whole or small. */
    public int[] where(final Predicate<BlockState> kind) {
        final int[] of = new int[kinds.size()];
        int any = 0;
        for (int i = 0; i < of.length; i++) any |= of[i] = kinds.get(i).parts(kind);
        final IntArrayList out = new IntArrayList();
        for (int i = 0; any != 0 && i < SIZE; i++) {
            for (int left = of[cells.get(i)]; left != 0; left &= left - 1) out.add(i + SIZE * Integer.numberOfTrailingZeros(left));
        }
        return out.toIntArray();
    }

    public int[] chests() {
        return chests;
    }

    /**
     * Of what stands in a tiny block, where the nearest to a place in it stands; the tiny block itself where nothing does.
     *
     * @param place in tiny blocks, from its lowest corner
     */
    public int nearest(final int cell, final Vec3 place) {
        final Cell in = kind(cell);
        int best = cell;
        double least = Double.POSITIVE_INFINITY;
        for (int p = 0; p <= in.small().size(); p++) {
            final int spot = cell + SIZE * p;
            final double size = Spot.size(spot);
            final Vec3 from = place.subtract(Spot.corner(spot).subtract(Spot.corner(cell))).scale(1 / size);
            final double far = outline(in.at(p)).closestPointTo(from).map(n -> n.distanceTo(from) * size).orElse(Double.POSITIVE_INFINITY);
            if (far >= least) continue;
            least = far;
            best = spot;
        }
        return best;
    }

    /** The strongest lamp in it, 0 to 15, the rest left out. */
    public int brightest() {
        return kinds.stream().filter(c -> !c.rest()).mapToInt(TinyCells::shines).max().orElse(0);
    }

    /** Whether nothing is seen past it: a face against it isn't drawn, and no light goes through. */
    public static boolean solid(final BlockState s) {
        return s.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private static int shines(final Cell c) {
        return c.blocks().mapToInt(s -> s.getLightEmission(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)).max().orElse(0);
    }

    // ---- from outside -----------------------------------------------------------------------------------------------

    /** Whether nothing is seen and no light falls through a side: every place on it is solid. */
    public boolean shut(final Direction side) {
        return (sides() >> side.ordinal() & 1) != 0;
    }

    /** Whether it is solid for the most part. */
    public boolean thick() {
        return sides() >> Direction.values().length != 0;
    }

    private int sides() {
        if (sides >= 0) return sides;
        final byte[] dark = dark();
        final int last = SIDE - 1;
        int shut = (1 << Direction.values().length) - 1;
        int solid = 0;
        for (int i = 0; i < SIZE; i++) {
            if (dark[i] == Flood.SOLID) {
                solid++;
                continue;
            }
            final BlockPos p = Spot.place(i);
            if (p.getX() == 0) shut &= ~(1 << Direction.WEST.ordinal());
            if (p.getX() == last) shut &= ~(1 << Direction.EAST.ordinal());
            if (p.getY() == 0) shut &= ~(1 << Direction.DOWN.ordinal());
            if (p.getY() == last) shut &= ~(1 << Direction.UP.ordinal());
            if (p.getZ() == 0) shut &= ~(1 << Direction.NORTH.ordinal());
            if (p.getZ() == last) shut &= ~(1 << Direction.SOUTH.ordinal());
        }
        return sides = shut | (solid >= THICK ? 1 << Direction.values().length : 0);
    }

    // ---- light ------------------------------------------------------------------------------------------------------

    /** What each tiny block does to light, for {@link Flood}. Small pieces stop none, as a door or a chest doesn't. */
    public byte[] dark() {
        return each(c -> solid(c.whole()) ? Flood.SOLID : c.whole().useShapeForLightOcclusion() ? Flood.ENDS : Flood.OPEN);
    }

    /** How strongly each tiny block shines. */
    public byte[] lamps() {
        return each(TinyCells::shines);
    }

    private byte[] each(final ToIntFunction<Cell> what) {
        final int[] of = kinds.stream().mapToInt(what).toArray();
        final byte[] out = new byte[SIZE];
        for (int i = 0; i < SIZE; i++) out[i] = (byte) of[cells.get(i)];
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
     * The same of one block in it, as if it were a real one. The game sets plants a little aside, by their place in the world; here they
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

    /** What things of a real size stand on and hang from, and what a climber holds on to: the rest alone. */
    public VoxelShape holds() {
        if (holds == null) holds = rest == null ? Shapes.empty() : LineShape.of(this, s -> s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), LineShape.Use.HOLD);
        return holds;
    }

    // ---- saved and sent ---------------------------------------------------------------------------------------------

    public CompoundTag save() {
        final CompoundTag tag = new CompoundTag();
        final ListTag list = new ListTag();
        for (final Cell c : kinds) {
            final CompoundTag one = NbtUtils.writeBlockState(c.whole());
            final ListTag small = new ListTag();
            for (int p = 1; p <= c.small().size(); p++) {
                if (c.at(p).isAir()) continue;
                final CompoundTag piece = NbtUtils.writeBlockState(c.at(p));
                piece.putInt(PART, p);
                small.add(piece);
            }
            if (!small.isEmpty()) one.put(SMALL, small);
            if (c.rest()) one.putBoolean(REST, true);
            list.add(one);
        }
        tag.put(STATES, list);
        // a copy: in a world of one's own a tag comes to the other side as it is, and an operator may write into one
        tag.putLongArray(CELLS, cells.getRaw().clone());
        return tag;
    }

    /** Whatever can't be read is nothing: air for a block that is gone, and no cells at all when their number is wrong or there is too much. */
    public static TinyCells load(final CompoundTag tag, final HolderLookup.Provider registries) {
        final ListTag list = tag.getList(STATES, Tag.TAG_COMPOUND);
        int states = list.size();
        for (int i = 0; i < list.size(); i++) states += list.getCompound(i).getList(SMALL, Tag.TAG_COMPOUND).size();
        // the kind that is nothing but air is written down too
        if (list.isEmpty() || states > MOST + 1) return NONE;
        final HolderGetter<Block> blocks = registries.lookupOrThrow(Registries.BLOCK);
        final List<Cell> kinds = new ArrayList<>();
        BlockState rest = null;
        for (int i = 0; i < list.size(); i++) {
            final BlockState whole = read(blocks, list.getCompound(i));
            // one real block was here, so what calls itself a second rest is none
            final boolean is = list.getCompound(i).getBoolean(REST) && (rest == null || rest == whole);
            if (is) rest = whole;
            Cell c = is ? Cell.AIR.rest(whole) : Cell.AIR.with(0, whole);
            final ListTag small = list.getCompound(i).getList(SMALL, Tag.TAG_COMPOUND);
            for (int p = 0; p < small.size(); p++) {
                final int part = small.getCompound(p).getInt(PART);
                if (part > 0 && part < Spot.PARTS) c = c.with(part, read(blocks, small.getCompound(p)));
            }
            kinds.add(c);
        }
        if (kinds.stream().filter(c -> !c.equals(Cell.AIR)).mapToInt(Cell::count).sum() > MOST) return NONE;
        final long[] raw = tag.getLongArray(CELLS);
        final int bits = bits(kinds.size());
        if (raw.length != (SIZE + 64 / bits - 1) / (64 / bits)) return NONE;
        final SimpleBitStorage cells = new SimpleBitStorage(bits, SIZE, raw.clone());
        for (int i = 0; i < SIZE; i++) if (cells.get(i) >= kinds.size()) return NONE;
        return new TinyCells(List.copyOf(kinds), cells);
    }

    private static BlockState read(final HolderGetter<Block> blocks, final CompoundTag tag) {
        try {
            return NbtUtils.readBlockState(blocks, tag);
        } catch (final ResourceLocationException e) {
            return Blocks.AIR.defaultBlockState();
        }
    }
}
