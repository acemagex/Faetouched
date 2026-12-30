package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Bonus;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What the pack's cuts, frames, woods and enchantments give ({@code cantrip:making}, sent as {@link PartsValue} is): for a recipe
 * viewer's pages, which say what a part does before a player has it.
 */
public record MadeParts(SortedMap<ResourceLocation, Cut> cuts, SortedMap<ResourceLocation, Part> frames, SortedMap<ResourceLocation, Part> woods,
        SortedMap<ResourceLocation, Enchantment> enchantments) {

    private static <T> SortedMap<ResourceLocation, T> kept(final Map<ResourceLocation, T> of) {
        return Collections.unmodifiableSortedMap(new TreeMap<>(of));
    }

    /** A spell a gem is cut into: its tags as its file lists them, and its stats before any staff's, each written out plainly. */
    public record Cut(List<ResourceLocation> tags, SortedMap<ResourceLocation, String> stats) {
        static final StreamCodec<ByteBuf, Cut> CODEC = StreamCodec.composite(Wire.IDS, Cut::tags, Wire.byId(ByteBufCodecs.STRING_UTF8), Cut::stats, Cut::new);

        public Cut {
            tags = List.copyOf(tags);
            stats = kept(stats);
        }
    }

    /** A bonus. {@code varies}: the file gives a rule for it and no number. */
    public record Gives(Bonus.Scope scope, Optional<ResourceLocation> of, ResourceLocation stat, double percent, double flat, boolean varies) {
        private static final StreamCodec<ByteBuf, Bonus.Scope> SCOPE = ByteBufCodecs.VAR_INT.map(i -> {
            if (i < 0 || i >= Bonus.Scope.values().length) throw new DecoderException("Cantrip: no scope " + i);
            return Bonus.Scope.values()[i];
        }, Bonus.Scope::ordinal);
        static final StreamCodec<ByteBuf, Gives> CODEC = StreamCodec.composite(SCOPE, Gives::scope, ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Gives::of,
                ResourceLocation.STREAM_CODEC, Gives::stat, ByteBufCodecs.DOUBLE, Gives::percent, ByteBufCodecs.DOUBLE, Gives::flat, ByteBufCodecs.BOOL, Gives::varies, Gives::new);

        static Gives of(final Bonus b) {
            return new Gives(b.scope(), Optional.ofNullable(b.key()), b.stat(), PairWords.number(b.percent()), PairWords.number(b.flat()), !b.percent().constant() || !b.flat().constant());
        }
    }

    /** A frame or a wood. {@code logs}: what a staff of the wood is carved from; none of a frame. {@code resists}: what its bearer gets. */
    public record Part(Optional<Defs.Things> logs, List<Gives> gives, SortedMap<ResourceLocation, Integer> resists) {
        static final StreamCodec<ByteBuf, Part> CODEC = StreamCodec.composite(ByteBufCodecs.optional(Wire.THINGS), Part::logs, Gives.CODEC.apply(ByteBufCodecs.list()), Part::gives,
                Wire.byId(ByteBufCodecs.VAR_INT), Part::resists, Part::new);

        public Part {
            gives = List.copyOf(gives);
            resists = kept(resists);
        }

        public static Part of(final Defs.Frame f) {
            return part(Optional.empty(), f.bonuses(), f.resistances());
        }

        public static Part of(final Defs.Wood w) {
            return part(Optional.of(w.logs()), w.bonuses(), w.resistances());
        }
    }

    /** What an enchantment does when its bearer breaks a creature, in things with names, and the ticks before it does so again. */
    public record Enchantment(int cooldown, List<ResourceLocation> statuses, List<ResourceLocation> pieces) {
        static final StreamCodec<ByteBuf, Enchantment> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Enchantment::cooldown, Wire.IDS, Enchantment::statuses, Wire.IDS, Enchantment::pieces, Enchantment::new);

        public Enchantment {
            statuses = List.copyOf(statuses);
            pieces = List.copyOf(pieces);
        }

        public static Enchantment of(final Defs.Enchantment e) {
            final Set<ResourceLocation> statuses = new LinkedHashSet<>();
            final Set<ResourceLocation> pieces = new LinkedHashSet<>();
            e.breakEffect().forEach(c -> PairWords.name(c, statuses, pieces));
            return new Enchantment(e.cooldown(), List.copyOf(statuses), List.copyOf(pieces));
        }
    }

    public static final MadeParts EMPTY = new MadeParts(new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>());

    public MadeParts {
        cuts = kept(cuts);
        frames = kept(frames);
        woods = kept(woods);
        enchantments = kept(enchantments);
    }

    public static MadeParts of(final Definitions d) {
        final SortedMap<ResourceLocation, Cut> cuts = new TreeMap<>();
        d.spells().values().stream().filter(s -> s.gem().isPresent()).forEach(s -> {
            final SortedMap<ResourceLocation, String> stats = new TreeMap<>();
            s.stats().forEach((stat, n) -> stats.put(stat, plain(n)));
            cuts.put(s.id(), new Cut(s.tags(), stats));
        });
        return new MadeParts(cuts, all(d.frames(), Part::of), all(d.woods(), Part::of), all(d.enchantments(), Enchantment::of));
    }

    private static <A, B> SortedMap<ResourceLocation, B> all(final Map<ResourceLocation, A> of, final Function<A, B> as) {
        final SortedMap<ResourceLocation, B> out = new TreeMap<>();
        of.forEach((id, x) -> out.put(id, as.apply(x)));
        return out;
    }

    private static Part part(final Optional<Defs.Things> logs, final List<Bonus> bonuses, final Map<ResourceLocation, Integer> resists) {
        return new Part(logs, bonuses.stream().map(Gives::of).toList(), new TreeMap<>(resists));
    }

    private static String plain(final BigDecimal n) {
        return n.stripTrailingZeros().toPlainString();
    }

    public static final StreamCodec<ByteBuf, MadeParts> STREAM_CODEC = StreamCodec.composite(Wire.byId(Cut.CODEC), MadeParts::cuts, Wire.byId(Part.CODEC), MadeParts::frames,
            Wire.byId(Part.CODEC), MadeParts::woods, Wire.byId(Enchantment.CODEC), MadeParts::enchantments, MadeParts::new);
}
