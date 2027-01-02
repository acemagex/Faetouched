package dev.acemagex.qualia.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.qualia.look.LookFile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.SheepFurModel;
import net.minecraft.client.model.SheepModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.junit.jupiter.api.Test;

/** The thicker wool beside the game's own models, corner by corner, as they are drawn. In pixels; the game's y points down. */
class ThickFleeceTest {

    private static final List<String> LEGS = List.of("right_hind_leg", "left_hind_leg", "right_front_leg", "left_front_leg");
    private static final int X = 0, Y = 1, Z = 2;

    /** Every corner of one part: where it is, and where on the texture. */
    private static List<double[]> corners(final LayerDefinition layer, final String part) {
        final List<double[]> out = new ArrayList<>();
        final VertexConsumer to = new VertexConsumer() {
            @Override public VertexConsumer addVertex(final float x, final float y, final float z) {
                out.add(new double[] {x * 16, y * 16, z * 16, 0, 0});
                return this;
            }
            @Override public VertexConsumer setUv(final float u, final float v) {
                out.getLast()[3] = u;
                out.getLast()[4] = v;
                return this;
            }
            @Override public VertexConsumer setColor(final int r, final int g, final int b, final int a) { return this; }
            @Override public VertexConsumer setUv1(final int u, final int v) { return this; }
            @Override public VertexConsumer setUv2(final int u, final int v) { return this; }
            @Override public VertexConsumer setNormal(final float x, final float y, final float z) { return this; }
        };
        final ModelPart root = layer.bakeRoot();
        root.getChild(part).render(new PoseStack(), to, 0, 0);
        assertEquals(24, out.size(), part + " is one box");
        return out;
    }

    private static double least(final List<double[]> of, final int axis) {
        return of.stream().mapToDouble(c -> c[axis]).min().orElseThrow();
    }

    private static double most(final List<double[]> of, final int axis) {
        return of.stream().mapToDouble(c -> c[axis]).max().orElseThrow();
    }

    @Test
    void withNothingAddedItIsTheGamesWool() {
        for (final String part : List.of("head", "body", LEGS.get(0), LEGS.get(1), LEGS.get(2), LEGS.get(3))) {
            final List<double[]> game = corners(SheepFurModel.createFurLayer(), part), ours = corners(ThickFleece.layer(0), part);
            for (int i = 0; i < 24; i++) for (int k = 0; k < 5; k++) assertEquals(game.get(i)[k], ours.get(i)[k], 1e-4, part + ", corner " + i + ", " + k);
        }
    }

    @Test
    void eachPartGrowsAboutItsOwnMiddle() {
        for (final String part : List.of("head", "body", LEGS.get(0), LEGS.get(3))) {
            final List<double[]> game = corners(SheepFurModel.createFurLayer(), part), ours = corners(ThickFleece.layer(1), part);
            final double by = part.equals("body") ? 1 : part.equals("head") ? 0.7 : 0.4;
            for (final int axis : new int[] {X, Y, Z}) {
                assertEquals(by, least(game, axis) - least(ours, axis), 1e-4, part);
                assertEquals(by, most(ours, axis) - most(game, axis), 1e-4, part);
            }
            // the same piece of the texture on each face
            for (int i = 0; i < 24; i++) for (int k = 3; k < 5; k++) assertEquals(game.get(i)[k], ours.get(i)[k], 1e-6, part);
        }
    }

    @Test
    void atItsMostTheFaceStaysFreeAndTheLegsDoNotMeet() {
        final LayerDefinition thick = ThickFleece.layer(LookFile.Fleece.MOST_THICKER);
        final double face = least(corners(SheepModel.createBodyLayer(), "head"), Z);
        for (final String part : List.of("head", "body")) assertTrue(least(corners(thick, part), Z) >= face + 0.69, part + " leaves the face free");
        assertTrue(least(corners(thick, "left_front_leg"), X) - most(corners(thick, "right_front_leg"), X) > 0.19);
        assertTrue(least(corners(thick, "left_hind_leg"), X) - most(corners(thick, "right_hind_leg"), X) > 0.19);
    }
}
