package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.EffectRun;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The player of effects in a game that stands still (paused, or {@code /tick freeze}): its timed runs wait as well. */
class EffectRunsStillTest {

    private static final EffectRun RUN = EffectRun.timed(EffectCall.at(ResourceLocation.fromNamespaceAndPath("heddle", "test_burst"),
            new Anchor.Point(ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new Vec3(1, 2, 3))), 3);

    @Test
    void aRunNeitherCountsNorEndsWhileTheGameStandsStill() {
        final EffectPlayer player = new EffectPlayer(null, Hooks.none());
        final EffectPlayer.Live run = player.keep(1, RUN, 3, 5);
        for (int i = 0; i < 100; i++) player.runs(null, true);
        assertEquals(3, run.count.left(), "nothing is counted");
        assertTrue(player.isLive(1), "a run of 3 ticks outlasts a pause of 100");
        player.runs(null, false);
        player.runs(null, false);
        assertTrue(player.isLive(1));
        player.runs(null, false);
        assertFalse(player.isLive(1), "and ends after its own 3");
    }
}
