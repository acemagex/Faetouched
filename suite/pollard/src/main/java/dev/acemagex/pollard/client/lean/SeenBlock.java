package dev.acemagex.pollard.client.lean;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.pollard.rules.Askew;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** What the game draws about one block, the outline and the chips, put where a leaning tree's block is seen. For the mixins. */
public final class SeenBlock {

    private static final double MIDDLE = 0.5;

    private SeenBlock() {
    }

    /**
     * Puts what is drawn next about this block, as it stands seen from this camera, on it as it is seen; true if the pose is to
     * be popped after. Where the crosshair goes by the blocks as they stand, the outline does too.
     */
    public static boolean outline(final PoseStack pose, @Nullable final BlockGetter level, final BlockState state, final BlockPos at, final double x, final double y, final double z) {
        final Optional<Askew> by = SeenPick.bySight() ? seen(level, state, at) : Optional.empty();
        by.ifPresent(askew -> onto(pose, askew.about(at.getX() - x, at.getY() - y, at.getZ() - z)));
        return by.isPresent();
    }

    static void onto(final PoseStack pose, final Matrix4f where) {
        pose.pushPose();
        pose.mulPose(where);
        // a line's normal is the way it goes, not the way a face looks, so it turns with the corners
        pose.last().normal().set(pose.last().pose());
    }

    /** The shape chips fly from, by the middle of the block: they are small, and the block leans little within itself. */
    public static VoxelShape chips(final VoxelShape own, @Nullable final BlockGetter level, final BlockState state, final BlockPos at) {
        final Vec3 by = seen(level, state, at).map(askew -> askew.at(MIDDLE)).orElse(Vec3.ZERO);
        return by == Vec3.ZERO ? own : own.move(by.x, 0, by.z);
    }

    private static Optional<Askew> seen(@Nullable final BlockGetter level, final BlockState state, final BlockPos at) {
        return level == null || !Leaning.INSTANCE.shown() || !Leaning.INSTANCE.strays(state) ? Optional.empty() : Leaning.INSTANCE.seen(state, level, at);
    }
}
