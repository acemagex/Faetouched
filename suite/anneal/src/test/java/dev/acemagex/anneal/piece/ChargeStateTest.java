package dev.acemagex.anneal.piece;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.serialization.JsonOps;
import dev.acemagex.anneal.rules.Charge;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A half-smelted charge, saved, sent and read back whole: its mistakes and how its next layers draw go with it. */
class ChargeStateTest {

    private static final ChargeState HALF = new ChargeState(ResourceLocation.parse("anneal:bog_iron"), new Charge(2, 1, 2, 137, 537, 44, 21, -8_123_456_789_012_345L));

    @Test
    void savedAndReadBack() {
        assertEquals(HALF, ChargeState.CODEC.parse(JsonOps.INSTANCE, ChargeState.CODEC.encodeStart(JsonOps.INSTANCE, HALF).getOrThrow()).getOrThrow());
    }

    @Test
    void sentAndReadBack() {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        ChargeState.STREAM_CODEC.encode(buf, HALF);
        assertEquals(HALF, ChargeState.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void freshOreIsSavedShort() {
        final Charge fresh = Charge.of(3, 0);
        assertEquals("{\"ore\":3}", ChargeState.CHARGE.encodeStart(JsonOps.INSTANCE, fresh).getOrThrow().toString());
        assertEquals(fresh, ChargeState.CHARGE.parse(JsonOps.INSTANCE, ChargeState.CHARGE.encodeStart(JsonOps.INSTANCE, fresh).getOrThrow()).getOrThrow());
    }
}
