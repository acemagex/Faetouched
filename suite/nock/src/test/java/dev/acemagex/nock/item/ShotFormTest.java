package dev.acemagex.nock.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.nock.rules.Shot;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** A finished bow's component: saved, sent and read back whole, and a wrong one refused. */
class ShotFormTest {

    private static final Shot SHOT = new Shot(1.0466129, 0.7712345);

    @Test
    void savedSentAndReadBack() {
        assertEquals(SHOT, ShotForm.CODEC.parse(JsonOps.INSTANCE, ShotForm.CODEC.encodeStart(JsonOps.INSTANCE, SHOT).getOrThrow()).getOrThrow());
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        ShotForm.STREAM_CODEC.encode(buf, SHOT);
        assertEquals(SHOT, ShotForm.STREAM_CODEC.decode(buf));
    }

    @Test
    void aWrongOneIsRefusedAndNeverThrows() {
        for (final String wrong : List.of("{}", "{\"weight\":1}", "{\"weight\":0,\"trueness\":0.5}", "{\"weight\":1,\"trueness\":2}")) {
            assertTrue(ShotForm.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(wrong)).isError(), wrong);
        }
    }
}
