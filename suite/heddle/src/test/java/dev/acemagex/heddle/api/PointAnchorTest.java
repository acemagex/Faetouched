package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The free point (H-C1, 0.11.0, api-sketch-0.11.md, section 3): its forms, its frame, and 0.10.0's forms unchanged. */
class PointAnchorTest {

    private static final ResourceKey<Level> NETHER = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("the_nether"));

    private static byte[] sent(final Anchor a) {
        final ByteBuf b = Unpooled.buffer();
        Anchor.STREAM_CODEC.encode(b, a);
        final byte[] out = new byte[b.readableBytes()];
        b.readBytes(out);
        return out;
    }

    private static Anchor read(final byte[] bytes) {
        return Anchor.STREAM_CODEC.decode(Unpooled.wrappedBuffer(bytes));
    }

    @Test
    void aPointRoundTripsInBothFormsWithTypeByteThree() {
        final Anchor.Point bare = new Anchor.Point(NETHER, new Vec3(1.5, -12.25, 300));
        final Anchor.Point normal = new Anchor.Point(NETHER, new Vec3(0, 64, 0), Optional.of(new Vec3(0, 0, 2)));
        assertEquals(new Vec3(0, 0, 1), normal.normal().get(), "the normal is kept as a unit vector");
        for (final Anchor.Point p : new Anchor.Point[] {bare, normal}) {
            final byte[] bytes = sent(p);
            assertEquals(3, bytes[0], "type byte 3");
            assertEquals(Anchor.FORMAT, bytes[1]);
            assertEquals(p, read(bytes));
            final var json = Anchor.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow();
            assertEquals("point", json.getAsJsonObject().get("type").getAsString());
            assertEquals(p, Anchor.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        }
        final JsonObject stored = JsonParser.parseString("{\"type\":\"point\",\"dimension\":\"minecraft:the_nether\",\"pos\":[1,2,3]}").getAsJsonObject();
        assertEquals(new Anchor.Point(NETHER, new Vec3(1, 2, 3)), Anchor.CODEC.parse(JsonOps.INSTANCE, stored).getOrThrow(), "a missing format reads as 1");
    }

    @Test
    void anUnknownTagIsStillRefusedByName() {
        final JsonObject o = JsonParser.parseString("{\"type\":\"line\",\"pos\":[1,2,3]}").getAsJsonObject();
        final String error = Anchor.CODEC.parse(JsonOps.INSTANCE, o).error().orElseThrow().message();
        assertTrue(error.contains("unknown anchor type line"), error);
    }

    @Test
    void zeroTenFormsAreUnchangedByteForByte() {
        // 0.10.0's layout, written out by hand: type, format, then the fields
        final Anchor.Face face = new Anchor.Face(new BlockPos(1, 2, 3), Direction.NORTH, 0.5F, 0.25F);
        final ByteBuf f = Unpooled.buffer();
        f.writeByte(0).writeByte(1).writeLong(new BlockPos(1, 2, 3).asLong()).writeByte(Direction.NORTH.get3DDataValue()).writeFloat(0.5F).writeFloat(0.25F);
        assertArrayEquals(bytes(f), sent(face));
        final Anchor.ZonePoint zone = new Anchor.ZonePoint(new Vec3(1, 2, 3), Direction.UP);
        final ByteBuf z = Unpooled.buffer();
        z.writeByte(1).writeByte(1).writeDouble(1).writeDouble(2).writeDouble(3).writeByte(Direction.UP.get3DDataValue());
        assertArrayEquals(bytes(z), sent(zone));
        final UUID u = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
        final Anchor.EntityPoint entity = new Anchor.EntityPoint(u, -1, new Vec3(0, 1, 0), new Vec3(0, 0, 1));
        final ByteBuf e = Unpooled.buffer();
        e.writeByte(2).writeByte(1).writeLong(u.getMostSignificantBits()).writeLong(u.getLeastSignificantBits()).writeByte(0)
                .writeDouble(0).writeDouble(1).writeDouble(0).writeDouble(0).writeDouble(0).writeDouble(1);
        assertArrayEquals(bytes(e), sent(entity));
    }

    private static byte[] bytes(final ByteBuf b) {
        final byte[] out = new byte[b.readableBytes()];
        b.readBytes(out);
        return out;
    }

    @Test
    void aPointsFrameIsAtItsPositionTurnedToItsNormal() {
        final Anchor.Point up = new Anchor.Point(NETHER, new Vec3(4, 5, 6));
        final AnchorFrame.Frame f = AnchorFrames.of(up);
        assertEquals(new Vec3(4, 5, 6), f.origin());
        final Vec3 n = AnchorFrames.directionToWorld(f, new Vec3(0, 1, 0));
        assertTrue(n.distanceTo(new Vec3(0, 1, 0)) < 1e-5, "no normal: up, " + n);
        final AnchorFrame.Frame east = AnchorFrames.of(new Anchor.Point(NETHER, Vec3.ZERO, Optional.of(new Vec3(1, 0, 0))));
        final Vec3 ne = AnchorFrames.directionToWorld(east, new Vec3(0, 1, 0));
        assertTrue(ne.distanceTo(new Vec3(1, 0, 0)) < 1e-5, "the frame's y is the normal, " + ne);
    }

    @Test
    void aPointIsRefusedWhereAPickWouldCarryIt() {
        final Anchor.Point p = new Anchor.Point(NETHER, Vec3.ZERO);
        assertFalse(PickSample.fits(p));
        assertThrows(IllegalArgumentException.class, () -> new PickVolume("v", p, PropPose.DEFAULT,
                new PickShape.Box(new net.minecraft.world.phys.AABB(0, 0, 0, 1, 1, 1)), PickInput.click(PickButton.USE)));
        assertThrows(IllegalArgumentException.class, () -> new Anchor.Point(NETHER, Vec3.ZERO, Optional.of(Vec3.ZERO)), "a zero normal");
        assertThrows(IllegalArgumentException.class, () -> new Anchor.Point(NETHER, new Vec3(Double.NaN, 0, 0)), "a position not finite");
    }

    /** A stored point its constructor refuses is a codec error (a bad file or save is reported), never an exception out of the codec. */
    @Test
    void aBadStoredPointIsAnErrorNotAThrow() {
        for (final String bad : new String[] {
                "{\"type\":\"point\",\"dimension\":\"minecraft:the_nether\",\"pos\":[1,2,3],\"normal\":[0,0,0]}",
                "{\"type\":\"point\",\"dimension\":\"minecraft:the_nether\",\"pos\":[1e999,2,3]}"}) {
            final var read = Anchor.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(bad));
            assertTrue(read.error().isPresent(), bad);
        }
    }
}
