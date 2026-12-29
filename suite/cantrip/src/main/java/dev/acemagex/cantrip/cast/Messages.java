package dev.acemagex.cantrip.cast;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.engine.StatDef;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Cantrip's messages for casting [contract 4; the sketch of 0.4.0, section 4]. */
public final class Messages {

    private Messages() {
    }

    /** What became of a press. {@code KEPT}: it waits its turn, and a second answer to the same press follows. {@code DROPPED}:
     *  a kept one was let go (its face pressed again, the staff put away). {@code CHANNEL}: a held spell has begun, and another
     *  answer follows: {@code CAST} for a wind-up that goes off, {@code ENDED} for whatever is over without a cast. */
    public enum Answer { CAST, KEPT, DROPPED, NO_SPELL, NO_CHARGE, COOLDOWN, RECOVERY, SILENCED, NOT_ALLOWED, CLAIMED, NO_PLACE, TOO_MANY, CHANNEL, ENDED, TOO_SMALL }

    static <E> E one(final E[] of, final int i) {
        if (i < 0 || i >= of.length) throw new DecoderException("Cantrip: no " + i + " of " + of.length);
        return of[i];
    }

    /**
     * A press. {@code use}: by the staff's own use, so it is that hand's staff or nothing; a key takes either hand's.
     *
     * @param press the client's own count, sent back with the answer
     */
    public record CastRequest(int press, int slot, InteractionHand hand, boolean use, float yaw, float pitch) implements CustomPacketPayload {
        public static final Type<CastRequest> TYPE = new Type<>(Cantrip.id("cast"));
        public static final StreamCodec<ByteBuf, CastRequest> CODEC = StreamCodec.of((b, m) -> {
            VarInt.write(b, m.press);
            b.writeByte(m.slot);
            b.writeBoolean(m.hand == InteractionHand.OFF_HAND);
            b.writeBoolean(m.use);
            b.writeFloat(m.yaw);
            b.writeFloat(m.pitch);
        }, b -> new CastRequest(VarInt.read(b), b.readByte(), b.readBoolean() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, b.readBoolean(), b.readFloat(), b.readFloat()));

        @Override
        public Type<CastRequest> type() {
            return TYPE;
        }
    }

    /** The face the staff's own use casts from now on. */
    public record SelectRequest(int slot) implements CustomPacketPayload {
        public static final Type<SelectRequest> TYPE = new Type<>(Cantrip.id("select"));
        public static final StreamCodec<ByteBuf, SelectRequest> CODEC = StreamCodec.of((b, m) -> b.writeByte(m.slot), b -> new SelectRequest(b.readByte()));

        @Override
        public Type<SelectRequest> type() {
            return TYPE;
        }
    }

    /** The button or the key of a press is up [the sketch of 0.5.0, section 7]. */
    public record ReleaseRequest(int press) implements CustomPacketPayload {
        public static final Type<ReleaseRequest> TYPE = new Type<>(Cantrip.id("release"));
        public static final StreamCodec<ByteBuf, ReleaseRequest> CODEC = StreamCodec.of((b, m) -> VarInt.write(b, m.press), b -> new ReleaseRequest(VarInt.read(b)));

        @Override
        public Type<ReleaseRequest> type() {
            return TYPE;
        }
    }

    /** {@code waits}: the ticks until it could be cast, where that is what stands against it; of {@code CHANNEL}, how long it runs;
     *  of {@code ENDED}, 1 where something broke it off. {@code micros}: what the server spent on it. */
    public record CastAnswer(int press, Answer answer, int waits, int micros) implements CustomPacketPayload {
        public static final Type<CastAnswer> TYPE = new Type<>(Cantrip.id("cast_answer"));
        public static final StreamCodec<ByteBuf, CastAnswer> CODEC = StreamCodec.of((b, m) -> {
            VarInt.write(b, m.press);
            b.writeByte(m.answer.ordinal());
            VarInt.write(b, m.waits);
            VarInt.write(b, m.micros);
        }, b -> new CastAnswer(VarInt.read(b), one(Answer.values(), b.readByte()), VarInt.read(b), VarInt.read(b)));

        @Override
        public Type<CastAnswer> type() {
            return TYPE;
        }
    }

    /** One face's count: the charges it has of how many, the ticks until it is ready again, and those until its next charge
     *  (-1: none is coming; -2: once out of combat). */
    public record FaceCharges(int current, int max, int readyIn, int nextIn) { }

    /** Every face's count, sent when one changes other than by time going by; {@code recovery}: the ticks left of the player's. */
    public record Charges(List<FaceCharges> faces, int recovery) implements CustomPacketPayload {
        public static final Type<Charges> TYPE = new Type<>(Cantrip.id("charges"));
        public static final StreamCodec<ByteBuf, Charges> CODEC = StreamCodec.of((b, m) -> {
            b.writeByte(m.faces.size());
            for (final FaceCharges f : m.faces) {
                VarInt.write(b, f.current);
                VarInt.write(b, f.max);
                VarInt.write(b, f.readyIn);
                VarInt.write(b, f.nextIn + 2);
            }
            VarInt.write(b, m.recovery);
        }, b -> {
            final int n = b.readByte();
            final List<FaceCharges> faces = new ArrayList<>();
            for (int i = 0; i < n; i++) faces.add(new FaceCharges(VarInt.read(b), VarInt.read(b), VarInt.read(b), VarInt.read(b) - 2));
            return new Charges(faces, VarInt.read(b));
        });

