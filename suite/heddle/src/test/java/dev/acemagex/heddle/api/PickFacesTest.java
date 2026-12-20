package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.16.0 (B-187): a pick shape over a set of block faces, for a trace along a vein's web (B-184's signature). */
class PickFacesTest {

    /** A web of n faces: the tops of a row of blocks, then the north faces of the same row. */
    private static List<BlockFace> web(final int n) {
        final List<BlockFace> out = new ArrayList<>();
        for (int i = 0; out.size() < n; i++) {
            out.add(new BlockFace(new BlockPos(100 + i, 64, -40), Direction.UP));
            if (out.size() < n) out.add(new BlockFace(new BlockPos(100 + i, 64, -40), Direction.NORTH));
        }
        return out;
    }

    @Test
    void theNearestFaceHitIsThePartAndItsOwnDirectionTheFace() {
        final PickShape.Faces s = new PickShape.Faces(web(120));
        // from above block 103's top, straight down: the top of x 103 is face index 6
        final Optional<ShapeHit> top = s.clip(new Vec3(103.25, 70, -39.75), new Vec3(103.25, 60, -39.75));
        assertTrue(top.isPresent());
        assertEquals(6, top.get().part());
        assertEquals(Direction.UP, top.get().face());
        assertEquals(65, top.get().point().y, 1e-9, "on the top face's plane, where the ray crosses it");
        // from the north, level with the block: the north face of x 105 is index 11
        final Optional<ShapeHit> side = s.clip(new Vec3(105.5, 64.5, -50), new Vec3(105.5, 64.5, -30));
        assertEquals(11, side.get().part());
        assertEquals(Direction.NORTH, side.get().face());
        // past the row: nothing
        assertTrue(s.clip(new Vec3(400.5, 70, -39.5), new Vec3(400.5, 60, -39.5)).isEmpty());
    }

    @Test
    void itsFrameIsTheWorldFarFromAnyOrigin() {
        // world coordinates far past the 64 blocks a box may reach from its frame: a face picks there all the same
        final PickShape.Faces far = new PickShape.Faces(List.of(new BlockFace(new BlockPos(29_000, 70, -12_345), Direction.EAST)));
        final Optional<ShapeHit> h = far.clip(new Vec3(29_005, 70.5, -12_344.5), new Vec3(28_995, 70.5, -12_344.5));
        assertTrue(h.isPresent());
        assertEquals(29_001, h.get().point().x, 1e-9, "on the east face's plane");
    }

    @Test
    void aSampleIsTheFaceHitExactNotTheVolumesAnchor() {
        // what the picker reports (Picker.facesAnchor, AnchorFrames.faceAnchor): the north face of x 105 hit at x 105.25, y 64.8
        final PickShape.Faces s = new PickShape.Faces(web(120));
        final ShapeHit h = s.clip(new Vec3(105.25, 64.8, -50), new Vec3(105.25, 64.8, -30)).orElseThrow();
        final BlockFace face = s.faces().get(h.part());
        final Anchor.Face at = AnchorFrames.faceAnchor(face.pos(), face.face(), h.point());
        assertEquals(new BlockPos(105, 64, -40), at.pos(), "the block of the face hit, not the volume's anchor block");
        assertEquals(Direction.NORTH, at.face());
        assertEquals(0.75F, at.u(), 1e-6F, "north: u runs from the east edge");
        assertEquals(0.2F, at.v(), 1e-6F, "v runs down from the top");
        // and back: the anchor's point lies on the face, where the ray crossed it
        final Vec3 back = Vec3.atLowerCornerOf(at.pos()).add(at.local());
        assertEquals(105.25, back.x, 1e-6);
        assertEquals(64.8, back.y, 1e-6);
        assertEquals(-40, back.z, 1e-6);
    }

    @Test
    void itHoldsOneTo512FacesAndKeepsItsOwnCopy() {
        assertThrows(IllegalArgumentException.class, () -> new PickShape.Faces(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new PickShape.Faces(web(PickShape.Faces.MAX + 1)));
        final List<BlockFace> mine = new ArrayList<>(web(3));
        final PickShape.Faces s = new PickShape.Faces(mine);
        mine.clear();
        assertEquals(3, s.faces().size());
        assertEquals(PickShape.Faces.MAX, new PickShape.Faces(web(PickShape.Faces.MAX)).faces().size(), "exactly the cap passes");
        assertTrue(s.outline().isEmpty(), "no box outline: its caller draws its own");
        assertEquals("faces", s.type());
    }

    @Test
    void itsStoredAndSentFormsComeBackEqual() {
        final PickShape.Faces s = new PickShape.Faces(web(PickShape.Faces.MAX));
        final ByteBuf b = Unpooled.buffer();
        PickShape.STREAM_CODEC.encode(b, s);
        assertEquals(3, b.getByte(0), "type byte 3");
        assertEquals(s, PickShape.STREAM_CODEC.decode(b));
        assertEquals(0, b.readableBytes(), "read to the end");
        final var json = PickShape.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow();
        assertEquals("faces", json.getAsJsonObject().get("type").getAsString());
        assertEquals(s, PickShape.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        // the older shapes still read as before (the control)
        final PickShape box = new PickShape.Box(new net.minecraft.world.phys.AABB(0, 0, 0, 1, 1, 1));
        final ByteBuf c = Unpooled.buffer();
        PickShape.STREAM_CODEC.encode(c, box);
        assertEquals(0, c.getByte(0));
        assertEquals(box, PickShape.STREAM_CODEC.decode(c));
    }

    @Test
    void aSentListPastTheCapIsRefused() {
        final ByteBuf b = Unpooled.buffer();
        b.writeByte(3);
        net.minecraft.network.VarInt.write(b, PickShape.Faces.MAX + 1);
        assertThrows(RuntimeException.class, () -> PickShape.STREAM_CODEC.decode(b));
        final ByteBuf bad = Unpooled.buffer();
        bad.writeByte(3);
        net.minecraft.network.VarInt.write(bad, 1);
        BlockPos.STREAM_CODEC.encode(bad, BlockPos.ZERO);
        bad.writeByte(9);
        assertThrows(RuntimeException.class, () -> PickShape.STREAM_CODEC.decode(bad), "a face byte past 5");
    }
}
