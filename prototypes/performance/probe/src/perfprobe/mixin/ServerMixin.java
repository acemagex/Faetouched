package perfprobe.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import perfprobe.ServerRec;

import java.util.function.BooleanSupplier;

/** Applied last, so that what other mods hang on the start and the end of the tick (KubeJS among them) counts as part of it. */
@Mixin(value = MinecraftServer.class, priority = 9000)
public class ServerMixin {
    @Inject(method = "tickServer", at = @At("HEAD"))
    private void perfprobe$tick0(BooleanSupplier time, CallbackInfo ci) {
        ServerRec.tickHead();
    }

    @Inject(method = "tickServer", at = @At("RETURN"))
    private void perfprobe$tick1(BooleanSupplier time, CallbackInfo ci) {
        ServerRec.tickEnd();
    }

    @Inject(method = "tickChildren", at = @At("HEAD"))
    private void perfprobe$children0(BooleanSupplier time, CallbackInfo ci) {
        ServerRec.childrenHead();
    }

    @Inject(method = "tickChildren", at = @At("RETURN"))
    private void perfprobe$children1(BooleanSupplier time, CallbackInfo ci) {
        ServerRec.childrenEnd();
    }
}
