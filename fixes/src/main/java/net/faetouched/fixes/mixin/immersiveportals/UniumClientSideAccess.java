package net.faetouched.fixes.mixin.immersiveportals;

import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "space.yuna.boost.client.ClientSide", remap = false)
public interface UniumClientSideAccess {

    /** Whether far land may go into this world: only the one the player stands in. */
    @Invoker("acceptsPreview")
    static boolean faetouched_fixes$acceptsPreview(ClientLevel level) {
        throw new AssertionError();
    }
}
