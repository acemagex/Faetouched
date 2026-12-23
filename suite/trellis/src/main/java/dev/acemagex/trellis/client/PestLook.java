package dev.acemagex.trellis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.trellis.core.rules.Kinds.Grade;
import dev.acemagex.trellis.core.world.PestEntity;
import dev.acemagex.trellis.core.world.SeedBook;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * A pest by its type. Its own texture is {@code assets/<namespace>/textures/entity/trellis/pest/<model>.png}, for the
 * vanilla model of its movement (walking and burrowing a silverfish's, 64 x 32; flying an endermite's, 64 x 32); until
 * there is one it is vanilla's, coloured by its type. A harder grade is larger, whichever texture it has.
 */
final class PestLook<T extends PestEntity, M extends EntityModel<T>> extends MobRenderer<T, M> {

    /** Which textures there are, asked of the resource packs once for each. Forgotten as the renderers are made again, on every resource load. */
    private final Map<ResourceLocation, Boolean> there = new HashMap<>();
    private final ResourceLocation standIn;

    PestLook(final EntityRendererProvider.Context c, final M model, final ResourceLocation standIn) {
        super(c, model, 0.3f);
        this.standIn = standIn;
        addLayer(new Colour<>(this));
    }

    private Optional<ResourceLocation> own(final String type) {
        // which file a type wants comes with the server's data and may change under a running client
        return file(type, TileModels.pest(type).map(SeedBook.Pest::model).orElse(""))
                .filter(f -> there.computeIfAbsent(f, k -> Minecraft.getInstance().getResourceManager().getResource(k).isPresent()));
    }

    /** Where a pest type's texture would be; empty where its model's name is no path. */
    static Optional<ResourceLocation> file(final String type, final String model) {
        return Optional.ofNullable(Looks.named(type, model, "textures/entity/trellis/pest/", ".png"));
    }

    static float size(final Grade grade) {
        return switch (grade) {
            case EASY -> 0.9f;
            case MEDIUM -> 1.2f;
            case HARD -> 1.6f;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(final T pest) {
        return own(pest.kind()).orElse(standIn);
    }

    @Override
    protected void scale(final T pest, final PoseStack pose, final float partial) {
        final float s = size(TileModels.pest(pest.kind()).map(SeedBook.Pest::grade).orElse(Grade.EASY));
        pose.scale(s, s, s);
    }

    /** The placeholder's colour, drawn over it. */
    private static final class Colour<T extends PestEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        private final PestLook<T, M> look;

        Colour(final PestLook<T, M> look) {
            super((RenderLayerParent<T, M>) look);
            this.look = look;
        }

        @Override
        public void render(final PoseStack pose, final MultiBufferSource buffers, final int light, final T pest, final float swing, final float amount, final float partial,
                           final float age, final float yaw, final float pitch) {
            if (pest.isInvisible() || look.own(pest.kind()).isPresent()) return;
            renderColoredCutoutModel(getParentModel(), look.standIn, pose, buffers, light, pest, 0xFF000000 | TileModels.pestColour(pest.kind()));
        }
    }
}
