package dev.acemagex.qualia.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.SheepFurModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.animal.Sheep;

/**
 * The game's wool model standing out further, each part about its own middle (0.13.1). The boxes, their places and their
 * textures are those of {@link SheepFurModel#createFurLayer}, which {@code ThickFleeceTest} compares them with.
 *
 * <p>One model for each thickness that look files name, kept for the session. On the render thread alone.
 */
final class ThickFleece {

    /** How far the game's wool stands out from its boxes, in pixels. */
    private static final float HEAD = 0.6F, BODY = 1.75F, LEG = 0.5F;
    /** The face stands 1.4 pixels out of the head's wool: half of that stays free. */
    private static final float MOST_HEAD = 0.7F;
    /** One pixel lies between the wool of the left legs and of the right; where they met they would flicker. */
    private static final float MOST_LEG = 0.4F;

    private static final Map<Float, SheepFurModel<Sheep>> MODELS = new HashMap<>();

    private ThickFleece() { }

    /** The wool model that stands out {@code pixels} further than the game's. */
    static SheepFurModel<Sheep> by(final float pixels) {
        return MODELS.computeIfAbsent(pixels, p -> new SheepFurModel<>(layer(p).bakeRoot()));
    }

    static LayerDefinition layer(final float pixels) {
        final CubeDeformation head = new CubeDeformation(HEAD + Math.min(pixels, MOST_HEAD));
        final CubeDeformation body = new CubeDeformation(BODY + pixels);
        final CubeDeformation legs = new CubeDeformation(LEG + Math.min(pixels, MOST_LEG));
        final MeshDefinition mesh = new MeshDefinition();
        final PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -4, -4, 6, 6, 6, head), PartPose.offset(0, 6, -8));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(28, 8).addBox(-4, -10, -7, 8, 16, 6, body),
                PartPose.offsetAndRotation(0, 5, 2, (float) (Math.PI / 2), 0, 0));
        final CubeListBuilder leg = CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, 6, 4, legs);
        root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-3, 12, 7));
        root.addOrReplaceChild("left_hind_leg", leg, PartPose.offset(3, 12, 7));
        root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-3, 12, -5));
        root.addOrReplaceChild("left_front_leg", leg, PartPose.offset(3, 12, -5));
        return LayerDefinition.create(mesh, 64, 32);
    }
}
