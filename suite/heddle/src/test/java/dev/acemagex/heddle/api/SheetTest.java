package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A bent sheet (0.34.0): where a ray meets it, the place over a point of its plan, and its stored and sent forms. */
class SheetTest {

    /** A roof along z, 1 block wide and long about its middle: as high as it is far from its ridge, down. */
    private static final Sheet ROOF = Sheet.of(8, 8, 0.02, (u, v) -> new Vec3(u - 0.5, -Math.abs(u - 0.5), v - 0.5));

    @Test
    void aRayMeetsTheSideItComesTo() {
        final PickShape.Surface s = new PickShape.Surface(ROOF);
        final ShapeHit down = s.clip(new Vec3(0.3, 1, 0.1), new Vec3(0.3, -1, 0.1)).orElseThrow();
        assertEquals(-0.3, down.point().y, 1e-6);
        assertEquals((1 + 0.3) / 2, down.fraction(), 1e-6);
        // level, from the east: the east side of the roof, though the west one lies behind it
        final ShapeHit east = s.clip(new Vec3(2, -0.2, 0), new Vec3(-2, -0.2, 0)).orElseThrow();
        assertEquals(0.2, east.point().x, 1e-6);
        assertTrue(east.face() == Direction.EAST || east.face() == Direction.UP);
        // from under it: its underside
        final ShapeHit up = s.clip(new Vec3(0.3, -2, 0.1), new Vec3(0.3, 1, 0.1)).orElseThrow();
        assertEquals(-0.3, up.point().y, 1e-6);
        assertTrue(up.face() == Direction.DOWN || up.face() == Direction.WEST);
        assertEquals(Optional.empty(), s.clip(new Vec3(0.6, 1, 0), new Vec3(0.6, -1, 0)), "beside it");
        assertEquals(Optional.empty(), s.clip(new Vec3(0.3, 1, 0), new Vec3(0.3, 0, 0)), "too short to reach it");
    }

    @Test
    void noRayFallsThroughASeam() {
        for (int i = 0; i <= 40; i++) {
            for (int j = 0; j <= 40; j++) {
                final double x = (i / 40.0 - 0.5) * 0.999, z = (j / 40.0 - 0.5) * 0.999;
                assertTrue(new PickShape.Surface(ROOF).clip(new Vec3(x, 1, z), new Vec3(x, -1, z)).isPresent(), x + ", " + z);
                assertEquals(-Math.abs(x), ROOF.at(x, z).orElseThrow().point().y, 1e-6);
            }
        }
        assertEquals(Optional.empty(), ROOF.at(0.51, 0));
    }

    @Test
    void itFacesUpAndAwayFromItsRidge() {
        final Vec3 n = ROOF.at(0.3, 0).orElseThrow().normal();
        assertEquals(Math.sqrt(0.5), n.x, 1e-6);
        assertEquals(Math.sqrt(0.5), n.y, 1e-6);
    }

    @Test
    void itIsKeptAndSentWhole() {
        final PickShape shape = new PickShape.Surface(ROOF);
        final JsonElement json = PickShape.CODEC.encodeStart(JsonOps.INSTANCE, shape).getOrThrow();
        assertEquals(shape, PickShape.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        final ByteBuf buf = Unpooled.buffer();
        PickShape.STREAM_CODEC.encode(buf, shape);
        assertEquals(shape, PickShape.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
        assertNotEquals(shape, new PickShape.Surface(ROOF.toward(Sheet.of(8, 8, 0.02, (u, v) -> new Vec3(u, 0, v)), 0.5)));
        assertTrue(Sheet.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"across\":2,\"along\":2,\"points\":[0,0,0,1,0,0,0,0,1,1,0,1]}")).isError(), "too few points for its squares");
        assertThrows(IllegalArgumentException.class, () -> Sheet.of(33, 2, 0, (u, v) -> Vec3.ZERO));
        assertThrows(IllegalArgumentException.class, () -> Sheet.of(2, 2, 0, (u, v) -> new Vec3(Double.NaN, 0, 0)));
    }
}
