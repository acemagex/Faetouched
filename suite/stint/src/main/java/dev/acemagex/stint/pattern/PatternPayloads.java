package dev.acemagex.stint.pattern;

import dev.acemagex.heddle.api.CellGrid;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The pattern editor's messages (knowledge/archive/suite-api-sketches/stint/api-sketch-patterns.md, section 6), under a registrar version of their
 * own. The server's answer to each is the editor's block entity packet.
 */
public final class PatternPayloads {

    public static final String VERSION = "pattern-1";

    private PatternPayloads() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(final String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("stint", path));
    }

    /** To the server: cells taken off, then cells put on, as part of a stroke. {@code seq} counts this client's messages. */
    public record Edit(BlockPos pos, int seq, int stroke, IntList off, IntList on) implements CustomPacketPayload {
        public static final Type<Edit> TYPE = PatternPayloads.type("pattern_edit");
        public static final StreamCodec<ByteBuf, Edit> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Edit::pos, ByteBufCodecs.VAR_INT, Edit::seq,
                ByteBufCodecs.VAR_INT, Edit::stroke, CELLS, Edit::off, CELLS, Edit::on, Edit::new);

        @Override
        public Type<Edit> type() {
            return TYPE;
        }
    }

    /** To the server: the last stroke undone, or redone. */
    public record Step(BlockPos pos, int seq, boolean redo) implements CustomPacketPayload {
        public static final Type<Step> TYPE = PatternPayloads.type("pattern_step");
        public static final StreamCodec<ByteBuf, Step> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Step::pos, ByteBufCodecs.VAR_INT, Step::seq,
                ByteBufCodecs.BOOL, Step::redo, Step::new);

        @Override
        public Type<Step> type() {
            return TYPE;
        }
    }

    /** To a client: begin editing here (the command that placed it). */
    public record Open(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Open> TYPE = PatternPayloads.type("pattern_open");
        public static final StreamCodec<ByteBuf, Open> CODEC = BlockPos.STREAM_CODEC.map(Open::new, Open::pos);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /**
     * Cell indices, sent lowest first, each once, as the step from the one before (so at most a byte or two a cell). The
     * count is checked before anything is made from it, and an index past any grid's last cell is refused.
     */
    static final StreamCodec<ByteBuf, IntList> CELLS = StreamCodec.of((b, cells) -> {
        final int[] c = cells.toIntArray();
        Arrays.sort(c);
        int n = 0;
        for (int i = 0; i < c.length; i++) if (i == 0 || c[i] != c[i - 1]) c[n++] = c[i];
        VarInt.write(b, n);
        int last = -1;
        for (int i = 0; i < n; i++) {
            VarInt.write(b, c[i] - last - 1);
            last = c[i];
        }
    }, b -> {
        final int n = VarInt.read(b);
        if (n < 0 || n > Size.LOG.cells()) throw new IllegalArgumentException("an edit of " + n + " cells");
        final IntArrayList out = new IntArrayList(n);
        long last = -1;
        for (int i = 0; i < n; i++) {
            final int step = VarInt.read(b);
            last += step + 1L;
            if (step < 0 || last >= CellGrid.MAX_CELLS) throw new IllegalArgumentException("an edit names no such cell");
            out.add((int) last);
        }
        return out;
    });
}
