package dev.acemagex.wicket.client.doorway.mixin;

import dev.acemagex.wicket.client.newworld.Typing;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a line of text in the castle takes the letters, no key does what it does in the game. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void wicket$key(final long window, final int key, final int scan, final int action, final int modifiers, final CallbackInfo ci) {
        if (window == Minecraft.getInstance().getWindow().getWindow() && Typing.key(key, scan, action, modifiers)) ci.cancel();
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void wicket$letter(final long window, final int point, final int modifiers, final CallbackInfo ci) {
        if (window == Minecraft.getInstance().getWindow().getWindow() && Typing.letter(point, modifiers)) ci.cancel();
    }
}
