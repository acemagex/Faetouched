package dev.acemagex.pollard.client;

import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import com.dtteam.dynamictrees.model.FallingTreeEntityModel;
import com.dtteam.dynamictrees.platform.ClientServices;
import com.dtteam.dynamictrees.registry.DTRegistries;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.pollard.log.FelledLog;
import dev.acemagex.pollard.rules.Timber;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * A lying log, drawn with the model Dynamic Trees makes of a falling tree, laid flat. The model is made once and again only
 * when wood comes off, never each frame.
 */
final class LogRenderer extends EntityRenderer<FelledLog> {

    /** How far Dynamic Trees shifts the places in a falling tree's tag, to keep them above 0. */
    private static final int MIDDLE = 64;

    private record Drawn(Timber of, FallingTreeEntityModel model) {
    }

    private final Map<FelledLog, Drawn> models = new WeakHashMap<>();

    LogRenderer(final EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(final FelledLog log) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public void render(final FelledLog log, final float yaw, final float partialTick, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final Timber timber = log.timber().orElse(null);
        if (timber == null) return;
        Drawn drawn = models.get(log);
        if (drawn == null || drawn.of() != timber) {
            final FallingTreeEntityModel model = model(log.level(), timber);
            if (model == null) return;
            drawn = new Drawn(timber, model);
            models.put(log, drawn);
        }
        pose.pushPose();
        pose.translate(0, timber.rests(), 0);
        // over the way it fell, about the middle of its foot
        pose.mulPose(Axis.of(new Vector3f(timber.toward().getStepZ(), 0, -timber.toward().getStepX())).rotationDegrees(90));
        pose.translate(-0.5, 0, -0.5);
        drawn.model().renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)), light, OverlayTexture.NO_OVERLAY, 1);
        pose.popPose();
    }

    /** Dynamic Trees makes its model from a falling tree, so one is made to ask with; it never comes into the level. */
    @Nullable
    private static FallingTreeEntityModel model(final Level level, final Timber timber) {
        final FallingTreeEntity tree = DTRegistries.FALLING_TREE.get().create(level);
        if (tree == null) return null;
        final List<Timber.Block> wood = timber.blocks();
        final CompoundTag tag = new CompoundTag();
        tag.putString("species", timber.species().toString());
        tag.putIntArray("branchpos", wood.stream().mapToInt(b -> b.radius() << 24 | place(b.at())).toArray());
        tag.putIntArray("branchcon", wood.stream().mapToInt(Timber.Block::joins).toArray());
        tag.putIntArray("branchblock", wood.stream().mapToInt(Timber.Block::kind).toArray());
        tree.setupFromNBT(tag);
        return ClientServices.CLIENT.newFallingTreeEntityModel(tree);
    }

    private static int place(final BlockPos at) {
        return at.getX() + MIDDLE << 16 | at.getY() + MIDDLE << 8 | at.getZ() + MIDDLE;
    }
}
