package net.faetouched.fixes.mixin.createbetterfps;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code createbetterfps_sodium_push}. CreateBetterFps 1.1.5 was built against Sodium 0.8.13, whose
 * {@code VertexBufferWriter.push(MemoryStack, long, int, VertexFormat)} Sodium 0.8.14 renamed to
 * {@code sodium$push} (same arguments). Its one call, in {@code SodiumByteBuffer.flush}, now throws
 * {@code NoSuchMethodError}; this sends it to the renamed method. The original call is never made.
 * The target is named as a string, so CreateBetterFps isn't needed at compile time.
 */
@Mixin(targets = "com.moepus.createbetterfps.renderer.SodiumByteBuffer", remap = false)
public abstract class SodiumByteBufferPushMixin {

    @WrapOperation(
            method = "flush(Lnet/caffeinemc/mods/sodium/api/vertex/buffer/VertexBufferWriter;ZLcom/mojang/blaze3d/vertex/VertexFormat;)V",
            at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/api/vertex/buffer/VertexBufferWriter;push(Lorg/lwjgl/system/MemoryStack;JILcom/mojang/blaze3d/vertex/VertexFormat;)V"))
    private static void faetouched_fixes$pushRenamed(VertexBufferWriter writer, MemoryStack stack, long ptr, int count, VertexFormat format, Operation<Void> original) {
        writer.sodium$push(stack, ptr, count, format);
    }
}
