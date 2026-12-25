package perfprobe.mixin;

import dev.latvian.mods.kubejs.event.EventHandler;
import dev.latvian.mods.kubejs.event.EventResult;
import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.kubejs.script.ScriptTypeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import perfprobe.ServerRec;

/** The time of every KubeJS event with a listener, by event. */
@Mixin(value = EventHandler.class, remap = false)
public class KubeEventMixin {
    @Inject(method = "postInternal", at = @At("HEAD"), require = 0)
    private void perfprobe$post0(ScriptTypeHolder type, Object target, KubeEvent event, CallbackInfoReturnable<EventResult> cir) {
        ServerRec.kubeHead();
    }

    @Inject(method = "postInternal", at = @At("RETURN"), require = 0)
    private void perfprobe$post1(ScriptTypeHolder type, Object target, KubeEvent event, CallbackInfoReturnable<EventResult> cir) {
        ServerRec.kubeEnd(this);
    }
}
