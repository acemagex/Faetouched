package perfprobe.mixin;

import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import perfprobe.ServerRec;

import java.util.function.BooleanSupplier;

/** Every wait of the server thread for something another thread makes, a chunk above all, goes through managedBlock. */
@Mixin(BlockableEventLoop.class)
public class EventLoopMixin {
    @Inject(method = "managedBlock", at = @At("HEAD"))
    private void perfprobe$block0(BooleanSupplier done, CallbackInfo ci) {
        ServerRec.blockHead();
    }

    @Inject(method = "managedBlock", at = @At("RETURN"))
    private void perfprobe$block1(BooleanSupplier done, CallbackInfo ci) {
        ServerRec.blockEnd();
    }
}
