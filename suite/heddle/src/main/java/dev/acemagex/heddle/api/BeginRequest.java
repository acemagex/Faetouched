package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;

/**
 * How an activity is begun ({@link Activities#begin}). Immutable: {@link #anchor(ActivityAnchor)} and
 * {@link #endsAt(long)} return new requests.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 5).
 */
public record BeginRequest(ResourceLocation kind, String key, Optional<ActivityAnchor> anchor, OptionalLong endsAt) {

    public BeginRequest {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(endsAt, "endsAt");
    }

    /** An activity of this kind, under the owner's own key (a knack's ID, a stint target's identity). */
    public static BeginRequest of(final ResourceLocation kind, final String key) {
        return new BeginRequest(kind, key, Optional.empty(), OptionalLong.empty());
    }

    /** About this place (a session's target). */
    public BeginRequest anchor(final ActivityAnchor at) {
        return new BeginRequest(kind, key, Optional.of(Objects.requireNonNull(at, "anchor")), endsAt);
    }

    /** Ends by itself, with {@link EndReason#EXPIRED}, when the player's clock reaches this time. */
    public BeginRequest endsAt(final long clockTime) {
        return new BeginRequest(kind, key, anchor, OptionalLong.of(clockTime));
    }
}
