package dev.acemagex.anneal.piece;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.stint.api.marks.MarkState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The {@code anneal:piece} component: what the piece is to become, and its heat and history. It is written only when
 * something happens to the piece, so a stack lying in a chest never changes and never needs sending again.
 *
 * @param marks what the marks of a plate have taken; {@link MarkState#START} for any other piece
 */
public record PieceState(ResourceLocation work, Piece piece, MarkState marks) {

    public PieceState(final ResourceLocation work, final Piece piece) {
        this(work, piece, MarkState.START);
    }

    private static final Codec<Quenched> QUENCHED = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("warp", 0.0).forGetter(Quenched::warp),
            Codec.DOUBLE.optionalFieldOf("hardness", 0.0).forGetter(Quenched::hardness),
            Codec.DOUBLE.optionalFieldOf("peak", 0.0).forGetter(Quenched::peak)
    ).apply(i, Quenched::new));

    private static final Codec<Piece> PIECE = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("degrees").forGetter(Piece::degrees),
            Codec.LONG.fieldOf("at").forGetter(Piece::at),
            Codec.INT.optionalFieldOf("burnt", 0).forGetter(Piece::burnt),
            Codec.INT.optionalFieldOf("heats", 0).forGetter(Piece::heats),
            Codec.BOOL.optionalFieldOf("fresh", true).forGetter(Piece::fresh),
            Codec.INT.optionalFieldOf("blows", 0).forGetter(Piece::blows),
            Codec.INT.optionalFieldOf("cracks", 0).forGetter(Piece::cracks),
            Codec.LONG.optionalFieldOf("told", Piece.UNTOLD).forGetter(Piece::told),
            QUENCHED.optionalFieldOf("quenched", Quenched.NEVER).forGetter(Piece::quenched)
    ).apply(i, Piece::new));

    public static final Codec<PieceState> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("work").forGetter(PieceState::work),
            PIECE.fieldOf("piece").forGetter(PieceState::piece),
            MarkState.CODEC.optionalFieldOf("marks", MarkState.START).forGetter(PieceState::marks)
    ).apply(i, PieceState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PieceState> STREAM_CODEC = StreamCodec.of((buf, s) -> {
        ResourceLocation.STREAM_CODEC.encode(buf, s.work());
        final Piece p = s.piece();
        buf.writeDouble(p.degrees());
        buf.writeLong(p.at());
        buf.writeVarInt(p.burnt());
        buf.writeVarInt(p.heats());
        buf.writeBoolean(p.fresh());
        buf.writeVarInt(p.blows());
        buf.writeVarInt(p.cracks());
        buf.writeLong(p.told());
        buf.writeDouble(p.quenched().warp());
        buf.writeDouble(p.quenched().hardness());
        buf.writeDouble(p.quenched().peak());
        MarkState.STREAM_CODEC.encode(buf, s.marks());
    }, buf -> new PieceState(ResourceLocation.STREAM_CODEC.decode(buf), new Piece(buf.readDouble(), buf.readLong(), buf.readVarInt(), buf.readVarInt(),
            buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readLong(), new Quenched(buf.readDouble(), buf.readDouble(), buf.readDouble())),
            MarkState.STREAM_CODEC.decode(buf)));

    public PieceState with(final Piece next) {
        return new PieceState(work, next, marks);
    }

    /** The same metal on its way to something else: what a pattern picked. */
    public PieceState with(final ResourceLocation next) {
        return new PieceState(next, piece, marks);
    }

    public PieceState with(final MarkState next) {
        return new PieceState(work, piece, next);
    }
}
