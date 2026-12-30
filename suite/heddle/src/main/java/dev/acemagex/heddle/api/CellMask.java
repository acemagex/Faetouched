package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.codec.StreamCodec;

/**
 * A fixed set of cells, read only: a guide inside a body (the staff), a pattern, or a snapshot of a {@link CellGrid}
 * (suite/heddle/docs/scenes-cell-bodies.md). Same size rules, index order and forms as a grid's, with no version. Implemented by
 * Heddle only. Stored {@code { "resolution", "size": [nx, ny, nz], "cells": "<base64>" }}.
 *
 * <p>Since 0.13.0.
 */
public final class CellMask {

    private final int resolution;
    private final int nx;
    private final int ny;
    private final int nz;
    private final long[] bits;

    CellMask(final int resolution, final int nx, final int ny, final int nz, final long[] bits) {
        CellGrid.check(resolution, nx, ny, nz);
        CellGrid.checkBits(bits, nx * ny * nz);
        this.resolution = resolution;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.bits = bits;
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

    public int size() {
        return nx * ny * nz;
    }

    /** Whether this mask has the same size and resolution as a grid (a body's guide must). */
    public boolean fits(final CellGrid grid) {
        return grid.resolution() == resolution && grid.nx() == nx && grid.ny() == ny && grid.nz() == nz;
    }

    /** Whether another mask has this one's size and resolution. */
    public boolean sameShape(final CellMask m) {
        return m.resolution == resolution && m.nx == nx && m.ny == ny && m.nz == nz;
    }

    public boolean has(final int x, final int y, final int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < nx && y < ny && z < nz && CellGrid.get(bits, (y * nz + z) * nx + x);
    }

    public boolean has(final int index) {
        return index >= 0 && index < nx * ny * nz && CellGrid.get(bits, index);
    }

    public int count() {
        int n = 0;
        for (final long w : bits) n += Long.bitCount(w);
        return n;
    }

    long[] bitsCopy() {
        return bits.clone();
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof CellMask m && m.resolution == resolution && m.nx == nx && m.ny == ny && m.nz == nz && Arrays.equals(m.bits, bits);
    }

    @Override
    public int hashCode() {
        return ((resolution * 31 + nx) * 31 + ny) * 31 + nz + Arrays.hashCode(bits);
    }

    @Override
    public String toString() {
        return "CellMask[" + nx + "x" + ny + "x" + nz + " at " + resolution + ", " + count() + " set]";
    }

    public static final Codec<CellMask> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("resolution").forGetter(CellMask::resolution),
            CellGrid.SIZE_CODEC.fieldOf("size").forGetter(m -> List.of(m.nx, m.ny, m.nz)),
            Codec.STRING.fieldOf("cells").forGetter(m -> CellGrid.encodeBits(m.bits))).apply(i, (r, s, c) -> {
                CellGrid.check(r, s.get(0), s.get(1), s.get(2));
                return new CellMask(r, s.get(0), s.get(1), s.get(2), CellGrid.decodeBits(c, s.get(0) * s.get(1) * s.get(2)));
            })));

    /** The sent form: resolution, nx, ny, nz as var-ints, then the bits' longs. */
    public static final StreamCodec<ByteBuf, CellMask> STREAM_CODEC = StreamCodec.of((b, m) -> {
        CellGrid.writeHeader(b, m.resolution, m.nx, m.ny, m.nz);
        for (final long w : m.bits) b.writeLong(w);
    }, b -> {
        final int[] h = CellGrid.readHeader(b);
        final long[] bits = new long[CellGrid.words(h[1] * h[2] * h[3])];
        for (int w = 0; w < bits.length; w++) bits[w] = b.readLong();
        return new CellMask(h[0], h[1], h[2], h[3], bits);
    });
}
