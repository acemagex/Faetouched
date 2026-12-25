package dev.acemagex.pollard.client.lean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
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
        assertFalse(LeanHook.moves(Blocks.SNOW.defaultBlockState()), "the block it was tried on is asked about still");
        Leaning.INSTANCE.begin(true);
        assertFalse(Leaning.INSTANCE.shown());
        assertFalse(LeanHook.moves(Blocks.VINE.defaultBlockState()));
        final Vec3 own = new Vec3(0.1, 0, 0.2);
        assertEquals(own, LeanHook.offset(own, Blocks.VINE.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }
}
