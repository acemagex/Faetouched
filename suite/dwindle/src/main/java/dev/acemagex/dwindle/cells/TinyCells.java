package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.rules.Flood;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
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
 * <p>In a real block that somebody carved (docs/tiny-carving.md) some of them are its rest, all alike. No tiny block of the same kind
 * that carries the same stands beside them: set back, it is a part of the rest again.
 *
 * <p>Each may carry something of its own, such as a grade (docs/tiny-grades.md). That makes it another kind. Only the server knows of it.
 */
public final class TinyCells {

    /** Tiny blocks to an edge of a real one. */
    public static final int SIDE = Flood.SIDE;
    /** And in the whole of it. */
    public static final int SIZE = SIDE * SIDE * SIDE;
    /**
     * More block states than this, over all kinds, and no player could come near any more: the game reads at most 2 MB of a block entity with
     * its chunk, and a state with many properties counts about 750 bytes there. What they carry isn't sent there, but saved.
     */
    private static final int MOST = 1024;
    /** In bytes, over all that differs in what they carry: the item of a carried house ({@link Carried}) has to stay small too. */
    private static final int MOST_OWN = 8 << 10;
    private static final BlockPos ELSEWHERE = new BlockPos(3, 0, 5);

    public static final TinyCells NONE = of(new Cell[SIZE]);

    private static final String STATES = "states";
    private static final String SMALL = "small";
    private static final String PART = "part";
    private static final String CELLS = "cells";
    private static final String REST = "rest";
    private static final String OWN = "own";

    /** With so many solid ones it darkens the corners beside it, as a real block does. */
    private static final int THICK = SIZE * 3 / 4;

