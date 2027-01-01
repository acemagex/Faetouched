package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Another mod's thread that has taken the castle's land for the player's gets the names of their world. */
@Mixin(Level.class)
public abstract class LevelMixin {

    @Inject(method = "registryAccess", at = @At("HEAD"), cancellable = true)
    private void wicket$names(final CallbackInfoReturnable<RegistryAccess> ci) {
        if (!((Object) this instanceof ClientLevel l)) return;
        final ClientLevel other = Sessions.answersFor(l);
        if (other != null) ci.setReturnValue(other.registryAccess());
    }
}
