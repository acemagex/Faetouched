package dev.acemagex.heddle.api;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A place claimed for a player's input ({@link InputClaims}): a set of blocks, a box, or an entity. Sent with a type byte
 * (claims are never saved, so there is no stored form). <b>Not frozen:</b> a switch over it needs a default branch.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 2.1). Documentation: suite/heddle/docs/claims.md.
 */
public sealed interface ClaimPlace {

    /** The most positions a {@link Blocks} place holds (a blob target's own limit). */
    int MAX_BLOCKS = 4096;

    /** Whether the place holds this block position (an entity place holds none). */
    boolean contains(BlockPos pos);

    /** 1 to {@link #MAX_BLOCKS} block positions. */
    record Blocks(Set<BlockPos> positions) implements ClaimPlace {
        public Blocks {
            Objects.requireNonNull(positions, "positions");
            if (positions.isEmpty() || positions.size() > MAX_BLOCKS) {
                throw new IllegalArgumentException("a claimed set of blocks holds 1 to " + MAX_BLOCKS + " positions, not " + positions.size());
            }
            positions = Set.copyOf(positions.stream().map(BlockPos::immutable).toList());
        }

        @Override
        public boolean contains(final BlockPos pos) {
            return positions.contains(pos);
        }
    }

    /**
     * A box of at most {@link ZoneWatches#MAX_VOLUME} positions, any side up to the level's height (the limit of a watch,
     * so every box a holder watches can be claimed: a zone up to 64 tall and its air above). The build height is checked
     * when it is claimed.
     */
    record Box(BoundingBox box) implements ClaimPlace {
        public Box {
            Objects.requireNonNull(box, "box");
            // each span as a long: an int span of a huge box overflows (minX -1.5e9 to maxX 1.5e9)
            final long volume = ((long) box.maxX() - box.minX() + 1) * ((long) box.maxY() - box.minY() + 1) * ((long) box.maxZ() - box.minZ() + 1);
            if (volume > ZoneWatches.MAX_VOLUME) throw new IllegalArgumentException("a claimed box holds at most " + ZoneWatches.MAX_VOLUME + " positions, not " + volume);
        }

        @Override
        public boolean contains(final BlockPos pos) {
            return box.isInside(pos);
        }
    }

    /** An entity, by its UUID. */
    record OfEntity(UUID uuid) implements ClaimPlace {
        public OfEntity {
            Objects.requireNonNull(uuid, "uuid");
        }

        @Override
        public boolean contains(final BlockPos pos) {
            return false;
        }
    }

    /** Type byte 0 (blocks: a count, then packed longs), 1 (box: six ints), 2 (entity: a UUID). */
    StreamCodec<ByteBuf, ClaimPlace> STREAM_CODEC = StreamCodec.of((buf, place) -> {
        switch (place) {
            case Blocks b -> {
                buf.writeByte(0);
                VarInt.write(buf, b.positions().size());
                for (final BlockPos p : b.positions()) buf.writeLong(p.asLong());
            }
            case Box x -> {
                buf.writeByte(1);
                buf.writeInt(x.box().minX());
                buf.writeInt(x.box().minY());
                buf.writeInt(x.box().minZ());
                buf.writeInt(x.box().maxX());
                buf.writeInt(x.box().maxY());
                buf.writeInt(x.box().maxZ());
            }
            case OfEntity e -> {
                buf.writeByte(2);
                UUIDUtil.STREAM_CODEC.encode(buf, e.uuid());
            }
        }
    }, buf -> {
        final int type = buf.readByte();
        return switch (type) {
            case 0 -> {
                final int n = VarInt.read(buf);
                if (n < 1 || n > MAX_BLOCKS) throw new IllegalArgumentException("a claimed set of blocks holds 1 to " + MAX_BLOCKS + " positions, not " + n);
                final LongOpenHashSet seen = new LongOpenHashSet(n);
                final java.util.ArrayList<BlockPos> list = new java.util.ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    final long l = buf.readLong();
                    if (seen.add(l)) list.add(BlockPos.of(l));
                }
                yield new Blocks(Set.copyOf(list));
            }
            case 1 -> new Box(new BoundingBox(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()));
            case 2 -> new OfEntity(UUIDUtil.STREAM_CODEC.decode(buf));
            default -> throw new IllegalArgumentException("unknown claimed place type " + type);
        };
    });
}
