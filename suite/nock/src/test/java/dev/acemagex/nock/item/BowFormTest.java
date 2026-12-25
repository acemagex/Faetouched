package dev.acemagex.nock.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Limbs;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** The bow's component: saved, sent and read back whole, to the last bit of its limbs, and a wrong one refused. */
class BowFormTest {

    private static final Bow WORKED = new Bow(new Limbs(List.of(1.0123456789012345, 1.1, 1.9, 0.4, 1.0, 1.3, 2.2, 0.7)), 3, 41);

    private static DataResult<Bow> read(final String json) {
        return BowForm.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void savedAndReadBack() {
        assertEquals(WORKED, BowForm.CODEC.parse(JsonOps.INSTANCE, BowForm.CODEC.encodeStart(JsonOps.INSTANCE, WORKED).getOrThrow()).getOrThrow());
    }

    @Test
    void sentAndReadBack() {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        BowForm.STREAM_CODEC.encode(buf, WORKED);
        assertEquals(WORKED, BowForm.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void aNewBowNeedsOnlyItsLimbs() {
        assertEquals(new Bow(new Limbs(List.of(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0)), 0, 0), read("{\"limbs\":[1,1,1,1,1,1,1,1]}").getOrThrow());
    }

    @Test
    void aWrongOneIsRefusedAndNeverThrows() {
        for (final String wrong : List.of("{}", "{\"limbs\":[1,1,1]}", "{\"limbs\":[1,1,1,1,1,1,1,0]}", "{\"limbs\":[1,1,1,1,1,1,1,1],\"notch\":-1}", "{\"limbs\":[1,1,1,1,1,1,1,1],\"strokes\":-2}")) {
            assertTrue(read(wrong).isError(), wrong);
        }
    }
}
