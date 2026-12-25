package dev.acemagex.stint.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickSpec;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.23.0: where a hammer strikes a prop: on the prop's own shape when it has one, else close round where it stands. */
class StruckShapeTest {

    private static final PickInput BLOW = PickInput.click(PickButton.ATTACK);
    private static final PropLine PLAIN = PropLine.of("a", new PropModel.Model(ResourceLocation.parse("mypack:heddle_prop/wedge")),
            new Anchor.Face(BlockPos.ZERO, Direction.NORTH, 0.5F, 0.5F), PropPose.DEFAULT, "");

    private static PropLine posed(final PropPose pose) {
        return PropLine.of("a", PLAIN.model(), PLAIN.at(), pose, "");
    }

    @Test
    void aPropIsStruckCloseRoundWhereItStands() {
        final PropLine sunk = posed(PropPose.DEFAULT.withOffset(new Vec3(0, -0.35, 0)).withScale(0.5F));
        final PickVolume v = HammerClient.struck(sunk, BLOW).orElseThrow();
        assertEquals(new PickShape.Box(new AABB(0.4, 0, 0.4, 0.6, 0.42, 0.6)), v.shape());
        assertEquals(PropPose.DEFAULT, v.pose(), "on its face, however deep it sits");
        assertEquals(sunk.at(), v.at());
    }

    @Test
    void aPropWithAShapeOfItsOwnIsStruckThereAsItIsPosed() {
        final PickShape own = new PickShape.Box(new AABB(0.45, 0, 0.45, 0.55, 0.3, 0.55));
        final PropPose askew = new PropPose(new Vec3(0.1, -0.3, 0), new Vector3f(0, 30, 10), 0.5F, new Vec3(0.5, 0, 0.5));
        final PickVolume v = HammerClient.struck(posed(askew).withPick(new PickSpec(own, PickInput.click(PickButton.USE))), BLOW).orElseThrow();
        assertEquals(own, v.shape());
        assertEquals(askew, v.pose(), "Heddle has a prop's shape follow its pose");
        assertEquals(BLOW, v.input(), "the hammer says which button strikes");
    }

    /** One that cannot be struck leaves the others of its record to be struck. */
    @Test
    void aPropAtAFreePointIsNotStruck() {
        assertTrue(HammerClient.struck(PropLine.of("a", PLAIN.model(), new Anchor.Point(Level.OVERWORLD, new Vec3(1, 2, 3), Optional.empty()), PropPose.DEFAULT, ""), BLOW).isEmpty());
    }
}