        public Charges {
            faces = List.copyOf(faces);
        }

        @Override
        public Type<Charges> type() {
            return TYPE;
        }
    }

    /** How a face's spell is held: {@code ticks} long, again each {@code pulse} if it is a stream. */
    public record Hold(boolean stream, int ticks, int pulse) {
        static final StreamCodec<ByteBuf, Hold> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Hold::stream, ByteBufCodecs.VAR_INT, Hold::ticks, ByteBufCodecs.VAR_INT, Hold::pulse, Hold::new);

        static Optional<Hold> of(final ResolvedSpell s) {
            return s.held().map(c -> new Hold(c == Defs.Channel.STREAM, s.whole(StatDef.CAST_TIME, 1), s.whole(StatDef.PULSE, 0)));
        }
    }

    /** One face as the HUD draws it and the hand shows it. {@code hold}: for a spell that is held. */
    public record FaceView(Optional<ResourceLocation> spell, Optional<ResourceLocation> glyph, ResolvedSpell.Design design, int colour, SpellShape shape, int cooldown, int recovery,
            Optional<Hold> hold) {
        static final FaceView EMPTY = new FaceView(Optional.empty(), Optional.empty(), ResolvedSpell.Design.NO_GLYPH, 0xFFFFFF,
                new SpellShape(SpellShape.Kind.OTHER, 0, 0, 0, 0, 1, 0, false), 0, 0, Optional.empty());
        static final StreamCodec<ByteBuf, FaceView> CODEC = StreamCodec.of((b, f) -> {
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).encode(b, f.spell);
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).encode(b, f.glyph);
            b.writeByte(f.design.ordinal());
            b.writeInt(f.colour);
            SpellShape.STREAM_CODEC.encode(b, f.shape);
            VarInt.write(b, f.cooldown);
            VarInt.write(b, f.recovery);
            ByteBufCodecs.optional(Hold.CODEC).encode(b, f.hold);
        }, b -> new FaceView(ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).decode(b), ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).decode(b),
                one(ResolvedSpell.Design.values(), b.readByte()), b.readInt(), SpellShape.STREAM_CODEC.decode(b), VarInt.read(b), VarInt.read(b), ByteBufCodecs.optional(Hold.CODEC).decode(b)));
    }

    /** The staff a player bears, worked out with all that is on them; no faces: they bear none.
     *  @param wood its wood's colour, for the effects this client plays itself, as {@code Shows.Hues} holds it */
    public record LoadoutView(List<FaceView> faces, int wood) implements CustomPacketPayload {
        public static final LoadoutView NONE = new LoadoutView(List.of(), 0);
        public static final Type<LoadoutView> TYPE = new Type<>(Cantrip.id("loadout"));
        public static final StreamCodec<ByteBuf, LoadoutView> CODEC = StreamCodec.composite(FaceView.CODEC.apply(ByteBufCodecs.list(16)), LoadoutView::faces,
                ByteBufCodecs.INT, LoadoutView::wood, LoadoutView::new);

        public LoadoutView {
            faces = List.copyOf(faces);
        }

        @Override
        public Type<LoadoutView> type() {
            return TYPE;
        }
    }

    /** A guard of the engine dropped something this player's magic would have done. At most one a second. */
    public record Dropped() implements CustomPacketPayload {
        public static final Type<Dropped> TYPE = new Type<>(Cantrip.id("dropped"));
        public static final StreamCodec<ByteBuf, Dropped> CODEC = StreamCodec.unit(new Dropped());

        @Override
        public Type<Dropped> type() {
            return TYPE;
        }
    }

    /** The client's half; set by it as it loads. A dedicated server has none and is sent none of these. */
    public interface Client {
        void answer(CastAnswer m);

        void charges(Charges m);

        void loadout(LoadoutView m);

        void dropped();
    }

    private static volatile Client client = new Client() {
        @Override
        public void answer(final CastAnswer m) {
        }

        @Override
        public void charges(final Charges m) {
        }

        @Override
        public void loadout(final LoadoutView m) {
        }

        @Override
        public void dropped() {
        }
    };

    public static void client(final Client c) {
        client = c;
    }

    public static void register(final RegisterPayloadHandlersEvent e, final Casting casting) {
        final PayloadRegistrar r = e.registrar("6");
        r.playToServer(CastRequest.TYPE, CastRequest.CODEC, (m, c) -> { if (c.player() instanceof ServerPlayer p) casting.request(p, m); });
        r.playToServer(SelectRequest.TYPE, SelectRequest.CODEC, (m, c) -> { if (c.player() instanceof ServerPlayer p) casting.select(p, m.slot()); });
        r.playToServer(ReleaseRequest.TYPE, ReleaseRequest.CODEC, (m, c) -> { if (c.player() instanceof ServerPlayer p) casting.release(p, m.press()); });
        r.playToClient(CastAnswer.TYPE, CastAnswer.CODEC, (m, c) -> client.answer(m));
        r.playToClient(Charges.TYPE, Charges.CODEC, (m, c) -> client.charges(m));
        r.playToClient(LoadoutView.TYPE, LoadoutView.CODEC, (m, c) -> client.loadout(m));
        r.playToClient(Dropped.TYPE, Dropped.CODEC, (m, c) -> client.dropped());
    }
}
