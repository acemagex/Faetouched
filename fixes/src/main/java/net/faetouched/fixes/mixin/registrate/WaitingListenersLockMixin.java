package net.faetouched.fixes.mixin.registrate;

import java.util.function.Consumer;

import com.google.common.collect.Table;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tterrag.registrate.AbstractRegistrate;
import com.tterrag.registrate.util.OneTimeEventReceiver;
import net.neoforged.bus.api.EventPriority;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Fix {@code registrate_table_lock}: listeners of a registrate without an event bus yet wait in one plain table that
 * every registrate of every mod shares. The whole method holds one lock; it only files a listener there or hands it to
 * the event bus, so no other mod's code runs inside. Azimuth's flush of that table is part of the method, and so is
 * its own unlocked set.
 */
@Mixin(value = OneTimeEventReceiver.class, remap = false)
public abstract class WaitingListenersLockMixin {

    @Shadow
    @Final
    private static Table<?, ?, ?> waitingModListeners;

    @WrapMethod(method = "addModListener(Lcom/tterrag/registrate/AbstractRegistrate;Lnet/neoforged/bus/api/EventPriority;Ljava/lang/Class;Ljava/util/function/Consumer;)V")
    private static void faetouched_fixes$oneAtATime(AbstractRegistrate<?> owner, EventPriority priority, Class<?> event,
            Consumer<?> listener, Operation<Void> original) {
        synchronized (waitingModListeners) {
            original.call(owner, priority, event, listener);
        }
    }
}
