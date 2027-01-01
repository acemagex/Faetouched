package net.faetouched.fixes.mixin.neoforge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.neoforge.QuietTabEvent;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code neoforge_quiet_tab_event}: each time a creative tab is built, NeoForge puts two log lines together for every
 * mod and every priority, and no log takes them. The tab's event goes to the mods without them (see {@link QuietTabEvent}).
 */
@Mixin(value = EventHooks.class, remap = false)
public abstract class QuietTabEventMixin {

    @WrapOperation(method = "onCreativeModeTabBuildContents", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/fml/ModLoader;postEvent(Lnet/neoforged/bus/api/Event;)V"))
    private static void faetouched_fixes$postWithoutLogLines(Event event, Operation<Void> original) {
        if (ModLoader.hasErrors() || !(event instanceof BuildCreativeModeTabContentsEvent contents)) {
            original.call(event); // after a failed start NeoForge tells no mod anything, and says so
            return;
        }
        QuietTabEvent.post(contents);
    }
}
