package dev.acemagex.heddle.zone;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * For the test world's H22 only (a held zone's watch): a sheep's grazing, step by step as vanilla's
 * {@code EatBlockGoal.tick} does it on grass, without waiting for the goal (mob AI did not run in the headless runs): the
 * game's own griefing check (which posts {@code EntityMobGriefingEvent}), then grass to dirt with no neighbour updates
 * (flag 2). A script cannot call {@code EventHooks} itself (KubeJS could not read that class's methods). Internal.
 */
public final class TestGrazing {

    private TestGrazing() {
    }

    /**
     * For the test world's H23 (0.11.0): only the game's griefing check for the mob (which posts
     * {@code EntityMobGriefingEvent}), as a villager or snow golem makes it every tick or two; answers its result. Refused
     * (thrown) unless the test switch is on.
     */
    public static boolean griefCheck(final Mob mob) {
        if (!dev.acemagex.heddle.ServerConfig.testRun()) throw new IllegalStateException("Heddle: TestGrazing runs only with the test switch on (-Dheddle.test=true or /heddle test on)");
        return net.neoforged.neoforge.event.EventHooks.canEntityGrief(mob.level(), mob);
    }

    /** Grazes the grass block under the mob; answers whether it did. Refused (thrown) unless the test switch is on. */
    public static boolean graze(final Mob mob) {
        if (!dev.acemagex.heddle.ServerConfig.testRun()) throw new IllegalStateException("Heddle: TestGrazing runs only with the test switch on (-Dheddle.test=true or /heddle test on)");
        final Level level = mob.level();
        final BlockPos below = mob.blockPosition().below();
        if (!level.getBlockState(below).is(Blocks.GRASS_BLOCK)) return false;
        if (!net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, mob)) return false;
        level.levelEvent(2001, below, Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
        level.setBlock(below, Blocks.DIRT.defaultBlockState(), 2);
        mob.ate();
        return true;
    }
}
