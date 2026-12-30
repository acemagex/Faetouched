package dev.acemagex.heddle.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The unused right-click's payload and settings without the game (suite/heddle/docs/zone-watches-and-input.md): the payload's round
 * trip with notes (one long each since 0.9.0, extremes included), its limit of 16 notes, and the settings' wire form. The client's fresh flag is FreshPressTest; the
 * server's checks are test-world rows (they need a player).
 */
class UnusedUseTest {

    private static final ResourceLocation KNACK = ResourceLocation.fromNamespaceAndPath("heddle", "test_note");

    @Test
    void thePayloadRoundTrips() {
        final ResourceLocation low = ResourceLocation.fromNamespaceAndPath("heddle", "low");
        final ResourceLocation high = ResourceLocation.fromNamespaceAndPath("heddle", "high");
        final UnusedUsePayload p = new UnusedUsePayload(UnusedUsePayload.Kind.BLOCK, new BlockPos(3, 64, -2), Direction.NORTH, new Vec3(3.5, 64.2, -1.99), 0, 4, true,
                Map.of(KNACK, 0x1234_5678_9abc_def0L, low, Long.MIN_VALUE, high, Long.MAX_VALUE));
        final ByteBuf buf = Unpooled.buffer();
        UnusedUsePayload.STREAM_CODEC.encode(buf, p);
        final UnusedUsePayload back = UnusedUsePayload.STREAM_CODEC.decode(buf);
        assertEquals(p.kind(), back.kind());
        assertEquals(p.pos(), back.pos());
        assertEquals(p.face(), back.face());
        assertEquals(p.location(), back.location());
        assertEquals(4, back.slot());
        assertTrue(back.whileMining());
        assertEquals(p.notes(), back.notes(), "every note comes back whole, the sign bit and both halves included");
        assertEquals(Long.MIN_VALUE, back.notes().get(low));
        assertFalse(buf.isReadable(), "nothing left over");
    }

    @Test
    void sixteenNotesTravelAndSeventeenAreRefused() {
        assertEquals(16, UnusedUsePayload.MAX_NOTES, "the contract's cap");
        final Map<ResourceLocation, Long> notes = new LinkedHashMap<>();
        for (int i = 0; i < UnusedUsePayload.MAX_NOTES; i++) notes.put(ResourceLocation.fromNamespaceAndPath("heddle", "n" + i), (long) i);
        final ByteBuf ok = Unpooled.buffer();
        UnusedUsePayload.STREAM_CODEC.encode(ok, new UnusedUsePayload(UnusedUsePayload.Kind.MISS, BlockPos.ZERO, Direction.UP, Vec3.ZERO, 0, 0, false, notes));
        assertEquals(notes, UnusedUsePayload.STREAM_CODEC.decode(ok).notes(), "16 notes is the most, and allowed");
        notes.put(ResourceLocation.fromNamespaceAndPath("heddle", "n16"), 16L);
        final ByteBuf buf = Unpooled.buffer();
        UnusedUsePayload.STREAM_CODEC.encode(buf, new UnusedUsePayload(UnusedUsePayload.Kind.MISS, BlockPos.ZERO, Direction.UP, Vec3.ZERO, 0, 0, false, notes));
        assertThrows(IllegalArgumentException.class, () -> UnusedUsePayload.STREAM_CODEC.decode(buf));
    }

    @Test
    void aNoteIsEightBytesAfterItsId() {
        final ByteBuf b = Unpooled.buffer();
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        buf.writeEnum(UnusedUsePayload.Kind.MISS);
        buf.writeBlockPos(BlockPos.ZERO);
        buf.writeEnum(Direction.UP);
        buf.writeDouble(0);
        buf.writeDouble(0);
        buf.writeDouble(0);
        buf.writeVarInt(0);
        buf.writeVarInt(0);
        buf.writeBoolean(false);
        buf.writeVarInt(1);
        buf.writeResourceLocation(KNACK);
        buf.writeLong(-7L);
        final UnusedUsePayload back = UnusedUsePayload.STREAM_CODEC.decode(b);
        assertEquals(Map.of(KNACK, -7L), back.notes());
        assertFalse(b.isReadable(), "nothing left over: a note is its ID and 8 bytes");
    }

    @Test
    void theSettingsTravel() {
        final ByteBuf buf = Unpooled.buffer();
        InputSettings.STREAM_CODEC.encode(buf, new InputSettings(false, true));
        assertEquals(new InputSettings(false, true), InputSettings.STREAM_CODEC.decode(buf));
        assertTrue(InputSettings.DEFAULT.whileMining(), "the contract's pick for open question 1");
        assertFalse(InputSettings.DEFAULT.neverWhileSneaking(), "the contract's pick (a) for open question 2");
    }
}
