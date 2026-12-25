package dev.acemagex.nock.arrow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.nock.rules.Truing;
import dev.acemagex.nock.rules.Truing.Off;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** An arrow's component and the arrow on the table: saved, sent and read back whole, and wrong ones refused. */
class ArrowFormTest {

    private static final Made MADE = new Made(ResourceLocation.withDefaultNamespace("flint"), ResourceLocation.withDefaultNamespace("stick"), ResourceLocation.withDefaultNamespace("feather"), 1);

    @Test
    void whatAnArrowIsMadeOf() {
        assertEquals(MADE, Made.CODEC.parse(JsonOps.INSTANCE, Made.CODEC.encodeStart(JsonOps.INSTANCE, MADE).getOrThrow()).getOrThrow());
        final var buf = Unpooled.buffer();
        Made.STREAM_CODEC.encode(buf, MADE);
        assertEquals(MADE, Made.STREAM_CODEC.decode(buf));
        for (final String wrong : List.of("{}", "{\"head\":\"flint\",\"wood\":\"stick\"}", "{\"head\":\"flint\",\"wood\":\"stick\",\"feathers\":\"feather\",\"crooked\":3}")) {
            assertTrue(Made.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(wrong)).isError(), wrong);
        }
    }

    @Test
    void anArrowHalfDone() {
        final TrueStep.State half = new TrueStep.State(Optional.of(new Truing(List.of(new Off(1.25, -2), Off.NONE, new Off(-0.5, 0.75)), 5)), 37.5F);
        assertEquals(half, TrueStep.State.CODEC.parse(NbtOps.INSTANCE, TrueStep.State.CODEC.encodeStart(NbtOps.INSTANCE, half).getOrThrow()).getOrThrow());
        final TrueStep.State none = new TrueStep.State(Optional.empty(), 0);
        assertEquals(none, TrueStep.State.CODEC.parse(NbtOps.INSTANCE, TrueStep.State.CODEC.encodeStart(NbtOps.INSTANCE, none).getOrThrow()).getOrThrow());
    }

    @Test
    void anImpossibleArrowIsRefusedAndNeverThrows() {
        for (final String wrong : List.of("{\"arrow\":{\"parts\":[],\"taps\":0}}", "{\"arrow\":{\"parts\":[{\"up\":0,\"side\":0},{\"up\":0,\"side\":0},{\"up\":0,\"side\":0}],\"taps\":-1}}")) {
            assertTrue(TrueStep.State.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(wrong)).isError(), wrong);
        }
    }
}
