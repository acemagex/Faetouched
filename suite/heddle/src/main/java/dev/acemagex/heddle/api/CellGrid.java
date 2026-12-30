package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.Direction;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;

/**
 * A box of cells, {@code nx} by {@code ny} by {@code nz}, at {@code resolution} cells a block, each solid or empty, with
 * an identity and a version that moves by one on each change that removed or added a cell (suite/heddle/docs/scenes-cell-bodies.md).
 * Cell (x, y, z) is the cube [x, x+1] x [y, y+1] x [z, z+1] in cell units of the grid's own frame, x across, y up,
 * z front to back; its index is {@code (y * nz + z) * nx + x}. A server mod holds the truth in one, edits it in place a
 * chip at a time, and sends a {@link #snapshot} once and its changes ({@link CellChanges}) after; a client applies them
 * to its copy ({@link #of(CellSnapshot)}).
 *
 * <p>Mutable and not thread-safe: use it on one thread (the server's, or the client's), and hand a {@link #snapshot} to
 * anything sent or compared (a packet is encoded later, on another thread). Its equality is the object's own (it changes
 * in place, so it is never a map key); two grids are compared through their snapshots, which are equal by content. A grid has an identity ({@link #id}), so a
 * new workpiece of the same size is never taken for an old one. Implemented by Heddle only. Stored
 * {@code { "id", "resolution", "size": [nx, ny, nz], "version", "cells": "<base64 of the bits, little-endian longs>" }};
 * sent as the identity, var-ints and the bits' longs. Caps: {@link #MAX_SIDE} cells an axis, {@link #MAX_CELLS} cells in
 * all, {@link #MAX_RESOLUTION} cells a block, {@link #MAX_BLOCKS} blocks an axis, refused when made, read or written.
 *
 * <p>Since 0.13.0.
 */
public final class CellGrid {

    /** Cells along each axis at most (a mesh packs seven bits a coordinate). */
    public static final int MAX_SIDE = 128;
    /** Cells in all at most: 8 KiB of bits, 16 blocks' worth at 16 a block. */
    public static final int MAX_CELLS = 65_536;
    /** Cells a block at most (the trial drew 16 and 32). */
    public static final int MAX_RESOLUTION = 32;
    /** Blocks along each axis at most ({@code n / resolution}): a pick shape reaches at most 64 blocks from its frame. */
    public static final int MAX_BLOCKS = 64;

    private static final AtomicLong SEED = new AtomicLong(System.nanoTime() ^ 0x5DEECE66DL);

    private final long id;
    private final int resolution;
    private final int nx;
    private final int ny;
    private final int nz;
    private final long[] bits;
    private int version;

    private CellGrid(final long id, final int resolution, final int nx, final int ny, final int nz, final long[] bits, final int version) {
        check(resolution, nx, ny, nz);
        if (version < 0) throw new IllegalArgumentException("a cell grid's version is 0 or more, not " + version);
        checkBits(bits, nx * ny * nz);
        this.id = id;
        this.resolution = resolution;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.bits = bits;
        this.version = version;
    }

    static void check(final int resolution, final int nx, final int ny, final int nz) {
        if (resolution < 1 || resolution > MAX_RESOLUTION) throw new IllegalArgumentException("a cell grid has 1 to " + MAX_RESOLUTION + " cells a block, not " + resolution);
        if (nx < 1 || ny < 1 || nz < 1 || nx > MAX_SIDE || ny > MAX_SIDE || nz > MAX_SIDE) {
            throw new IllegalArgumentException("a cell grid is 1 to " + MAX_SIDE + " cells along each axis, not " + nx + " x " + ny + " x " + nz);
        }
        if ((long) nx * ny * nz > MAX_CELLS) throw new IllegalArgumentException("a cell grid holds at most " + MAX_CELLS + " cells, not " + (long) nx * ny * nz);
        if (nx > MAX_BLOCKS * resolution || ny > MAX_BLOCKS * resolution || nz > MAX_BLOCKS * resolution) {
            throw new IllegalArgumentException("a cell grid reaches at most " + MAX_BLOCKS + " blocks along each axis");
        }
    }

