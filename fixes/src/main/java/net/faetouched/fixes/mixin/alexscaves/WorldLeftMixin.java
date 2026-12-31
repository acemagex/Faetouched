package net.faetouched.fixes.mixin.alexscaves;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code alexscaves_closed_worlds}. Alex's Caves drops a creature's sound when the creature is removed, and leaving a world
 * removes none: a sound holds its creature, and the creature its world. The game has stopped every sound by then.
 */
@Mixin(Minecraft.class)
public abstract class WorldLeftMixin {

    @Inject(method = "updateLevelInEngines", at = @At("TAIL"))
    private void faetouched_fixes$dropSounds(ClientLevel level, CallbackInfo ci) {
        if (level == null) {
            SoundTablesAccess.faetouched_fixes$ofCreatures().clear();
            SoundTablesAccess.faetouched_fixes$ofBlocks().clear();
        }
    }
}
