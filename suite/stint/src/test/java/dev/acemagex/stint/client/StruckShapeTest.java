package dev.acemagex.stint.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickSpec;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/** 0.17.0: where a hammer strikes a prop: on the prop's own shape when it has one, else close round where it stands. */
class StruckShapeTest {

    private static final PropLine PLAIN = PropLine.of("a", new PropModel.Model(ResourceLocation.parse("mypack:heddle_prop/wedge")),
            new Anchor.Face(BlockPos.ZERO, Direction.NORTH, 0.5F, 0.5F), PropPose.DEFAULT, "");

    @Test
    void aPropIsStruckCloseRoundWhereItStands() {
        assertEquals(new PickShape.Box(new AABB(0.4, 0, 0.4, 0.6, 0.42, 0.6)), HammerClient.shape(PLAIN));
    }

    @Test
    void aPropWithAShapeOfItsOwnIsStruckThere() {
        final PickShape own = new PickShape.Box(new AABB(0.45, -0.3, 0.45, 0.55, 0, 0.55));
        assertEquals(own, HammerClient.shape(PLAIN.withPick(new PickSpec(own, PickInput.click(PickButton.ATTACK)))));
    }
}
