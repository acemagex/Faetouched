package dev.acemagex.helve.surface;

import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Part;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** What Heddle would refuse on every client nearby is refused on the server, as the part is made. */
class PartLimitsTest {

    @Test
    void aPartFarFromItsSurfaceIsRefused() {
        Part.at("near", new Vec3(15, 0, 0), 1, 1);
        assertThrows(IllegalArgumentException.class, () -> Part.at("far", new Vec3(16, 0, 0), 1, 1));
        assertThrows(IllegalArgumentException.class, () -> Part.at("nowhere", new Vec3(Double.NaN, 0, 0), 1, 1));
        final PropPose far = new PropPose(new Vec3(0, 20, 0), new Vector3f(), 1, Vec3.ZERO);
        assertThrows(IllegalArgumentException.class, () -> Part.at("posed", Vec3.ZERO, 1, 1).posed(far));
    }

    @Test
    void anArrowIsWideEnoughToDraw() {
        Part.at("arrow", Vec3.ZERO, 0.3, 0.3).asArrow();
        assertThrows(IllegalArgumentException.class, () -> Part.at("thin", Vec3.ZERO, 0, 0.3).asArrow());
        assertThrows(IllegalArgumentException.class, () -> Part.at("wide", Vec3.ZERO, 14, 0.3).asArrow());
    }
}
