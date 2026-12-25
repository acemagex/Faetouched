package dev.acemagex.pollard.client.lean;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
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

    /** A block of wood with light about it, so much light in it, and this on each side of it. */
    private record World(BlockState wood, int inside, BlockState beside) implements BlockAndTintGetter {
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
            final int light = at.equals(AT) ? inside : BEFORE;
            return of == LightLayer.BLOCK ? LightTexture.block(light) : LightTexture.sky(light);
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
            return at.equals(AT) ? wood : beside;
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

    /** A side of a trunk, as Dynamic Trees hands it out, so far beyond the edge of its block. */
    private static BakedQuad side(final Direction to, final float out) {
        final int[] all = new int[32];
        final float edge = to.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 + out : -out;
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

    /** Half a block thick, just one, and two. */
    @Test
    void woodOfAnyThicknessIsAsBrightAsUpright() {
        for (final float out : new float[] {-0.25F, 0, 0.5F}) {
            for (final int inside : new int[] {0, LightTexture.pack(3, 12)}) {
                // only wood of just one block is a cube to the game
                final BlockState wood = (out == 0 ? Blocks.OAK_LOG : Blocks.OAK_FENCE).defaultBlockState();
                final World world = new World(wood, inside, Blocks.AIR.defaultBlockState());
                final FlatLight light = FlatLight.of(wood, world, AT);
                for (final Direction to : Direction.Plane.HORIZONTAL) {
                    final BakedQuad upright = side(to, out);
                    final BakedQuad slanted = Shear.moved(upright, SLANT::at);
                    final String which = to + ", " + out + " beyond its block, " + inside + " in it";
                    assertEquals(Set.of(out < 0 ? inside : BEFORE), drawn(world, upright), "upright, " + which);
                    assertEquals(Set.of(inside), drawn(world, slanted), "nothing to mend, " + which);
                    assertEquals(drawn(world, upright), drawn(world, light.on(slanted, upright)), "leaning, " + which);
                }
            }
        }
    }

    /** Magma is drawn as if in full light whatever light there is, and lights nothing beside it that much. */
    @Test
    void whatGlowsBesideItDoesNotMakeItGlow() {
        final World world = new World(Blocks.OAK_LOG.defaultBlockState(), 0, Blocks.MAGMA_BLOCK.defaultBlockState());
        final BakedQuad upright = side(Direction.WEST, 0);
        assertEquals(Set.of(BEFORE), drawn(world, upright));
        assertEquals(Set.of(BEFORE), drawn(world, FlatLight.of(world.wood, world, AT).on(Shear.moved(upright, SLANT::at), upright)));
    }

    @Test
    void onlyTheLightOfTheFaceChangesAndNeverToLess() {
        final World world = new World(Blocks.OAK_LOG.defaultBlockState(), 0, Blocks.AIR.defaultBlockState());
        final BakedQuad before = side(Direction.WEST, 0);
        before.getVertices()[6] = LightTexture.pack(15, 2);
        final int[] own = before.getVertices().clone();
        final int[] want = own.clone();
        for (int c = 0; c < 4; c++) want[c * 8 + 6] = BEFORE;
        want[6] = LightTexture.pack(15, 13);
        assertArrayEquals(want, FlatLight.of(world.wood, world, AT).on(before, before).getVertices());
        assertArrayEquals(own, before.getVertices(), "the model's own face was changed");
    }
}