    /** The bits hold exactly the cells: the right length, nothing set past the last cell (so equality and counts hold). */
    static void checkBits(final long[] bits, final int cells) {
        if (bits.length != words(cells)) throw new IllegalArgumentException("cells of " + cells + " hold " + words(cells) + " words of bits, not " + bits.length);
        if (cells % 64 != 0 && (bits[bits.length - 1] >>> (cells % 64)) != 0) throw new IllegalArgumentException("the bits run past the last cell");
    }

    static int words(final int cells) {
        return (cells + 63) >>> 6;
    }

    /** A fresh identity: distinct for every grid made in this run (a split-mix of a counter), and unlikely to meet one from another run. */
    private static long freshId() {
        long z = SEED.addAndGet(0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** A grid with every cell solid, a fresh identity, at version 0. */
    public static CellGrid full(final int resolution, final int nx, final int ny, final int nz) {
        check(resolution, nx, ny, nz);
        final int n = nx * ny * nz;
        final long[] b = new long[words(n)];
        Arrays.fill(b, -1L);
        if (n % 64 != 0) b[b.length - 1] = (1L << (n % 64)) - 1;
        return new CellGrid(freshId(), resolution, nx, ny, nz, b, 0);
    }

    /** A grid with every cell empty, a fresh identity, at version 0. */
    public static CellGrid empty(final int resolution, final int nx, final int ny, final int nz) {
        check(resolution, nx, ny, nz);
        return new CellGrid(freshId(), resolution, nx, ny, nz, new long[words(nx * ny * nz)], 0);
    }

    /** A grid as a snapshot holds it: the same identity, version and cells (a client's copy of the server's grid). */
    public static CellGrid of(final CellSnapshot snapshot) {
        final CellMask m = snapshot.cells();
        return new CellGrid(snapshot.id(), m.resolution(), m.nx(), m.ny(), m.nz(), m.bitsCopy(), snapshot.version());
    }

    /** An independent copy, with the same identity and version. */
    public CellGrid copy() {
        return new CellGrid(id, resolution, nx, ny, nz, bits.clone(), version);
    }

    /** The grid's identity: random when made by {@link #full} or {@link #empty}, kept by {@link #copy} and the forms. */
    public long id() {
        return id;
    }

    public int resolution() {
        return resolution;
    }

    public int nx() {
        return nx;
    }

    public int ny() {
        return ny;
    }

    public int nz() {
        return nz;
    }

    /** Cells in all. */
    public int size() {
        return nx * ny * nz;
    }

    /** 0 when made; one more for each change that removed or added a cell. */
    public int version() {
        return version;
    }

    public boolean inside(final int x, final int y, final int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < nx && y < ny && z < nz;
    }

    public boolean inside(final int index) {
        return index >= 0 && index < nx * ny * nz;
    }

    /** The index of an inside cell; -1 for one outside. */
    public int index(final int x, final int y, final int z) {
        return inside(x, y, z) ? (y * nz + z) * nx + x : -1;
    }

    public int x(final int index) {
        return index % nx;
    }

    public int y(final int index) {
        return index / (nx * nz);
    }

    public int z(final int index) {
        return index / nx % nz;
    }

    /** Whether the cell is solid; false outside the grid. */
    public boolean solid(final int x, final int y, final int z) {
        return inside(x, y, z) && get(bits, (y * nz + z) * nx + x);
    }

    /** Whether the cell is solid; false outside the grid. */
    public boolean solid(final int index) {
        return inside(index) && get(bits, index);
    }

    public int solidCount() {
        int n = 0;
        for (final long w : bits) n += Long.bitCount(w);
        return n;
    }

    /**
     * Whether the cell is solid and its neighbour across {@code face} (in the grid's own frame) is empty or outside the
     * grid: a face a ray from outside can reach and a chip can be taken at.
     */
    public boolean open(final int index, final Direction face) {
        if (!solid(index)) return false;
        return !solid(x(index) + face.getStepX(), y(index) + face.getStepY(), z(index) + face.getStepZ());
    }

    /**
     * The solid cells of one layer: every cell whose coordinate along {@code axis} is {@code at}, across the whole grid,
     * in index order; empty when {@code at} is outside the grid. A plane's cells (the author's planing, B-183): the layer
     * through an aimed cell at right angles to the normal of the face aimed at. A layer holds at most
     * {@link #MAX_SIDE} squared cells, so one always fits in a change ({@link CellChanges#MAX_CELLS}).
     *
     * <p>Since 0.14.0.
     */
    public IntList layer(final Direction.Axis axis, final int at) {
        final IntArrayList out = new IntArrayList();
        final int n = switch (axis) {
            case X -> nx;
            case Y -> ny;
            case Z -> nz;
        };
        if (at < 0 || at >= n) return out;
        for (int y = 0; y < ny; y++) {
            if (axis == Direction.Axis.Y && y != at) continue;
            for (int z = 0; z < nz; z++) {
                if (axis == Direction.Axis.Z && z != at) continue;
                for (int x = 0; x < nx; x++) {
                    if (axis == Direction.Axis.X && x != at) continue;
                    final int i = (y * nz + z) * nx + x;
                    if (get(bits, i)) out.add(i);
                }
            }
        }
        return out;
    }

    /**
     * Removes the cells in order: each solid one goes, an empty one or one outside the grid is skipped (a cell listed
     * twice goes once). The version moves once if any cell went. Returns what went, in order.
     *
     * @throws IllegalArgumentException when more than {@link CellChanges#MAX_CELLS} cells would change, before any does:
     *         to clear or reset a large grid, make a new one and send its snapshot
     */
    public CellChanges remove(final IntList cells) {
        return change(cells, false);
    }

    /** Adds the cells in order (a repair), by the same rules as {@link #remove}. */
    public CellChanges add(final IntList cells) {
        return change(cells, true);
    }

    private CellChanges change(final IntList cells, final boolean solidNow) {
        // what would change, counted before any bit moves: past CellChanges.MAX_CELLS the call is refused with the grid untouched
        final java.util.BitSet seen = new java.util.BitSet();
        final IntArrayList done = new IntArrayList();
        for (int i = 0; i < cells.size(); i++) {
            final int c = cells.getInt(i);
            if (!inside(c) || get(bits, c) == solidNow || seen.get(c)) continue;
            seen.set(c);
            done.add(c);
            if (done.size() > CellChanges.MAX_CELLS) {
                throw new IllegalArgumentException("one change holds at most " + CellChanges.MAX_CELLS + " cells; nothing was changed (send a new snapshot instead)");
            }
        }
        for (int i = 0; i < done.size(); i++) set(bits, done.getInt(i), solidNow);
        if (done.isEmpty()) return CellChanges.none(id, version);
        final int from = version;
        version++;
        return solidNow ? new CellChanges(id, from, version, IntList.of(), done) : new CellChanges(id, from, version, done, IntList.of());
    }

    /**
     * Applies a change made elsewhere (the server's, on a client's copy): refused, with nothing changed, unless it names
     * this grid's identity, its {@code from} is this grid's version and every cell it names is inside the grid; a change
     * with nothing in it is then accepted and changes nothing. Each removed cell is emptied and each added one filled,
     * and the version becomes its {@code to}.
     */
    public boolean apply(final CellChanges changes) {
        if (changes.grid() != id || changes.from() != version) return false;
        if (changes.isEmpty()) return true;
        for (int i = 0; i < changes.removed().size(); i++) if (!inside(changes.removed().getInt(i))) return false;
        for (int i = 0; i < changes.added().size(); i++) if (!inside(changes.added().getInt(i))) return false;
        for (int i = 0; i < changes.removed().size(); i++) set(bits, changes.removed().getInt(i), false);
        for (int i = 0; i < changes.added().size(); i++) set(bits, changes.added().getInt(i), true);
        version = changes.to();
        return true;
    }

    /** A read-only copy of the cells (a guide, a pattern, what a client draws). */
    public CellMask mask() {
        return new CellMask(resolution, nx, ny, nz, bits.clone());
    }

    /** The grid as it stands, a copy: what a scene and a message carry. */
    public CellSnapshot snapshot() {
        return new CellSnapshot(id, version, mask());
    }

    // Equality stays the object's own: a grid changes in place, so it is never a key; what is compared is a snapshot().

    @Override
    public String toString() {
        return "CellGrid[" + Long.toHexString(id) + ", " + nx + "x" + ny + "x" + nz + " at " + resolution + ", v" + version + ", " + solidCount() + " solid]";
    }

    static boolean get(final long[] bits, final int i) {
        return (bits[i >>> 6] & 1L << (i & 63)) != 0;
    }

    private static void set(final long[] bits, final int i, final boolean on) {
        if (on) bits[i >>> 6] |= 1L << (i & 63);
        else bits[i >>> 6] &= ~(1L << (i & 63));
    }

    // ---------------------------------------------------------------- forms

    /** The bits as base64 of little-endian longs, the stored form shared with {@link CellMask}. */
    static String encodeBits(final long[] bits) {
        final byte[] out = new byte[bits.length * 8];
        for (int w = 0; w < bits.length; w++) for (int k = 0; k < 8; k++) out[w * 8 + k] = (byte) (bits[w] >>> (8 * k));
        return Base64.getEncoder().encodeToString(out);
    }

    static long[] decodeBits(final String text, final int cells) {
        final byte[] in;
        try {
            in = Base64.getDecoder().decode(text);
        } catch (final IllegalArgumentException e) {
            throw new IllegalArgumentException("cells are not base64: " + e.getMessage());
        }
        if (in.length != words(cells) * 8) throw new IllegalArgumentException("cells of " + cells + " hold " + words(cells) * 8 + " bytes of bits, not " + in.length);
        final long[] bits = new long[words(cells)];
        for (int w = 0; w < bits.length; w++) for (int k = 0; k < 8; k++) bits[w] |= (in[w * 8 + k] & 0xFFL) << (8 * k);
        return bits;
    }

    static final Codec<List<Integer>> SIZE_CODEC = Codec.INT.listOf().validate(l -> l.size() == 3
            ? DataResult.success(l) : DataResult.error(() -> "a cell grid's size is [nx, ny, nz], not " + l));

    public static final Codec<CellGrid> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("id").forGetter(CellGrid::id),
            Codec.INT.fieldOf("resolution").forGetter(CellGrid::resolution),
            SIZE_CODEC.fieldOf("size").forGetter(g -> List.of(g.nx, g.ny, g.nz)),
            Codec.INT.optionalFieldOf("version", 0).forGetter(CellGrid::version),
            Codec.STRING.fieldOf("cells").forGetter(g -> encodeBits(g.bits))).apply(i, (id, r, s, v, c) -> {
                check(r, s.get(0), s.get(1), s.get(2));
                return new CellGrid(id, r, s.get(0), s.get(1), s.get(2), decodeBits(c, s.get(0) * s.get(1) * s.get(2)), v);
            })));

    /** The sent form: the identity as a long, resolution, nx, ny, nz and version as var-ints, then the bits' longs. */
    public static final StreamCodec<ByteBuf, CellGrid> STREAM_CODEC = StreamCodec.of((b, g) -> {
        b.writeLong(g.id);
        writeHeader(b, g.resolution, g.nx, g.ny, g.nz);
        VarInt.write(b, g.version);
        for (final long w : g.bits) b.writeLong(w);
    }, b -> {
        final long id = b.readLong();
        final int[] h = readHeader(b);
        final int version = VarInt.read(b);
        final long[] bits = new long[words(h[1] * h[2] * h[3])];
        for (int w = 0; w < bits.length; w++) bits[w] = b.readLong();
        return new CellGrid(id, h[0], h[1], h[2], h[3], bits, version);
    });

    static void writeHeader(final ByteBuf b, final int resolution, final int nx, final int ny, final int nz) {
        check(resolution, nx, ny, nz);
        VarInt.write(b, resolution);
        VarInt.write(b, nx);
        VarInt.write(b, ny);
        VarInt.write(b, nz);
    }

    /** Reads and checks a header before anything is allocated from it, so a forged size cannot ask for a huge array. */
    static int[] readHeader(final ByteBuf b) {
        final int[] h = {VarInt.read(b), VarInt.read(b), VarInt.read(b), VarInt.read(b)};
        check(h[0], h[1], h[2], h[3]);
        return h;
    }
}
