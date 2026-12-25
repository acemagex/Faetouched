package dev.acemagex.pollard.client.lean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** No mixin is at work in a unit test, as in a game where they do not fit: then trees stay upright, and nothing else changes. */
class LeanHookTest {

    @BeforeAll
    static void theGamesRegistries() {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void withoutTheMixinsNothingLeans() {
        assertFalse(LeanHook.holds());
        assertFalse(LeanHook.moves(Blocks.OAK_LOG.defaultBlockState()), "the block it was tried on is asked about still");
        assertSame(Shapes.block(), LeanHook.covers(Shapes.block(), Blocks.OAK_LOG.defaultBlockState()));
        Leaning.INSTANCE.begin(true);
        assertFalse(Leaning.INSTANCE.shown());
        assertFalse(LeanHook.moves(Blocks.VINE.defaultBlockState()));
        final Vec3 own = new Vec3(0.1, 0, 0.2);
        assertEquals(own, LeanHook.offset(own, Blocks.VINE.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    /** A block of earth beside a trunk as thick as its block, on a slope, is seen where the trunk leans away from it. */
    @Test
    void whatIsBesideWoodThatLeansIsDrawn() {
        final BlockState wood = Blocks.OAK_LOG.defaultBlockState();
        final BlockState deep = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, SnowLayerBlock.MAX_HEIGHT);
        LeanHook.ask(new LeanHook.Asked() {
            @Override
            public boolean moves(final BlockState state) {
                return wood(state);
            }

            @Override
            public boolean wood(final BlockState state) {
                return state == wood || state == deep;
            }

            @Override
            public Vec3 offset(final BlockState state, final BlockGetter level, final BlockPos at) {
                return Vec3.ZERO;
            }
        });
        try {
            assertTrue(LeanHook.covers(Shapes.block(), wood).isEmpty(), "the side of what is beside it is left out");
            assertSame(Shapes.block(), LeanHook.covers(Shapes.block(), Blocks.DIRT.defaultBlockState()), "what does not lean hides what is behind it");
            assertSame(Shapes.block(), LeanHook.covers(Shapes.block(), deep), "light goes by this shape");
        } finally {
            LeanHook.ask(null);
        }
    }
}
