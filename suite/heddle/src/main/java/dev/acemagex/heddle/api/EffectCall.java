package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The effect slot (H7): an effect ID played at an anchor of a target, with a colour and a scale. The ID names a client
 * file {@code assets/<ns>/heddle_effects/<path>.json} (a Photon effect, played when Photon is installed, and vanilla
 * particles, played otherwise). {@code argb} 0 keeps the effect's own colours (a Photon effect played by
 * {@code Effects.play(level, call)} always does; since 0.11.0 an {@link EffectRun}'s colour reaches Photon only behind
 * the client switch {@code photon_colour}, on by default since 0.13.0); {@code scale} 1 is its own size. Sent by {@link Effects} to every player tracking the place, or
 * played on one client at once. Stored {@code { "effect", "target", "at", "argb"?: 0, "scale"?: 1 }}.
 *
 * <p>{@code second} is a second colour, 0 for none (0.26.0): a staff's wood, where {@code argb} is its gem's. Only an effect
 * file of format 2 takes it, as {@code "wood"}. Stored under that name.
 *
 * <p>Since 0.10.0.
 */
public record EffectCall(ResourceLocation effect, TargetIdentity target, Anchor at, int argb, float scale, int second) {
    public static final float MIN_SCALE = 0.05F;
    public static final float MAX_SCALE = 16F;

    public EffectCall {
        Objects.requireNonNull(effect, "effect");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(at, "at");
        if (!(scale >= MIN_SCALE && scale <= MAX_SCALE)) throw new IllegalArgumentException("an effect's scale is " + MIN_SCALE + " to " + MAX_SCALE + ", not " + scale);
    }

    /** A call with no second colour: every call from before 0.26.0. */
    public EffectCall(final ResourceLocation effect, final TargetIdentity target, final Anchor at, final int argb, final float scale) {
        this(effect, target, at, argb, scale, 0);
    }

    /** An effect in its own colours and size. */
    public static EffectCall of(final ResourceLocation effect, final TargetIdentity target, final Anchor at) {
        return new EffectCall(effect, target, at, 0, 1F);
    }

    /** An effect at a free point, with no target of its own (0.11.0): sent under {@link TargetIdentity#point}. */
    public static EffectCall at(final ResourceLocation effect, final Anchor.Point point) {
        return new EffectCall(effect, TargetIdentity.point(point), point, 0, 1F);
    }

    /** The kind an effect on any entity is sent under when it has no target of its own: {@code heddle:entity}. Since 0.11.0. */
    public static final ResourceLocation ENTITY_KIND = ResourceLocation.fromNamespaceAndPath("heddle", "entity");

    /** An effect on any entity with no target of its own (a status on a mob; 0.11.0): kind {@code heddle:entity}, its UUID. */
    public static EffectCall at(final ResourceLocation effect, final Anchor.EntityPoint point) {
        return new EffectCall(effect, TargetIdentity.ofEntity(ENTITY_KIND, point.uuid()), point, 0, 1F);
    }

    /** This call in another colour (0 keeps the effect's own). Since 0.11.0. */
    public EffectCall withColour(final int colour) {
        return new EffectCall(effect, target, at, colour, scale, second);
    }

    /** This call with another second colour (0 for none). Since 0.26.0. */
    public EffectCall withSecond(final int colour) {
        return new EffectCall(effect, target, at, argb, scale, colour);
    }

    /** This call at another scale. Since 0.11.0. */
    public EffectCall withScale(final float newScale) {
        return new EffectCall(effect, target, at, argb, newScale, second);
    }

    public static final Codec<EffectCall> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("effect").forGetter(EffectCall::effect),
            TargetIdentity.CODEC.fieldOf("target").forGetter(EffectCall::target),
            Anchor.CODEC.fieldOf("at").forGetter(EffectCall::at),
            Codec.INT.optionalFieldOf("argb", 0).forGetter(EffectCall::argb),
            Codec.floatRange(MIN_SCALE, MAX_SCALE).optionalFieldOf("scale", 1F).forGetter(EffectCall::scale),
            Codec.INT.optionalFieldOf("second", 0).forGetter(EffectCall::second)).apply(i, EffectCall::new)));

    public static final StreamCodec<ByteBuf, EffectCall> STREAM_CODEC = StreamCodec.of((b, c) -> {
        ResourceLocation.STREAM_CODEC.encode(b, c.effect());
        TargetIdentity.STREAM_CODEC.encode(b, c.target());
        Anchor.STREAM_CODEC.encode(b, c.at());
        b.writeInt(c.argb());
        b.writeFloat(c.scale());
        b.writeInt(c.second());
    }, b -> new EffectCall(ResourceLocation.STREAM_CODEC.decode(b), TargetIdentity.STREAM_CODEC.decode(b), Anchor.STREAM_CODEC.decode(b), b.readInt(), b.readFloat(), b.readInt()));
}
