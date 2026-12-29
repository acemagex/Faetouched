package net.faetouched.fixes.mixin.zombieawareness;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.zombieawareness.NoChunkWait;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code zombieawareness_no_chunk_wait}: the three places in {@code ZAUtil} that read land far from any creature
 * after a check that lets land still being made through (see {@link NoChunkWait}). A new waypoint's ground height,
 * the check before a scent is laid, and the night's search for a light to walk to. The target is named as a string,
 * so Zombie Awareness isn't needed at compile time.
 */
@Mixin(targets = "com.corosus.zombieawareness.ZAUtil", remap = false)
public abstract class NoChunkWaitMixin {

    /** With no land there, the height the game itself gives for land nobody has ordered. */
    @WrapOperation(method = "spawnWaypoint(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
    private static int faetouched_fixes$heightIfThere(Level level, Heightmap.Types type, int x, int z,
            Operation<Integer> original) {
        return NoChunkWait.there(level, x, z) ? original.call(level, type, x, z) : level.getMinBuildHeight();
    }

    /** {@code canSpawnTrace} reads the block next, and the light search looks along a line to it. */
    @WrapOperation(method = {
            "canSpawnTrace(Lnet/minecraft/world/level/Level;DDD)Z",
            "ai_FindLightSource(Lnet/minecraft/world/entity/Mob;)Z"},
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;isLoaded(Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean faetouched_fixes$loadedMeansMade(Level level, BlockPos pos, Operation<Boolean> original) {
        return original.call(level, pos) && NoChunkWait.there(level, pos.getX(), pos.getZ());
    }
}
