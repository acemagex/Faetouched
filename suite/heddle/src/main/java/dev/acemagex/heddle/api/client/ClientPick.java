package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A pick report as this client sends it, for the scene's own listener: the report's fields, and each sample's point in
 * the stroke's own volume's frame ({@code locals}, one per sample; the last such point while it is off), also for a
 * sample a held stroke took from another of the scene's hold volumes (its anchor says where it landed, and its
 * {@code part} is the box of the volume it landed on).
 *
 * <p>Since 0.10.0.
 */
public record ClientPick(ResourceLocation scene, TargetIdentity target, String volume, PickButton button, PickPhase phase, int stroke,
                         List<PickSample> samples, List<Vec3> locals) {
    public ClientPick {
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(volume, "volume");
        Objects.requireNonNull(button, "button");
        Objects.requireNonNull(phase, "phase");
        samples = List.copyOf(samples);
        locals = List.copyOf(locals);
        if (samples.size() != locals.size()) throw new IllegalArgumentException("one local point per sample");
    }
}
