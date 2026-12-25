package net.faetouched.fixes.mixin.juxtui;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.faetouched.fixes.fix.juxtui.AskedOnce;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fix {@code juxtui_full_ui_check}: juxtui asks for every picture of the interface whether its full version is
 * installed, and goes through the whole list of mods for the answer. The answer is remembered instead ({@link AskedOnce}).
 *
 * <p>Not on {@code LoaderBridge}, where the list is read: juxtui's own mixin plugin loads that class before any mixin
 * could reach it.
 */
@Mixin(targets = "juxtui.util.WidgetSkin", remap = false)
public abstract class WidgetSkinMixin {

    @WrapMethod(method = "fullUiLoaded")
    private static boolean faetouched_fixes$askOnce(Operation<Boolean> original) {
        final Boolean known = AskedOnce.FULL_UI.answer();
        if (known != null) {
            return known;
        }
        return AskedOnce.FULL_UI.remember(original.call());
    }
}