    private final List<Cell> kinds;
    private final SimpleBitStorage cells;
    /** Where chests stand, which the terrain can't hold. */
    private final int[] chests;
    /** What is left of a real block, and how much. */
    @Nullable
    private final Piece rest;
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
        final Set<Own> owns = new HashSet<>();
        for (int i = 0; i < SIZE; i++) {
            if (all[i] == null) continue;
            which[i] = at.computeIfAbsent(all[i], k -> {
                states[0] += k.count();
                if (states[0] > MOST) throw new IllegalArgumentException("more than " + MOST + " block states");
                k.owns().forEach(owns::add);
                if (owns.stream().mapToInt(Own::bytes).sum() > MOST_OWN) throw new IllegalArgumentException("they carry more than " + MOST_OWN + " bytes");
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
    public static TinyCells uncut(final Piece real) {
        final Cell[] all = new Cell[SIZE];
        Arrays.fill(all, Cell.AIR.rest(real));
        return of(all);
    }

    private static int bits(final int kinds) {
        return Math.max(1, Mth.ceillog2(kinds));
    }

    /** Air beyond the edge. */
    public BlockState state(final int spot) {
        return piece(spot).state();
    }

    /** The same with what it carries: on the server. */
    public Piece piece(final int spot) {
        return spot < 0 || spot >= Spot.ALL ? Piece.AIR : kind(Spot.cell(spot)).piece(Spot.part(spot));
    }

    /** What is left of a real block that was carved here, or null. */
    @Nullable
    public BlockState rest() {
        return rest == null ? null : rest.state();
    }

    /** The same with what that block had of its own. */
    @Nullable
    public Piece remains() {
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
    public TinyCells became(@Nullable final Piece next) {
        if (rest == null || rest.equals(next)) return this;
        final Map<Integer, Piece> out = new HashMap<>();
        pieces((spot, p) -> {
            if (!rest(spot)) out.put(spot, p);
            else if (next != null) out.put(spot, next);
        });
        return NONE.set(out, next);
    }

    /**
     * What fills the whole real block, when that is one kind alone: all of it in one state, and all that carries the same. Then it can be that
     * real block. Null while a single one is missing or different.
     */
    @Nullable
    public Piece all() {
        if (left == SIZE) return rest;
        final int first = cells.get(0);
        final Piece one = alone(kinds.get(first));
        if (one == null) return null;
        final boolean[] alike = new boolean[kinds.size()];
        for (int k = 0; k < alike.length; k++) alike[k] = k == first || one.equals(alone(kinds.get(k)));
        for (int i = 1; i < SIZE; i++) if (!alike[cells.get(i)]) return null;
        return one;
    }

    /** A whole block that can be a real one, as it would be with nothing beside it; null for any other. */
    @Nullable
    private static Piece alone(final Cell c) {
        return c.small().isEmpty() && Kinds.carved(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, c.at(0)) ? new Piece(Kinds.alone(c.at(0)), c.whole().own()) : null;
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
        pieces((spot, p) -> what.at(spot, p.state()));
    }

    /** The same with what each carries: on the server. */
    public void pieces(final BiConsumer<Integer, Piece> what) {
        final int[] which = which();
        for (int i = 0; i < SIZE; i++) {
            final Cell c = kinds.get(which[i]);
            for (int p = 0; p <= c.small().size(); p++) if (!c.at(p).isAir()) what.accept(i + SIZE * p, c.piece(p));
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
     * @param changed what stands where from now on, by {@link Spot}. One that was there in another state carries on what it did, and any
     *                other is a plain one
     */
    public TinyCells with(final Map<Integer, BlockState> changed) {
        final Map<Integer, Piece> out = new HashMap<>();
        changed.forEach((spot, s) -> out.put(spot, piece(spot).now(s)));
        return set(out);
    }

    /**
     * @param changed what stands where from now on, by {@link Spot}, and what that carries. What is like the rest becomes a part of it
     */
    public TinyCells set(final Map<Integer, Piece> changed) {
        return set(changed, rest);
    }

    private TinyCells set(final Map<Integer, Piece> changed, @Nullable final Piece rest) {
        final Cell[] all = new Cell[SIZE];
        for (int i = 0; i < SIZE; i++) all[i] = kind(i);
        changed.forEach((spot, p) -> {
            final int i = Spot.cell(spot);
            final boolean back = Spot.part(spot) == 0 && rest != null && p.state().is(rest.state().getBlock()) && p.own().equals(rest.own());
            all[i] = back ? all[i].rest(rest) : all[i].with(Spot.part(spot), p);
        });
        return of(all);
    }

    /** Turned about the middle, states and all. */
    public TinyCells turned(final Rotation by) {
        if (by == Rotation.NONE) return this;
        final Map<Integer, Piece> out = new HashMap<>();
        pieces((spot, p) -> out.put(Spot.turned(spot, by), p.now(p.state().rotate(by))));
        return NONE.set(out, rest == null ? null : rest.now(rest.state().rotate(by)));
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
        return each(c -> solid(c.at(0)) ? Flood.SOLID : c.at(0).useShapeForLightOcclusion() ? Flood.ENDS : Flood.OPEN);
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
        return save(true);
    }

    /** For a player's own computer: what they carry is the server's to know, and nothing to look at. */
    CompoundTag looks() {
        return save(false);
    }

    private CompoundTag save(final boolean own) {
        final CompoundTag tag = new CompoundTag();
        final ListTag list = new ListTag();
        for (final Cell c : kinds) {
            final CompoundTag one = write(c.whole(), own);
            final ListTag small = new ListTag();
            for (int p = 1; p <= c.small().size(); p++) {
                if (c.at(p).isAir()) continue;
                final CompoundTag piece = write(c.piece(p), own);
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

    private static CompoundTag write(final Piece p, final boolean own) {
        final CompoundTag out = NbtUtils.writeBlockState(p.state());
        if (own && !p.own().plain()) out.put(OWN, p.own().tag());
        return out;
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
        Piece rest = null;
        for (int i = 0; i < list.size(); i++) {
            final Piece whole = read(blocks, list.getCompound(i));
            // one real block was here, so what calls itself a second rest is none
            final boolean is = list.getCompound(i).getBoolean(REST) && (rest == null || rest.equals(whole));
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

    private static Piece read(final HolderGetter<Block> blocks, final CompoundTag tag) {
        try {
            return new Piece(NbtUtils.readBlockState(blocks, tag), Own.of(tag.getCompound(OWN)));
        } catch (final ResourceLocationException e) {
            return Piece.AIR;
        }
    }
}
