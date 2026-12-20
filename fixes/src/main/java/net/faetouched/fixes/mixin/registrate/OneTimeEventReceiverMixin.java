package net.faetouched.fixes.mixin.registrate;

import java.util.function.Consumer;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.faetouched.fixes.fix.registrate.ListenerDedupe;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code registrate_listener_dedupe}: drops a listener that Registrate's
 * {@code OneTimeEventReceiver} is asked to add a second time (see {@link ListenerDedupe}).
 * Registrate is nested in Create, so the target is named as a string.
 */
@Mixin(targets = "com.tterrag.registrate.util.OneTimeEventReceiver", remap = false)
public abstract class OneTimeEventReceiverMixin {

    @Inject(
            method = "addListener(Lnet/neoforged/bus/api/IEventBus;Lnet/neoforged/bus/api/EventPriority;Ljava/lang/Class;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            cancellable = true)
    private static void faetouched_fixes$dropRepeat(IEventBus bus, EventPriority priority, Class<?> eventClass,
            Consumer<?> listener, CallbackInfo ci) {
        if (!ListenerDedupe.firstTime(bus, eventClass, priority, listener)) {
            FixesMixinPlugin.LOG.warn("registrate_listener_dedupe: dropped a Registrate listener added twice for {} "
                    + "({} dropped since launch; without this fix, a duplicate registration could crash)",
                    eventClass.getName(), ListenerDedupe.dropped());
            ci.cancel();
        }
    }
}
