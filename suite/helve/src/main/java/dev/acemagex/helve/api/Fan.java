package dev.acemagex.helve.api;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A ring of choices that one player sees and picks from once.
 *
 * @param kind    what this fan is for, in its owner's namespace
 * @param about   the thing in the world it is about, such as the top of a tile. The ring opens around the crosshair; how far
 *                away the thing is tells a quick second click on it from a turn to another choice, while the player walks
 * @param choices clockwise from the top; they keep this order
 * @param flat    drawn flat on the screen instead of in the world. Picking is the same
 */
public record Fan(ResourceLocation kind, Vec3 about, List<FanChoice> choices, boolean flat) {

    public static final int MAX_CHOICES = 9;

    public Fan {
        Objects.requireNonNull(kind, "kind");
        if (!Double.isFinite(about.x) || !Double.isFinite(about.y) || !Double.isFinite(about.z)) throw new IllegalArgumentException("a fan is about a point, not " + about);
        choices = List.copyOf(choices);
        if (choices.isEmpty() || choices.size() > MAX_CHOICES) throw new IllegalArgumentException("a fan has 1 to " + MAX_CHOICES + " choices, not " + choices.size());
        final Set<String> keys = new HashSet<>();
        for (final FanChoice c : choices) if (!keys.add(c.key())) throw new IllegalArgumentException("two choices named " + c.key());
        if (choices.stream().filter(FanChoice::middle).count() > 1) throw new IllegalArgumentException("one choice at most lies in the middle");
    }

    public static Fan of(final ResourceLocation kind, final Vec3 about, final List<FanChoice> choices) {
        return new Fan(kind, about, choices, false);
    }

    public Fan flattened() {
        return new Fan(kind, about, choices, true);
    }
}
