package dev.acemagex.stint.golem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a charm holds: its wearer's last finished pieces, the newest first, and which of them is chosen. */
public record Remembered(List<Piece> pieces, int chosen) {

    /** So many it keeps. */
    public static final int MOST = 10;
    static final Remembered NONE = new Remembered(List.of(), 0);

    /** @param kept a recording was made of it, so its file is no longer the charm's alone */
    public record Piece(Craft craft, boolean kept) {
        static final Codec<Piece> CODEC = RecordCodecBuilder.create(i -> i.group(
                Craft.CODEC.fieldOf("craft").forGetter(Piece::craft),
                Codec.BOOL.optionalFieldOf("kept", false).forGetter(Piece::kept)).apply(i, Piece::new));
    }

    public static final Codec<Remembered> CODEC = RecordCodecBuilder.create(i -> i.group(
            Piece.CODEC.listOf().fieldOf("pieces").forGetter(Remembered::pieces),
            Codec.INT.optionalFieldOf("chosen", 0).forGetter(Remembered::chosen)).apply(i, Remembered::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Remembered> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public Remembered {
        pieces = List.copyOf(pieces.size() > MOST ? pieces.subList(0, MOST) : pieces);
        chosen = pieces.isEmpty() ? 0 : Math.floorMod(chosen, pieces.size());
    }

    public Optional<Craft> choice() {
        return pieces.isEmpty() ? Optional.empty() : Optional.of(pieces.get(chosen).craft());
    }

    /** With one more piece, which is chosen. The oldest falls out once there are too many. */
    Remembered with(final Craft made) {
        final List<Piece> next = new ArrayList<>(pieces);
        next.addFirst(new Piece(made, false));
        return new Remembered(next, 0);
    }

    /** The one that falls out with the next piece, if nobody made a recording of it: its file is of no more use. */
    Optional<Craft> lost() {
        return pieces.size() < MOST || pieces.getLast().kept() ? Optional.empty() : Optional.of(pieces.getLast().craft());
    }

    Remembered turned(final int by) {
        return new Remembered(pieces, chosen + by);
    }

    /** A recording was made of the chosen one. */
    Remembered keeping() {
        final List<Piece> next = new ArrayList<>(pieces);
        next.set(chosen, new Piece(next.get(chosen).craft(), true));
        return new Remembered(next, chosen);
    }
}
