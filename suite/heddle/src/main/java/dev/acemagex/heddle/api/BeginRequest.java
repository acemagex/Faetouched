package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;

/**
 * How an activity is begun ({@link Activities#begin}). Immutable: {@link #anchor(ActivityAnchor)}, {@link #endsAt(long)},
 * {@link #idleTicks(int)} and {@link #maxDistance(double)} return new requests.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/activities.md); its own idle time and distance since 0.21.0.
 */
public record BeginRequest(ResourceLocation kind, String key, Optional<ActivityAnchor> anchor, OptionalLong endsAt, OptionalInt idleTicks, OptionalDouble maxDistance) {

    public BeginRequest {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(endsAt, "endsAt");
        if (idleTicks.isPresent() && idleTicks.getAsInt() < 1) throw new IllegalArgumentException("idle ticks are at least 1, not " + idleTicks.getAsInt());
        if (maxDistance.isPresent() && (!Double.isFinite(maxDistance.getAsDouble()) || maxDistance.getAsDouble() < 0)) {
            throw new IllegalArgumentException("a distance is 0 or more blocks, not " + maxDistance.getAsDouble());
        }
    }

    /** A request under its kind's own idle time and distance (the form before 0.21.0). */
    public BeginRequest(final ResourceLocation kind, final String key, final Optional<ActivityAnchor> anchor, final OptionalLong endsAt) {
        this(kind, key, anchor, endsAt, OptionalInt.empty(), OptionalDouble.empty());
    }

    /** An activity of this kind, under the owner's own key (a knack's ID, a stint target's identity). */
    public static BeginRequest of(final ResourceLocation kind, final String key) {
        return new BeginRequest(kind, key, Optional.empty(), OptionalLong.empty());
    }

    /** About this place (a session's target). */
    public BeginRequest anchor(final ActivityAnchor at) {
        return new BeginRequest(kind, key, Optional.of(Objects.requireNonNull(at, "anchor")), endsAt, idleTicks, maxDistance);
    }

    /** Ends by itself, with {@link EndReason#EXPIRED}, when the player's clock reaches this time. */
    public BeginRequest endsAt(final long clockTime) {
        return new BeginRequest(kind, key, anchor, OptionalLong.of(clockTime), idleTicks, maxDistance);
    }

    /** Since 0.21.0: this activity's own idle time, in place of its kind's {@link ActivityRules#idleTicks()} (a slow craft, a big tree). At least 1. */
    public BeginRequest idleTicks(final int ticks) {
        return new BeginRequest(kind, key, anchor, endsAt, OptionalInt.of(ticks), maxDistance);
    }

    /** Since 0.21.0: this activity's own distance from its anchor, in place of its kind's {@link ActivityRules#maxDistance()}. 0 or more blocks. */
    public BeginRequest maxDistance(final double blocks) {
        return new BeginRequest(kind, key, anchor, endsAt, idleTicks, OptionalDouble.of(blocks));
    }
}
