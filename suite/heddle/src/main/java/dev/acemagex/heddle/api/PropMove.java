package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * A prop's change of state (Stint's contract, "Props": "a prop animates when its state changes"): from {@code from} to
 * the line's own pose, starting at a game tick and lasting {@code lengthTicks}, eased. Every client works the moment out
 * from its own game time, so a player who arrives mid-way sees the moment reached, and one who arrives after sees the pose.
 * Stored {@code { "from": <pose>, "start": <tick>, "length": <ticks>, "ease"?: "out_cubic" }}.
 *
 * <p>Since 0.10.0.
 */
public record PropMove(PropPose from, long startTick, int lengthTicks, Ease ease) {

    /** The longest move: a minute. */
    public static final int MAX_LENGTH = 1200;

    public PropMove {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(ease, "ease");
        if (lengthTicks < 0 || lengthTicks > MAX_LENGTH) throw new IllegalArgumentException("a move lasts 0 to " + MAX_LENGTH + " ticks, not " + lengthTicks);
    }

    /** The share of the way at a game time (ticks with the partial tick), eased: 0 before the start, 1 at its end and after. */
    public double share(final double gameTime) {
        if (lengthTicks == 0) return gameTime >= startTick ? 1 : 0;
        return ease.apply((gameTime - startTick) / lengthTicks);
    }

    /** Whether the move is still under way at a game time. */
    public boolean moving(final double gameTime) {
        return gameTime < startTick + lengthTicks;
    }

    /** The pose at a game time, between {@code from} and {@code to}. */
    public PropPose.Between at(final PropPose to, final double gameTime) {
        return PropPose.lerp(from, to, share(gameTime));
    }

    public static final Codec<PropMove> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            PropPose.CODEC.fieldOf("from").forGetter(PropMove::from),
            Codec.LONG.fieldOf("start").forGetter(PropMove::startTick),
            Codec.intRange(0, MAX_LENGTH).fieldOf("length").forGetter(PropMove::lengthTicks),
            Ease.CODEC.optionalFieldOf("ease", Ease.OUT_CUBIC).forGetter(PropMove::ease)).apply(i, PropMove::new)));

    public static final StreamCodec<ByteBuf, PropMove> STREAM_CODEC = StreamCodec.of((b, m) -> {
        PropPose.STREAM_CODEC.encode(b, m.from());
        b.writeLong(m.startTick());
        net.minecraft.network.VarInt.write(b, m.lengthTicks());
        Ease.STREAM_CODEC.encode(b, m.ease());
    }, b -> new PropMove(PropPose.STREAM_CODEC.decode(b), b.readLong(), net.minecraft.network.VarInt.read(b), Ease.STREAM_CODEC.decode(b)));
}
