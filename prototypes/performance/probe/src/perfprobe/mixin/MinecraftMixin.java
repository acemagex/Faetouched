package perfprobe.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import perfprobe.Rec;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void perfprobe$head(boolean level, CallbackInfo ci) {
        Rec.frameHead();
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runAllTasks()V"), require = 0)
    private void perfprobe$tasks0(boolean level, CallbackInfo ci) {
        Rec.begin(Rec.TASKS);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runAllTasks()V", shift = At.Shift.AFTER), require = 0)
    private void perfprobe$tasks1(boolean level, CallbackInfo ci) {
        Rec.end(Rec.TASKS);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void perfprobe$tick0(CallbackInfo ci) {
        Rec.begin(Rec.TICK);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void perfprobe$tick1(CallbackInfo ci) {
        Rec.end(Rec.TICK);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay()V"), require = 0)
    private void perfprobe$swap0(boolean level, CallbackInfo ci) {
        Rec.beforeSwap();
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay()V", shift = At.Shift.AFTER), require = 0)
    private void perfprobe$swap1(boolean level, CallbackInfo ci) {
        Rec.end(Rec.SWAP);
        Rec.begin(Rec.LIMITER);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;yield()V"), require = 0)
    private void perfprobe$limit1(boolean level, CallbackInfo ci) {
        Rec.end(Rec.LIMITER);
    }
}
