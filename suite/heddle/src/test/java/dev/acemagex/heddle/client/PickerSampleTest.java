package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.ShapeHit;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.SceneListener;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

/** A hit on a volume that rides an entity, told later: in the frame the entity had when it was hit, with no world to look in. */
class PickerSampleTest {

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("heddle", "saddle");
    private static final UUID HORSE = new UUID(1, 2);
    /** The horse stands at 10 64 10 with its front to the east: its own south is the world's east. */
    private static final AnchorFrame.Frame TURNED = new AnchorFrame.Frame(new Vec3(10, 64, 10), new Quaternionf().rotationY((float) Math.toRadians(90)));

    /** A box on the horse's third part, hit on its east side one block up and one block out. */
    private static Picker.Target hit(final AnchorFrame.Frame entity) {
        final SceneService scenes = new SceneService();
        scenes.register(ID, new SceneListener() { });
        final SceneService.Shown scene = (SceneService.Shown) scenes.put(ID,
                new Scene(TargetIdentity.ofEntity(ID, HORSE), List.of(), List.of(), List.of(), Optional.empty()));
        return new Picker.Target(scene, "saddle", PickInput.click(PickButton.USE), new Anchor.EntityPoint(HORSE, 2, Vec3.ZERO, new Vec3(0, 1, 0)),
                TURNED, 1F, Vec3.ZERO, new PickShape.Box(new AABB(0, 0, 0, 1, 1, 1)), new ShapeHit(new Vec3(0, 1, 1), Direction.SOUTH, 0, 1.0),
                new Vec3(11, 65, 10), new Vec3(1, 0, 0), 2, entity, null);
    }

    private static void near(final Vec3 want, final Vec3 is) {
        assertTrue(want.distanceTo(is) < 1e-5, want + " and not " + is);
    }

    @Test
    void aHitOnAnEntityIsToldInTheFrameItWasFoundIn() {
        final PickSample s = Picker.sample(hit(TURNED), 40);
        final Anchor.EntityPoint at = assertInstanceOf(Anchor.EntityPoint.class, s.at().orElseThrow());
        assertEquals(HORSE, at.uuid());
        assertEquals(2, at.part());
        near(new Vec3(0, 1, 1), at.local());
        near(new Vec3(0, 0, 1), at.normal());
        assertEquals(40, s.millis());
    }

    @Test
    void aHitOnAnEntityThatWasGoneIsAMiss() {
        assertTrue(Picker.sample(hit(null), 0).at().isEmpty());
    }
}
