package dev.acemagex.pollard.client.lean;

import com.dtteam.dynamictrees.api.network.BranchDestructionData;
import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import com.dtteam.dynamictrees.entity.render.FallingTreeRenderer;
import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.pollard.rules.Bend;
import dev.acemagex.pollard.tree.Rooted;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Vector3f;

/**
 * Dynamic Trees' falling tree, begun as the tree stood: leaning. The more it turns, the straighter it gets, and half way
 * down it is as Dynamic Trees draws it.
 */
final class FallingLean extends FallingTreeRenderer {

    /** A falling tree's bend, and how high above the foot of the tree it was cut. */
    private record Cut(Bend bend, double up) { }

    /** By the entity itself: two that are equal to the game have but the same number, and may be of two worlds. */
    private final Map<FallingTreeEntity, Optional<Cut>> cuts = new MapMaker().weakKeys().makeMap();

    FallingLean(final EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(final FallingTreeEntity tree, final float yaw, final float partialTick, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final Optional<Cut> cut = Leaning.INSTANCE.shown() && tree.isClientBuilt() ? cuts.computeIfAbsent(tree, FallingLean::cut) : Optional.empty();
        if (cut.isEmpty()) {
            super.render(tree, yaw, partialTick, pose, buffers, light);
            return;
        }
        final Vector3f up = up(pose.last());
        super.render(tree, yaw, partialTick, pose, type -> new Bent(buffers.getBuffer(type), cut.get(), up), light);
    }

    private static Optional<Cut> cut(final FallingTreeEntity tree) {
        final BranchDestructionData data = tree.getDestroyData();
        return Rooted.cut(tree.level(), data).map(foot -> new Cut(Leaning.bend(foot), data.basePos.getY() - foot.base().getY()));
    }

    private static Vector3f up(final PoseStack.Pose pose) {
        return pose.pose().transformDirection(new Vector3f(0, 1, 0)).normalize();
    }

    /** Bends each face on its way to the screen. */
    private static final class Bent extends VertexConsumerWrapper {
        private final Cut cut;
        private final Vector3f up;
        /** How much of its lean is left; not known before the first face says how the tree is turned. */
        private double left = -1;

        private Bent(final VertexConsumer to, final Cut cut, final Vector3f up) {
            super(to);
            this.cut = cut;
            this.up = up;
        }

        @Override
        public void putBulkData(final PoseStack.Pose pose, final BakedQuad face, final float red, final float green, final float blue, final float alpha, final int light, final int overlay) {
            if (left < 0) left = Bend.left(up(pose).dot(up));
            parent.putBulkData(pose, left == 0 ? face : Shear.moved(face, high -> cut.bend.at(cut.up + high).scale(left)), red, green, blue, alpha, light, overlay);
        }
    }
}
