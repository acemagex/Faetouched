package dev.acemagex.tendon.compat.geckolib.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.tendon.client.Creatures;
import dev.acemagex.tendon.client.TendonClient;
import java.util.function.Consumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.event.GeoRenderEvent;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * The GeckoLib hook: a render layer on every GeckoLib creature renderer, EntityJS's included, added through GeckoLib's own
 * event. GeckoLib draws a bone's boxes, then runs the layers for it, then draws the bones under it, so a layer called for
 * the empty top bone comes after the animation and before anything it could still move. The layer draws nothing. Internal.
 */
public final class GeoCreatures implements Consumer<Creatures> {

    @Override
    public void accept(final Creatures creatures) {
        NeoForge.EVENT_BUS.addListener(GeoRenderEvent.Entity.CompileRenderLayers.class, e -> add(e, creatures));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(final GeoRenderEvent.Entity.CompileRenderLayers event, final Creatures creatures) {
        event.addLayer(new Layer(event.getRenderer(), creatures));
    }

    private static final class Layer<T extends GeoAnimatable> extends GeoRenderLayer<T> {

        private final Creatures creatures;
        private final Matrix4f before = new Matrix4f();
        private BakedGeoModel model;
        /** The creature whose drawing began, until its top bone comes. */
        private T begun;

        Layer(final GeoRenderer<T> renderer, final Creatures creatures) {
            super(renderer);
            this.creatures = creatures;
        }

        @Override
        public void preRender(final PoseStack pose, final T animatable, final BakedGeoModel model, final RenderType type, final MultiBufferSource buffers, final VertexConsumer buffer,
                              final float partial, final int light, final int overlay) {
            begun = null;
            if (!(animatable instanceof final Entity entity) || !creatures.has(entity)) return;
            before.set(pose.last().pose());
            this.model = model;
            begun = animatable;
        }

        @Override
        public void renderForBone(final PoseStack pose, final T animatable, final GeoBone bone, final RenderType type, final MultiBufferSource buffers, final VertexConsumer buffer,
                                  final float partial, final int light, final int overlay) {
            if (begun == null || begun != animatable) return;
            // the first bone drawn is the top one; whatever it is, this drawing is asked once
            begun = null;
            if (bone.getParent() != null) return;
            TendonClient.guard("fitting a creature", () -> creatures.fit((Entity) animatable, partial, before, pose.last().pose(), new GeoBones(model, animatable)));
        }
    }
}
