package net.faetouched.fixes.fix.immersiveportals;

import com.lowdragmc.photon.client.fx.BlockEffectExecutor;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXEffectExecutor;
import com.lowdragmc.photon.client.gameobject.FXObject;
import com.lowdragmc.photon.client.gameobject.emitter.renderpipeline.OpaqueDepthCapture;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import net.faetouched.fixes.mixin.immersiveportals.ParticleEngineAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;

/** Photon's effects where Immersive Portals keeps several worlds at once and draws one inside another. */
public final class PhotonWorlds {

    /** Whether Photon's one depth snapshot shows a view through a portal rather than the view being drawn. */
    private static boolean snapshotOfPortal;

    private PhotonWorlds() {
    }

    /** Where an effect is, as a box of no size: its own box is never moved and stays at the world's origin. */
    public static AABB place(FXObject effect) {
        Vector3d at = effect.getWorldPosition(new Vector3d());
        return new AABB(at.x, at.y, at.z, at.x, at.y, at.z);
    }

    public static void snapshotTaken() {
        snapshotOfPortal = PortalView.isBeingDrawn();
    }

    /** Portals are drawn between Photon's snapshot and its effects, so what they left is taken again. */
    public static void portalsDrawn() {
        if (snapshotOfPortal) OpaqueDepthCapture.capture();
    }

    /**
     * Drops the effects of a dimension the client has let go. An ordinary change of world empties the particle engine;
     * this one doesn't, and an effect that is never ticked again would hold its world for as long as the game runs.
     */
    public static void worldEnded(ResourceKey<Level> dimension) {
        ParticleEngineAccess engine = (ParticleEngineAccess) Minecraft.getInstance().particleEngine;
        engine.faetouched_fixes$particlesToAdd().removeIf(particle -> isIn(particle, dimension));
        for (Queue<Particle> queue : engine.faetouched_fixes$particles().values()) {
            queue.removeIf(particle -> isIn(particle, dimension));
        }
        // what Photon itself does when the engine is emptied
        forget(BlockEffectExecutor.CACHE, dimension);
        forget(EntityEffectExecutor.CACHE, dimension);
    }

    private static boolean isIn(Particle particle, ResourceKey<Level> dimension) {
        return particle instanceof FXObject effect && isIn(effect.getLevel(), dimension);
    }

    private static boolean isIn(Level level, ResourceKey<Level> dimension) {
        return level != null && level.dimension() == dimension;
    }

    private static <E extends FXEffectExecutor> void forget(Map<?, List<E>> running, ResourceKey<Level> dimension) {
        running.values().removeIf(effects -> {
            effects.removeIf(effect -> isIn(effect.getLevel(), dimension));
            return effects.isEmpty();
        });
    }
}
