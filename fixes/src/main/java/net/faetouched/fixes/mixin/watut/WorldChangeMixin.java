package net.faetouched.fixes.mixin.watut;

import net.faetouched.fixes.fix.watut.ParticleWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code watut_closed_worlds}. Watut has this very call in a mixin of its own, which only its list for Fabric names. On
 * NeoForge its particle engine kept the first world, with all its land, until the game ended.
 */
@Mixin(Minecraft.class)
public abstract class WorldChangeMixin {

    @Inject(method = "updateLevelInEngines", at = @At("TAIL"))
    private void faetouched_fixes$tellWatut(ClientLevel level, CallbackInfo ci) {
        ParticleWorld.Engine.enter(level);
    }
}
