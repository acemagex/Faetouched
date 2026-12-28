package net.faetouched.fixes.mixin.immersiveportals;

import com.lowdragmc.photon.client.gameobject.FXObject;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Tells Immersive Portals which world a Photon effect is in. It ticks and draws a particle only in the particle's own
 * world, and asks for it through {@code portal_getWorld}, which it adds to every particle and which reads the game's
 * field. Photon hands its effects over with that field empty and keeps the world in one of its own, so no effect was
 * ever ticked or drawn.
 *
 * <p>The method here has the same name and signature and so stands before the particle's. Nothing would fail if they
 * came apart, the effects would only be gone again: {@code PhotonWorldTest} holds them against the jar.
 */
@Mixin(value = FXObject.class, remap = false)
public abstract class PhotonObjectMixin {

    @Shadow
    public abstract Level getLevel();

    /** Null in Photon's editor, whose scenes have a world of their own and never use the game's particle engine. */
    @Nullable
    public ClientLevel portal_getWorld() {
        return getLevel() instanceof ClientLevel level ? level : null;
    }
}
