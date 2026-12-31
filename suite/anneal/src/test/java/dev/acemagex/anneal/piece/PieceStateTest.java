package dev.acemagex.anneal.piece;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.stint.api.marks.MarkState;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The piece's component: saved, sent and read back whole, to the last bit of its temperature. */
class PieceStateTest {

    private static final PieceState FULL = new PieceState(ResourceLocation.parse("anneal:plain_blade"), new Piece(1093.7251893, 123_456_789_012L, 41, 2, false, 11, 3, 123_456_788_999L, new Quenched(0.123456789, 0.85, 241.70000001)));

    @Test
    void savedAndReadBack() {
        assertEquals(FULL, PieceState.CODEC.parse(JsonOps.INSTANCE, PieceState.CODEC.encodeStart(JsonOps.INSTANCE, FULL).getOrThrow()).getOrThrow());
    }

    @Test
    void sentAndReadBack() {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        PieceState.STREAM_CODEC.encode(buf, FULL);
        assertEquals(FULL, PieceState.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void aNewPieceIsSavedShortAndReadsAsNew() {
        final PieceState blank = new PieceState(FULL.work(), Piece.blank(20, 7));
        assertEquals("{\"work\":\"anneal:plain_blade\",\"piece\":{\"degrees\":20.0,\"at\":7}}", PieceState.CODEC.encodeStart(JsonOps.INSTANCE, blank).getOrThrow().toString());
        assertEquals(blank, PieceState.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"work\":\"anneal:plain_blade\",\"piece\":{\"degrees\":20,\"at\":7}}")).getOrThrow());
        assertTrue(blank.piece().untouched());
    }

    @Test
    void aPlatesMarksGoWithIt() {
        final PieceState plate = FULL.with(new MarkState(List.of(3, 1), List.of(new MarkState.Dent(0.09f, -0.02f, 0))));
        assertEquals(plate, PieceState.CODEC.parse(JsonOps.INSTANCE, PieceState.CODEC.encodeStart(JsonOps.INSTANCE, plate).getOrThrow()).getOrThrow());
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        PieceState.STREAM_CODEC.encode(buf, plate);
        assertEquals(plate, PieceState.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
        assertEquals(plate.marks(), plate.with(Piece.blank(20, 7)).marks(), "a write of the piece leaves them");
    }
}
