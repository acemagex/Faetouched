package net.faetouched.fixes.mixin.c2me;

import net.faetouched.fixes.fix.c2me.OpenClCoverage;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code c2me_opencl_lithostitched}: the coverage check ({@link OpenClCoverage}) runs in {@code ChunkMap}'s
 * constructor once its last field is set, which is before the OpenCL add-on generates the world's code (its
 * hook is at the constructor's return).
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapOpenClCoverageMixin {

    @Shadow
    @Final
    ServerLevel level;

    @Shadow
    @Final
    private RandomState randomState;

    @Inject(method = "<init>", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.PUTFIELD,
            target = "Lnet/minecraft/server/level/ChunkMap;worldGenContext:Lnet/minecraft/world/level/chunk/status/WorldGenContext;",
            shift = At.Shift.AFTER))
    private void faetouched_fixes$checkOpenClCoverage(CallbackInfo ci) {
        OpenClCoverage.checkWorld(level.dimension().location().toString(), randomState);
    }
}
