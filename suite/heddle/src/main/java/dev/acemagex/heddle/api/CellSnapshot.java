package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;

/**
 * A {@link CellGrid} as it stood: its identity, its version and a copy of its cells (suite/heddle/docs/scenes-cell-bodies.md).
 * What a body in a scene, a cell pick shape and a mod's own message hold: a value, equal by content, safe to encode on
 * another thread while the server goes on editing the grid. A client makes its copy with {@link CellGrid#of(CellSnapshot)}.
 * Stored {@code { "id", "version"?: 0, "cells": <CellMask> }}; sent as the identity, the version and the mask.
 *
 * <p>Since 0.13.0.
 */
public record CellSnapshot(long id, int version, CellMask cells) {

    public CellSnapshot {
        if (version < 0) throw new IllegalArgumentException("a snapshot's version is 0 or more, not " + version);
        Objects.requireNonNull(cells, "cells");
    }

    public static final Codec<CellSnapshot> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("id").forGetter(CellSnapshot::id),
            Codec.INT.optionalFieldOf("version", 0).forGetter(CellSnapshot::version),
            CellMask.CODEC.fieldOf("cells").forGetter(CellSnapshot::cells)).apply(i, CellSnapshot::new)));

    public static final StreamCodec<ByteBuf, CellSnapshot> STREAM_CODEC = StreamCodec.of((b, s) -> {
        b.writeLong(s.id);
        VarInt.write(b, s.version);
        CellMask.STREAM_CODEC.encode(b, s.cells);
    }, b -> new CellSnapshot(b.readLong(), VarInt.read(b), CellMask.STREAM_CODEC.decode(b)));
}
