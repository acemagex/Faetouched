package dev.acemagex.stint.client.golem;

import dev.acemagex.stint.golem.Fares.Stance;
import dev.acemagex.stint.golem.Golem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** The game's own body, put into a golem's stances by code: placeholders until it has clips of its own. */
final class GolemModel extends HumanoidModel<Golem> {

    /** So many ticks from one stance to the next. */
    private static final float BLEND = 10;
    /** From the hips to the neck, in pixels. */
    private static final float BACK = 12;

    /** Angles in radians: how far it bends forward at the hips, then head and arms, which do not follow the back. */
    private record Pose(float lean, float headX, float headY, float headZ, float rightX, float rightY, float rightZ, float leftX, float leftY, float leftZ) {

        Pose towards(final Pose to, final float t) {
            return new Pose(Mth.lerp(t, lean, to.lean), Mth.lerp(t, headX, to.headX), Mth.lerp(t, headY, to.headY), Mth.lerp(t, headZ, to.headZ),
                    Mth.lerp(t, rightX, to.rightX), Mth.lerp(t, rightY, to.rightY), Mth.lerp(t, rightZ, to.rightZ),
                    Mth.lerp(t, leftX, to.leftX), Mth.lerp(t, leftY, to.leftY), Mth.lerp(t, leftZ, to.leftZ));
        }
    }

    GolemModel(final ModelPart root) {
        super(root);
    }

    @Override
    public void setupAnim(final Golem golem, final float walk, final float speed, final float age, final float yaw, final float pitch) {
        super.setupAnim(golem, walk, speed, age, yaw, pitch);
        // as the game has it: the arm's swing at each act
        final Pose works = new Pose(0, 0.3F, 0, 0, rightArm.xRot, rightArm.yRot, rightArm.zRot, leftArm.xRot, leftArm.yRot, leftArm.zRot);
        final Pose now = of(golem.stance(), works, age);
        put(of(golem.stanceBefore(), works, age).towards(now, (float) Mth.smoothstep(Mth.clamp(golem.inStance(age) / BLEND, 0, 1))), golem.nods(age));
    }

    private static Pose of(final Stance stance, final Pose works, final float age) {
        return switch (stance) {
            case WORKS -> works;
            case SLUMPS -> new Pose(0.5F, 1.0F, 0, 0, 0, 0, 0.04F, 0, 0, -0.04F);
            case ASKS -> new Pose(0, 0, 0, 0.12F, -1.25F + 0.06F * Mth.sin(age * 0.1F), -0.1F, 0, 0, 0, -0.05F);
            case SEEKS -> new Pose(0.7F, 0.95F, 0.25F * Mth.sin(age * 0.07F), 0, -0.75F, 0.15F, 0, -0.75F, -0.15F, 0);
            case HOLDS -> new Pose(-0.05F, 0.2F, 0, 0, -1.15F, -0.3F, 0, -1.15F, 0.3F, 0);
            case SHRUGS -> new Pose(0, 0.25F, 0.7F * Mth.sin(age * 0.06F), 0, -0.55F, 0, 0.75F, -0.55F, 0, -0.75F);
            case WAITS -> new Pose(-0.08F, 0.4F, 0, 0, -1.0F, -0.8F, 0, -0.85F, 0.8F, 0);
            case PUZZLES -> new Pose(0, 0.3F, 0, 0.25F, -2.4F + 0.12F * Mth.sin(age * 0.35F), -0.45F, 0, 0, 0, -0.05F);
        };
    }

    private void put(final Pose p, final float nods) {
        // the back turns about the hips, and what hangs on it goes along; forward is towards smaller z
        final float up = Mth.cos(p.lean), ahead = Mth.sin(p.lean);
        final float neckY = BACK - BACK * up, neckZ = -BACK * ahead;
        body.setPos(0, neckY, neckZ);
        body.setRotation(p.lean, 0, 0);
        head.setPos(0, neckY, neckZ);
        head.setRotation(p.headX + nods, p.headY, p.headZ);
        hat.copyFrom(head);
        rightArm.setPos(-5, neckY + 2 * up, neckZ + 2 * ahead);
        rightArm.setRotation(p.rightX, p.rightY, p.rightZ);
        leftArm.setPos(5, neckY + 2 * up, neckZ + 2 * ahead);
        leftArm.setRotation(p.leftX, p.leftY, p.leftZ);
    }
}
