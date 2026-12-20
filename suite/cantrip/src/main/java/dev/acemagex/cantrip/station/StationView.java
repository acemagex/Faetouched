package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * What an open workstation shows its player ({@code cantrip:preview}) [contract 3.8]: worked out on the server by the same code
 * that casts, and sent when any of it changes. The client draws it and works out nothing.
 *
 * @param container  the menu it is of
 * @param bench      the staff on the bench, if one is there
 * @param compare    the one beside it
 * @param considered the gem about to be set: the one on the cursor, else the one being cut
 * @param worn       every effect something worn belongs to, whole or not
 */
public record StationView(int container, Optional<Staff> bench, Optional<Staff> compare, Optional<Considered> considered, List<Curios.Worn> worn) implements CustomPacketPayload {

    private static final StreamCodec<ByteBuf, List<ResourceLocation>> IDS = ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<ByteBuf, Optional<ResourceLocation>> MAYBE = ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);
    private static final StreamCodec<ByteBuf, BigDecimal> NUMBER = ByteBufCodecs.stringUtf8(64).map(StationView::number, BigDecimal::toPlainString);
    private static final StreamCodec<ByteBuf, Map<ResourceLocation, BigDecimal>> STATS =
            ByteBufCodecs.<ByteBuf, ResourceLocation, BigDecimal, Map<ResourceLocation, BigDecimal>>map(n -> new TreeMap<>(), ResourceLocation.STREAM_CODEC, NUMBER);

    private static BigDecimal number(final String s) {
        try {
            return new BigDecimal(s);
        } catch (final NumberFormatException e) {
            throw new DecoderException("Cantrip: no number: " + s);
        }
    }

    private static <E extends Enum<E>> StreamCodec<ByteBuf, E> one(final E[] of) {
        return ByteBufCodecs.VAR_INT.map(i -> {
            if (i < 0 || i >= of.length) throw new DecoderException("Cantrip: no " + i + " of " + of.length);
            return of[i];
        }, Enum::ordinal);
    }

    private static Map<ResourceLocation, BigDecimal> plain(final Map<ResourceLocation, BigDecimal> stats) {
        final Map<ResourceLocation, BigDecimal> out = new TreeMap<>();
        // Two ways of writing one number are one number: 5.0 and 5 must not count as a change.
        stats.forEach((k, v) -> out.put(k, new BigDecimal(v.stripTrailingZeros().toPlainString())));
        return Collections.unmodifiableMap(out);
    }

    /** A staff. {@code yours}: the one its viewer is attuned to. */
    public record Staff(boolean yours, Optional<ResourceLocation> frame, Optional<ResourceLocation> wood, Optional<ResourceLocation> enchantment, List<Face> faces, List<Reached> bonuses) {
        static final StreamCodec<ByteBuf, Staff> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Staff::yours, MAYBE, Staff::frame, MAYBE, Staff::wood, MAYBE, Staff::enchantment,
                Face.CODEC.apply(ByteBufCodecs.list(16)), Staff::faces, Reached.CODEC.apply(ByteBufCodecs.list()), Staff::bonuses, Staff::new);

        public Staff {
            faces = List.copyOf(faces);
            bonuses = List.copyOf(bonuses);
        }
    }

    /** A face as it works out: the tags and damage types after the glyph's, every stat as a cast would have it. */
    public record Face(Optional<ResourceLocation> spell, Optional<ResourceLocation> glyph, ResolvedSpell.Design design, List<ResourceLocation> tags, List<ResourceLocation> elements,
            Map<ResourceLocation, BigDecimal> stats) {
        static final StreamCodec<ByteBuf, Face> CODEC = StreamCodec.composite(MAYBE, Face::spell, MAYBE, Face::glyph, one(ResolvedSpell.Design.values()), Face::design,
                IDS, Face::tags, IDS, Face::elements, STATS, Face::stats, Face::new);

        public Face {
            tags = List.copyOf(tags);
            elements = List.copyOf(elements);
            stats = plain(stats);
        }
    }

    /** A bonus of the frame's or the wood's, and how many of the faces it reaches. {@code varies}: the file gives a rule for it and no number. */
    public record Reached(boolean wood, Bonus.Scope scope, Optional<ResourceLocation> of, ResourceLocation stat, double percent, double flat, boolean varies, int faces) {
        static final StreamCodec<ByteBuf, Reached> CODEC = StreamCodec.of((b, r) -> {
            b.writeBoolean(r.wood);
            b.writeByte(r.scope.ordinal());
            MAYBE.encode(b, r.of);
            ResourceLocation.STREAM_CODEC.encode(b, r.stat);
            b.writeDouble(r.percent);
            b.writeDouble(r.flat);
            b.writeBoolean(r.varies);
            b.writeByte(r.faces);
        }, b -> new Reached(b.readBoolean(), Bonus.Scope.values()[Math.floorMod(b.readByte(), Bonus.Scope.values().length)], MAYBE.decode(b), ResourceLocation.STREAM_CODEC.decode(b),
                b.readDouble(), b.readDouble(), b.readBoolean(), b.readByte()));
    }

    /** What a gem would be on a face. {@code ELSEWHERE}: its spell is on another face already, so it cannot be set there. */
    public enum Would { WORKS, SLEEPS, PLAIN, ELSEWHERE }

    public record Considered(ResourceLocation spell, List<If> faces) {
        static final StreamCodec<ByteBuf, Considered> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Considered::spell, If.CODEC.apply(ByteBufCodecs.list(16)), Considered::faces, Considered::new);

        public Considered {
            faces = List.copyOf(faces);
        }
    }

    public record If(Would would, Map<ResourceLocation, BigDecimal> stats) {
        static final StreamCodec<ByteBuf, If> CODEC = StreamCodec.composite(one(Would.values()), If::would, STATS, If::stats, If::new);

        public If {
            stats = plain(stats);
        }
    }

    private static final StreamCodec<ByteBuf, Curios.Worn> WORN = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Curios.Worn::effect, IDS, Curios.Worn::sources, IDS, Curios.Worn::results, Curios.Worn::new);

    public StationView {
        worn = List.copyOf(worn);
    }

    public static final Type<StationView> TYPE = new Type<>(Cantrip.id("preview"));
    public static final StreamCodec<ByteBuf, StationView> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, StationView::container, ByteBufCodecs.optional(Staff.CODEC), StationView::bench,
            ByteBufCodecs.optional(Staff.CODEC), StationView::compare, ByteBufCodecs.optional(Considered.CODEC), StationView::considered, WORN.apply(ByteBufCodecs.list()), StationView::worn, StationView::new);

    @Override
    public Type<StationView> type() {
        return TYPE;
    }
}
