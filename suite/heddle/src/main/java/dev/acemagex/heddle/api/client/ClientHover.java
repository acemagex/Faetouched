package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The crosshair's hover of a pick volume: which scene, target and volume, the phase, and (empty on {@code LEAVE}) the
 * point as a sample and in the volume's own frame.
 *
 * <p>Since 0.10.0.
 */
public record ClientHover(ResourceLocation scene, TargetIdentity target, String volume, HoverPhase phase, Optional<PickSample> sample,
                          Optional<Vec3> local) {
    public ClientHover {
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(volume, "volume");
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(sample, "sample");
        Objects.requireNonNull(local, "local");
    }
}
