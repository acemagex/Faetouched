package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.35.0: a weave (suite/heddle/docs/scenes-weaves.md): its forms, what it refuses and the scene's cap. */
class WeaveFormsTest {

    private static final Anchor TOP = new Anchor.Face(new BlockPos(1, 2, 3), Direction.UP, 0.5F, 0.5F);
    private static final List<ResourceLocation> MODELS = List.of(ResourceLocation.parse("test:heddle_prop/open"), ResourceLocation.parse("test:heddle_prop/closed"));

    private static Drawing.Weave weave(final String key, final Anchor at, final int columns, final int... places) {
        final byte[] b = new byte[places.length];
        for (int i = 0; i < b.length; i++) b[i] = (byte) places[i];
        return Drawing.Weave.flat(key, at, columns, 0.1F, 0.5F, MODELS, b);
    }

    @Test
    void itRoundTripsThroughEveryForm() {
        final Drawing.Weave w = weave("sheet", TOP, 3, 0, 1, -1, 1, 1, 0);
        assertEquals(w, Drawing.CODEC.parse(NbtOps.INSTANCE, Drawing.CODEC.encodeStart(NbtOps.INSTANCE, w).getOrThrow()).getOrThrow());
        assertEquals(w, Drawing.CODEC.parse(JsonOps.INSTANCE, Drawing.CODEC.encodeStart(JsonOps.INSTANCE, w).getOrThrow()).getOrThrow());
        final ByteBuf buf = Unpooled.buffer();
        Drawing.STREAM_CODEC.encode(buf, w);
        assertEquals(5, buf.getByte(0), "type byte 5");
        assertEquals(w, Drawing.STREAM_CODEC.decode(buf));
        assertEquals("weave", w.type());
        assertEquals(2, w.rows());
        assertEquals(-1, w.place(2, 0));
        assertEquals(new Vec3(1.5, 0, 1), w.pose().pivot(), "its middle on the anchor");
    }

    @Test
    void itIsItsPlacesToo() {
        final Drawing.Weave w = weave("sheet", TOP, 2, 0, 0, 0, 0);
        final Drawing.Weave other = w.withPlaces(new byte[] {0, 0, 1, 0});
        assertNotEquals(w, other);
        assertTrue(w.sameCloth(other));
        assertFalse(w.sameCloth(weave("sheet", TOP, 1, 0, 0, 0, 0)));
        w.places()[0] = 1;
        assertEquals(0, w.place(0, 0), "what it hands out is a copy");
    }

    @Test
    void whatItCannotShowIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> weave("w", TOP, 3, 0, 0, 0, 0), "a row not whole");
        assertThrows(IllegalArgumentException.class, () -> weave("w", TOP, 1), "no place");
        assertThrows(IllegalArgumentException.class, () -> weave("w", TOP, 1, 2), "a model it does not have");
        assertThrows(IllegalArgumentException.class, () -> weave("w", TOP, 1, -2));
        assertThrows(IllegalArgumentException.class, () -> weave("w", TOP, 1, new int[65]), "too many rows");
        assertThrows(IllegalArgumentException.class, () -> weave("w", TOP, 64, new int[64 * 17]), "too many places");
        assertThrows(IllegalArgumentException.class, () -> weave("w", new Anchor.EntityPoint(new UUID(1, 2), -1, Vec3.ZERO, new Vec3(0, 1, 0)), 1, 0));
        assertEquals(1024, weave("w", TOP, 64, new int[1024]).places().length);
    }

    @Test
    void aSceneHoldsAtMostEight() {
        final Scene scene = Scene.of(TargetIdentity.of(ResourceLocation.parse("test:t"),
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new TargetId.AtBlock(BlockPos.ZERO)));
        final List<Drawing> eight = new ArrayList<>();
        for (int i = 0; i < 8; i++) eight.add(weave("w" + i, TOP, 1, 0));
        assertEquals(8, scene.withDrawings(eight).drawings().size());
        eight.add(weave("w8", TOP, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> scene.withDrawings(eight));
    }
}
