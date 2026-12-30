package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.13.0: a body in a scene (suite/heddle/docs/scenes-cell-bodies.md): its forms, the guide's shape, the scene's caps and pick keys. */
class BodyFormsTest {

    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final TargetIdentity BLOB = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "block_blob"), OVERWORLD,
            new TargetId.AtBlock(new BlockPos(10, 20, 30)));
    private static final Anchor TOP = new Anchor.Face(new BlockPos(10, 19, 30), Direction.UP, 0.5F, 0.5F);
    private static final PickInput HOLD = new PickInput(java.util.Set.of(PickButton.ATTACK), PickMode.HOLD);

    private static Drawing.Body log(final String key, final boolean pick) {
        final CellGrid g = CellGrid.full(16, 16, 32, 16);
        g.remove(IntList.of(0, 1, 2));
        final CellGrid staff = CellGrid.empty(16, 16, 32, 16);
        staff.add(IntList.of(g.index(8, 10, 8), g.index(8, 11, 8)));
        return new Drawing.Body(key, TOP, PropPose.DEFAULT, g.snapshot(), Optional.of(staff.mask()), BodyLook.STRIPPED_OAK,
                pick ? Optional.of(HOLD) : Optional.empty());
    }

    @Test
    void aBodyRoundTripsThroughEveryForm() {
        final Drawing.Body b = log("workpiece", true);
        assertEquals(b, Drawing.CODEC.parse(NbtOps.INSTANCE, Drawing.CODEC.encodeStart(NbtOps.INSTANCE, b).getOrThrow()).getOrThrow());
        assertEquals(b, Drawing.CODEC.parse(JsonOps.INSTANCE, Drawing.CODEC.encodeStart(JsonOps.INSTANCE, b).getOrThrow()).getOrThrow());
        final ByteBuf buf = Unpooled.buffer();
        Drawing.STREAM_CODEC.encode(buf, b);
        assertEquals(3, buf.getByte(0), "type byte 3");
        assertEquals(b, Drawing.STREAM_CODEC.decode(buf));
        assertEquals("body", b.type());
        assertEquals(Layer.DECAL, b.layer(), "fixed");
    }

    @Test
    void aGuideOfAnotherShapeIsRefused() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        final CellMask small = CellGrid.empty(16, 16, 32, 16).mask();
        assertThrows(IllegalArgumentException.class, () -> new Drawing.Body("b", TOP, PropPose.DEFAULT, g.snapshot(), Optional.of(small),
                BodyLook.STRIPPED_OAK, Optional.empty()));
        final CellMask otherRes = CellGrid.empty(32, 16, 16, 16).mask();
        assertThrows(IllegalArgumentException.class, () -> new Drawing.Body("b", TOP, PropPose.DEFAULT, g.snapshot(), Optional.of(otherRes),
                BodyLook.STRIPPED_OAK, Optional.empty()));
    }

    @Test
    void aPickableBodyAtAFreePointIsRefused() {
        final CellGrid g = CellGrid.full(16, 4, 4, 4);
        final Anchor free = new Anchor.Point(OVERWORLD, new Vec3(1, 2, 3), Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> new Drawing.Body("b", free, PropPose.DEFAULT, g.snapshot(), Optional.empty(),
                BodyLook.STRIPPED_OAK, Optional.of(HOLD)));
        // the control: the same body, not pickable, may sit there
        new Drawing.Body("b", free, PropPose.DEFAULT, g.snapshot(), Optional.empty(), BodyLook.STRIPPED_OAK, Optional.empty());
    }

    @Test
    void aSceneHoldsAtMostFourBodiesAndAPickableBodysKeyIsAPickKey() {
        final Scene four = Scene.of(BLOB).withDrawings(List.of(log("a", false), log("b", false), log("c", false), log("d", false)));
        assertEquals(4, four.drawings().size());
        assertThrows(IllegalArgumentException.class, () -> Scene.of(BLOB).withDrawings(
                List.of(log("a", false), log("b", false), log("c", false), log("d", false), log("e", false))));
        final PickVolume volume = new PickVolume("workpiece", TOP, PropPose.DEFAULT, new PickShape.Box(new AABB(0, 0, 0, 1, 1, 1)), HOLD);
        assertThrows(IllegalArgumentException.class, () -> new Scene(BLOB, List.of(), List.of(log("workpiece", true)), List.of(volume), Optional.empty()),
                "a pickable body and a pick volume share a key");
        // the control: a body that is not pickable may share a volume's key
        assertTrue(new Scene(BLOB, List.of(), List.of(log("workpiece", false)), List.of(volume), Optional.empty()).drawing("workpiece").isPresent());
    }

    @Test
    void aLogsSceneIsAFewKibibytes() {
        final Scene s = Scene.of(BLOB).withDrawings(List.of(log("workpiece", true)));
        final ByteBuf b = Unpooled.buffer();
        Drawing.STREAM_CODEC.encode(b, s.drawings().get(0));
        // the cells and the guide are 1 KiB each
        assertTrue(b.readableBytes() > 2_048 && b.readableBytes() < 2_048 + 200, "sent size " + b.readableBytes());
    }
}
