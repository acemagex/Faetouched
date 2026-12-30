package dev.acemagex.heddle.compat.geckolib.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.heddle.api.GeoRef;
import dev.acemagex.heddle.client.GeoHook;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.Color;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Heddle's GeckoLib hook (suite/heddle/docs/scenes-props-and-drawings.md): one animatable per shown prop with a GeckoLib model, keyed by
 * scene, target and prop, its own instance cache kept while the prop is drawn; drawn by a renderer whose
 * {@code preRender} leaves out GeckoLib's {@code translate(0.5, 0.51, 0.5)}, so the model's origin (its floor centre)
 * sits on the prop's pivot as a block model's does; its one controller loops the animation the prop's state names.
 * Loaded only when GeckoLib is installed, by name from {@code META-INF/heddle/hooks.properties}; nothing else in Heddle
 * names this class. Client thread. Internal.
 */
public final class GeoProps implements GeoHook {

    private final Map<Object, Prop> props = new HashMap<>();
    private final Set<Object> drawn = new HashSet<>();
    private final Renderer renderer = new Renderer(new Model());

    @Override
    public boolean draw(final PoseStack pose, final MultiBufferSource buffers, final Draw draw) {
        // GeckoLib throws for a model or animation file it has not baked, from inside a push it never pops (its
        // defaultRender has no finally): so a missing file is answered false here (the block model is drawn), and any
        // throw below restores the pose stack to where it was before it is passed on
        if (!GeckoLibCache.getBakedModels().containsKey(draw.geo().model())) return false;
        if (draw.geo().animations().isPresent() && !GeckoLibCache.getBakedAnimations().containsKey(draw.geo().animations().get())) return false;
        final Prop prop = props.computeIfAbsent(draw.key(), k -> new Prop());
        prop.geo = draw.geo();
        prop.state = draw.state();
        prop.alpha = draw.alpha();
        drawn.add(draw.key());
        // the pose stack sits at the prop's posed frame (Heddle puts the pivot at the origin); GeckoLib's model origin is
        // its floor centre, so the model stands on the anchor
        pose.pushPose();
        final PoseStack.Pose ours = pose.last();
        try {
            final RenderType type = draw.alpha() < 1 ? RenderType.entityTranslucent(draw.geo().texture()) : null;
            renderer.render(pose, prop, buffers, type, null, draw.light(), draw.partial());
        } catch (final RuntimeException e) {
            while (pose.last() != ours && !pose.clear()) pose.popPose();   // GeckoLib's own pushes left by its throw
            throw e;
        } finally {
            pose.popPose();
        }
        return true;
    }

    @Override
    public void endFrame() {
        props.keySet().retainAll(drawn);
        drawn.clear();
    }

    @Override
    public void clear() {
        props.clear();
        drawn.clear();
    }

    /** One shown prop: its files, its state (the animation to loop) and opacity, and its own animation state. */
    static final class Prop implements GeoAnimatable {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this, false);
        GeoRef geo;
        String state = "";
        float alpha = 1F;
        private String playing;

        @Override
        public void registerControllers(final AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new AnimationController<>(this, "heddle_state", 4, s -> {
                if (state.isEmpty() || geo == null || geo.animations().isEmpty()) return PlayState.STOP;
                if (!state.equals(playing)) {
                    playing = state;
                    s.resetCurrentAnimation();
                }
                return s.setAndContinue(RawAnimation.begin().thenLoop(state));
            }));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public double getTick(final Object object) {
            return RenderUtil.getCurrentTick();
        }
    }

    /** The prop's files, from its line. */
    static final class Model extends GeoModel<Prop> {
        @Override
        public ResourceLocation getModelResource(final Prop p) {
            return p.geo.model();
        }

        @Override
        public ResourceLocation getTextureResource(final Prop p) {
            return p.geo.texture();
        }

        @Override
        public ResourceLocation getAnimationResource(final Prop p) {
            return p.geo.animations().orElse(null);
        }
    }

    /** GeckoLib's object renderer without its half-block offset, and with the prop's opacity. */
    static final class Renderer extends GeoObjectRenderer<Prop> {
        Renderer(final GeoModel<Prop> model) {
            super(model);
        }

        @Override
        public void preRender(final PoseStack pose, final Prop animatable, final BakedGeoModel model, final MultiBufferSource buffers, final VertexConsumer buffer,
                              final boolean isReRender, final float partialTick, final int packedLight, final int packedOverlay, final int colour) {
            this.objectRenderTranslations = new Matrix4f(pose.last().pose());
            scaleModelForRender(this.scaleWidth, this.scaleHeight, pose, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
        }

        @Override
        public Color getRenderColor(final Prop animatable, final float partialTick, final int packedLight) {
            return Color.ofRGBA(1F, 1F, 1F, animatable.alpha);
        }
    }
}
