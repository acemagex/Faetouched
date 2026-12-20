package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;

/**
 * An effect call played once ({@code ticks} 0) or for a while ({@code ticks} 1 to {@link #MAX_TICKS}), at its call's
 * anchor, or between {@code call.at()} and {@code to} (H-C2, H-C3). A timed run follows its anchors while it plays.
 * Stored {@code { "call": {...}, "to"?: <anchor>, "ticks"?: 0 }}. Played by {@link Effects} (server) or
 * {@code ClientEffects} (one client); 0.10.0's {@code play(EffectCall)} is unchanged and draws as it did.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 4). Documentation: suite/heddle/docs/scenes.md.
 */
public record EffectRun(EffectCall call, Optional<Anchor> to, int ticks) {

    /** Ten minutes; a longer look restarts its run. */
    public static final int MAX_TICKS = 12_000;

    public EffectRun {
        Objects.requireNonNull(call, "call");
        Objects.requireNonNull(to, "to");
        if (ticks < 0 || ticks > MAX_TICKS) throw new IllegalArgumentException("a run lasts 0 (once) to " + MAX_TICKS + " ticks, not " + ticks);
        if (to.isPresent() && to.get() instanceof Anchor.ZonePoint && !(call.target().id() instanceof TargetId.Zone)) {
            throw new IllegalArgumentException("a run's second anchor is a zone point only when its call's target is a zone");
        }
    }

    /** Once, at the call's anchor. */
    public static EffectRun once(final EffectCall call) {
        return new EffectRun(call, Optional.empty(), 0);
    }

    /** Once, between the call's anchor and {@code to}. */
    public static EffectRun between(final EffectCall call, final Anchor to) {
        return new EffectRun(call, Optional.of(to), 0);
    }

    /** For {@code ticks} ticks, at the call's anchor. */
    public static EffectRun timed(final EffectCall call, final int ticks) {
        return new EffectRun(call, Optional.empty(), ticks);
    }

    public EffectRun withTo(final Anchor newTo) {
        return new EffectRun(call, Optional.of(newTo), ticks);
    }

    public EffectRun withTicks(final int newTicks) {
        return new EffectRun(call, to, newTicks);
    }

    public static final Codec<EffectRun> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            EffectCall.CODEC.fieldOf("call").forGetter(EffectRun::call),
            Anchor.CODEC.optionalFieldOf("to").forGetter(EffectRun::to),
            Codec.intRange(0, MAX_TICKS).optionalFieldOf("ticks", 0).forGetter(EffectRun::ticks)).apply(i, EffectRun::new)));

    public static final StreamCodec<ByteBuf, EffectRun> STREAM_CODEC = StreamCodec.of((b, r) -> {
        EffectCall.STREAM_CODEC.encode(b, r.call());
        b.writeBoolean(r.to().isPresent());
        if (r.to().isPresent()) Anchor.STREAM_CODEC.encode(b, r.to().get());
        VarInt.write(b, r.ticks());
    }, b -> {
        final EffectCall call = EffectCall.STREAM_CODEC.decode(b);
        final Optional<Anchor> to = b.readBoolean() ? Optional.of(Anchor.STREAM_CODEC.decode(b)) : Optional.empty();
        return new EffectRun(call, to, VarInt.read(b));
    });
}
