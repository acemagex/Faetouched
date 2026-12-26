package dev.acemagex.pollard.client;

import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import com.dtteam.dynamictrees.model.FallingTreeEntityModel;
import com.dtteam.dynamictrees.platform.ClientServices;
import com.dtteam.dynamictrees.registry.DTRegistries;
import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.pollard.log.FelledLog;
import dev.acemagex.pollard.log.Grip;
import dev.acemagex.pollard.rules.Timber;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * A felled log, drawn with the model Dynamic Trees makes of a falling tree: laid flat, or as whoever moves it holds it. The
 * model is made once and again only when wood comes off or it is put down another way, never each frame.
 */
final class LogRenderer extends EntityRenderer<FelledLog> {

    /** How far Dynamic Trees shifts the places in a falling tree's tag, to keep them above 0. */
    private static final int MIDDLE = 64;

    /** How many ticks it takes from the ground into somebody's hands, and back. */
    private static final double HEAVED = 5;
    /** Not drawn for so many ticks, it was out of sight. */
    private static final double UNSEEN = 2;
    /** How far under the eyes a shoulder is. */
    private static final double UNDER_THE_EYES = 0.25;

    private static final class Drawn {
        private Timber of;
        private FallingTreeEntityModel model;
        private Lie lies;
        /** Whether it was held when it was last drawn, and how and when it was drawn before that changed. */
        private boolean held;
        private Lie before;
        private double since;
        private double seen;
    }

    /** By the log itself: one that comes into sight again is another with the same number, and its ticks count from 0. */
    private final Map<FelledLog, Drawn> models = new MapMaker().weakKeys().makeMap();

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
        // held by somebody this client doesn't know (yet), it is nowhere in particular
        if (timber == null || log.held() && log.holder() == null) return;
        final Drawn drawn = models.computeIfAbsent(log, l -> new Drawn());
        if (drawn.of != timber) {
            final FallingTreeEntityModel model = model(log.level(), timber);
            if (model == null) return;
            drawn.of = timber;
            drawn.model = model;
        }
        final Lie lies = heaved(drawn, log.held(), lies(log, timber, partialTick), log.tickCount + partialTick);
        final Vec3 at = lies.butt().subtract(log.getPosition(partialTick));
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotation(lies.turned(timber.toward())));
        // over the way it fell, about the middle of its foot
        pose.mulPose(Axis.of(new Vector3f(timber.toward().getStepZ(), 0, -timber.toward().getStepX())).rotationDegrees(90 - lies.rise()));
        pose.translate(-0.5, 0, -0.5);
        drawn.model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)), light, OverlayTexture.NO_OVERLAY, 1);
        pose.popPose();
    }

    /** Where it is now: whoever moves it is drawn between two ticks, and the log with them. */
    private static Lie lies(final FelledLog log, final Timber timber, final float partialTick) {
        final Entity by = log.holder();
        if (by == null) return Lie.ground(log.getPosition(partialTick), timber);
        final Vec3 feet = by.getPosition(partialTick);
        if (log.grip() != Grip.SHOULDER) return Lie.pulled(feet, log.getPosition(partialTick), timber, log.grip() == Grip.BUTT);
        final Minecraft mc = Minecraft.getInstance();
        final boolean own = by == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        final float yaw = own || !(by instanceof LivingEntity body) ? by.getViewYRot(partialTick) : Mth.rotLerp(partialTick, body.yBodyRotO, body.yBodyRot);
        // one's own eyes go down slowly when one sneaks, and the log with them
        final double eyes = own ? mc.gameRenderer.getMainCamera().getPosition().y - feet.y : by.getEyeHeight();
        return Lie.shoulder(feet, eyes - UNDER_THE_EYES, yaw, timber, own);
    }

    /** Taken up or put down, it goes there from where it was last drawn, and does not jump. */
    private static Lie heaved(final Drawn drawn, final boolean held, final Lie lies, final double now) {
        if (drawn.held != held) {
            drawn.held = held;
            drawn.before = now - drawn.seen > UNSEEN ? null : drawn.lies;
            drawn.since = now;
        }
        drawn.seen = now;
        final double share = (now - drawn.since) / HEAVED;
        drawn.lies = drawn.before == null || share >= 1 ? lies : drawn.before.to(lies, Math.max(share, 0));
        return drawn.lies;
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
