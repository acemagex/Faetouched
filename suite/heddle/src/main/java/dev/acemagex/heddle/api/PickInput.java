package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a pick volume takes: which buttons, and as a click or a hold. Stored
 * {@code { "buttons": ["attack", "use"], "mode": "click" }}.
 *
 * <p>Since 0.10.0.
 */
public record PickInput(Set<PickButton> buttons, PickMode mode) {

    public PickInput {
        Objects.requireNonNull(mode, "mode");
        if (buttons == null || buttons.isEmpty()) throw new IllegalArgumentException("a pick takes at least one button");
        buttons = java.util.Collections.unmodifiableSet(EnumSet.copyOf(buttons));   // in the enum's order, so it is written the same each run
    }

    public static PickInput click(final PickButton... buttons) {
        return new PickInput(Set.of(buttons), PickMode.CLICK);
    }

    public static PickInput hold(final PickButton... buttons) {
        return new PickInput(Set.of(buttons), PickMode.HOLD);
    }

    public boolean takes(final PickButton b) {
        return buttons.contains(b);
    }

    public static final Codec<PickInput> CODEC = RecordCodecBuilder.create(i -> i.group(
            PickButton.CODEC.listOf().comapFlatMap(l -> l.isEmpty() ? DataResult.error(() -> "a pick takes at least one button")
                    : DataResult.success((Set<PickButton>) EnumSet.copyOf(l)), s -> List.copyOf(s)).fieldOf("buttons").forGetter(PickInput::buttons),
            PickMode.CODEC.optionalFieldOf("mode", PickMode.CLICK).forGetter(PickInput::mode)).apply(i, PickInput::new));

    /** Sent as a byte of button bits (1 attack, 2 use) and the mode's byte. */
    public static final StreamCodec<ByteBuf, PickInput> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeByte((p.takes(PickButton.ATTACK) ? 1 : 0) | (p.takes(PickButton.USE) ? 2 : 0));
        PickMode.STREAM_CODEC.encode(b, p.mode());
    }, b -> {
        final int bits = b.readByte();
        final EnumSet<PickButton> set = EnumSet.noneOf(PickButton.class);
        if ((bits & 1) != 0) set.add(PickButton.ATTACK);
        if ((bits & 2) != 0) set.add(PickButton.USE);
        return new PickInput(set, PickMode.STREAM_CODEC.decode(b));
    });
}
