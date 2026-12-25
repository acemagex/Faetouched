package dev.acemagex.pollard.client.lean;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.pollard.client.lean.Leaning.Slant;
import dev.acemagex.pollard.rules.Bend;
import dev.acemagex.pollard.rules.Lean;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** With smooth lighting off the game's own renderer lights a leaning trunk as an upright one. */
class FlatLightTest {

    private static final BlockPos AT = new BlockPos(3, 70, -5);
    private static final int BEFORE = LightTexture.pack(4, 13);
    /** Slanted both ways, so that no side lies on the edge of its block. */
    private static final Slant SLANT = new Slant(Bend.of(new Lean(7, 0.6, -0.8), 8), 4);

    @BeforeAll
    static void theGamesRegistries() {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** One solid block with light about it, and none in it. */
    private record World(BlockState wood) implements BlockAndTintGetter {
        @Override
        public float getShade(final Direction side, final boolean shade) {
            return 1;
        }

        @Override
        public LevelLightEngine getLightEngine() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int getBrightness(final LightLayer of, final BlockPos at) {
            if (at.equals(AT)) return 0;
            return of == LightLayer.BLOCK ? LightTexture.block(BEFORE) : LightTexture.sky(BEFORE);
        }

        @Override
        public int getBlockTint(final BlockPos at, final ColorResolver color) {
            return -1;
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(final BlockPos at) {
            return null;
        }

        @Override
        public BlockState getBlockState(final BlockPos at) {
            return at.equals(AT) ? wood : Blocks.AIR.defaultBlockState();
        }

        @Override
        public FluidState getFluidState(final BlockPos at) {
            return Fluids.EMPTY.defaultFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }

    /** Keeps the light of each corner that is drawn. */
    private static final class Lights implements VertexConsumer {
        private final Set<Integer> seen = new HashSet<>();

        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(final int red, final int green, final int blue, final int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(final int block, final int sky) {
            seen.add(block | sky << 16);
            return this;
        }

        @Override
        public VertexConsumer setNormal(final float x, final float y, final float z) {
            return this;
        }
    }

    /** A side of a trunk as thick as its block, as Dynamic Trees hands it out. */
    private static BakedQuad side(final Direction to) {
        final int[] all = new int[32];
        final float edge = to.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        for (int c = 0; c < 4; c++) {
            final float along = c < 2 ? 0 : 1;
            all[c * 8] = Float.floatToRawIntBits(to.getAxis() == Direction.Axis.X ? edge : along);
            all[c * 8 + 1] = Float.floatToRawIntBits(c == 1 || c == 2 ? 0 : 1);
            all[c * 8 + 2] = Float.floatToRawIntBits(to.getAxis() == Direction.Axis.Z ? edge : along);
            all[c * 8 + 3] = -1;
        }
        return new BakedQuad(all, -1, to, null, true, true);
    }

    /** What light the game puts on this one face without a side, smooth lighting being off. */
    private static Set<Integer> drawn(final World world, final BakedQuad face) {
        final Lights lights = new Lights();
        final SimpleBakedModel model = new SimpleBakedModel(List.of(face), Map.of(Direction.UP, List.of(), Direction.DOWN, List.of(), Direction.NORTH, List.of(),
                Direction.SOUTH, List.of(), Direction.WEST, List.of(), Direction.EAST, List.of()), true, true, true, null, ItemTransforms.NO_TRANSFORMS, ItemOverrides.EMPTY);
        new ModelBlockRenderer(new BlockColors()).tesselateWithoutAO(world, model, world.wood, AT, new PoseStack(), lights, true, RandomSource.create(1), 1, 0,
                ModelData.EMPTY, RenderType.solid());
        return lights.seen;
    }

    @Test
    void aTrunkAsThickAsItsBlockIsAsBrightAsUpright() {
        final World world = new World(Blocks.OAK_LOG.defaultBlockState());
        final FlatLight light = FlatLight.of(world.wood, world, AT).orElseThrow();
        for (final Direction to : Direction.Plane.HORIZONTAL) {
            final BakedQuad leaning = Shear.moved(side(to), SLANT::at);
            assertEquals(Set.of(BEFORE), drawn(world, side(to)), "upright, " + to);
            assertEquals(Set.of(0), drawn(world, leaning), "nothing to mend, " + to);
            assertEquals(Set.of(BEFORE), drawn(world, light.on(leaning)), "leaning, " + to);
        }
    }

    @Test
    void onlyTheLightOfTheFaceChangesAndNeverToLess() {
        final World world = new World(Blocks.OAK_LOG.defaultBlockState());
        final FlatLight light = FlatLight.of(world.wood, world, AT).orElseThrow();
        final BakedQuad before = side(Direction.WEST);
        before.getVertices()[6] = LightTexture.pack(15, 2);
        final int[] want = before.getVertices().clone();
        for (int c = 0; c < 4; c++) want[c * 8 + 6] = BEFORE;
        want[6] = LightTexture.pack(15, 13);
        final int[] own = before.getVertices().clone();
        assertArrayEquals(want, light.on(before).getVertices());
        assertArrayEquals(own, before.getVertices(), "the model's own face was changed");
    }

    /** Thinner wood is lit from its own block, upright too, and so is a trunk thicker than one. */
    @Test
    void woodThatLetsLightInIsLeftAlone() {
        final World thin = new World(Blocks.OAK_FENCE.defaultBlockState());
        assertTrue(FlatLight.of(thin.wood, thin, AT).isEmpty());
        assertTrue(!Block.isShapeFullBlock(Shapes.box(-0.5, 0, -0.5, 1.5, 1, 1.5)), "a trunk of 16 pixels' radius is solid to the light");
    }
}
