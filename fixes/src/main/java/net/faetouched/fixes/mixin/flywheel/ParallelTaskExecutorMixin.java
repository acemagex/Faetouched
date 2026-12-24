package net.faetouched.fixes.mixin.flywheel;

import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.engine_room.flywheel.impl.task.ParallelTaskExecutor;
import dev.engine_room.flywheel.impl.task.ThreadGroupNotifier;
import net.faetouched.fixes.fix.flywheel.HelperThreads;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands Flywheel's helper threads to {@link HelperThreads}, and asks it before each wake-up. A task that wakes nobody
 * stays in the queue, which the drawing thread works off itself at its next sync point, as Flywheel wrote it.
 */
@Mixin(value = ParallelTaskExecutor.class, remap = false)
public abstract class ParallelTaskExecutorMixin {

    @Shadow
    @Final
    private List<? extends Thread> threads;

    @Inject(method = "startWorkers", at = @At("TAIL"))
    private void faetouched_fixes$helpersStarted(CallbackInfo ci) {
        HelperThreads.started(this.threads);
    }

    @WrapWithCondition(method = "execute", at = @At(value = "INVOKE",
            target = "Ldev/engine_room/flywheel/impl/task/ThreadGroupNotifier;postNotification()V"))
    private boolean faetouched_fixes$wakeHelpers(ThreadGroupNotifier notifier) {
        return HelperThreads.wakes();
    }

    @ModifyReturnValue(method = "threadCount", at = @At("RETURN"))
    private int faetouched_fixes$shareWork(int count) {
        return HelperThreads.sharedBy(count);
    }
}
