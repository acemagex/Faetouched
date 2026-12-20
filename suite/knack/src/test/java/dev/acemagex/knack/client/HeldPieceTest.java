package dev.acemagex.knack.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import org.junit.jupiter.api.Test;

/** The HUD piece's clean-up after an element throws: only its own entry is ever popped. */
class HeldPieceTest {

    @Test
    void anElementThatKeptToItselfIsPoppedAndDrawingGoesOn() {
        final PoseStack pose = new PoseStack();
        pose.pushPose();                        // Heddle's entry, below Knack's
        final PoseStack.Pose below = pose.last();
        pose.pushPose();
        final PoseStack.Pose ours = pose.last();
        assertTrue(HeldPiece.restore(pose, ours));
        assertSame(below, pose.last());
    }

    @Test
    void extraPushesAreLeftToHeddle() {
        final PoseStack pose = new PoseStack();
        pose.pushPose();
        pose.pushPose();
        final PoseStack.Pose ours = pose.last();
        pose.pushPose();                        // the element pushed and threw before popping
        final PoseStack.Pose extra = pose.last();
        assertFalse(HeldPiece.restore(pose, ours), "stop drawing this frame");
        assertSame(extra, pose.last(), "nothing popped: Heddle's HudLayer cleans up");
    }

    @Test
    void entriesPoppedTooFarAreLeftToHeddle() {
        final PoseStack pose = new PoseStack();
        pose.pushPose();
        final PoseStack.Pose below = pose.last();
        pose.pushPose();
        final PoseStack.Pose ours = pose.last();
        pose.popPose();                         // the element popped its own entry
        pose.popPose();                         // and one below it, then threw
        final PoseStack.Pose now = pose.last();
        assertFalse(HeldPiece.restore(pose, ours));
        assertSame(now, pose.last(), "nothing more popped");
        assertTrue(now != below);
    }
}
