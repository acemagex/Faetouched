package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Amount;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.cantrip.piece.Builtins;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What each pair of a spell and a glyph does, as far as its file says it in things with names ({@code cantrip:pairs}, sent as
 * {@link PartsValue} is): for the codex, and for a pair no one has written a line for.
 *
 * @param pairs each pair by {@code <spell>|<glyph>}
 */
public record PairWords(Map<String, Pair> pairs) {

    /** One stat's change. {@code varies}: the file gives a rule for it and no number. */
    public record Change(ResourceLocation stat, double percent, double flat, boolean varies) {
        static final StreamCodec<ByteBuf, Change> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Change::stat, ByteBufCodecs.DOUBLE, Change::percent,
                ByteBufCodecs.DOUBLE, Change::flat, ByteBufCodecs.BOOL, Change::varies, Change::new);
    }

    /** One setting of a piece, by the name its file gives it. */
    public record Setting(String key, String value) {
        static final StreamCodec<ByteBuf, Setting> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Setting::key, ByteBufCodecs.STRING_UTF8, Setting::value, Setting::new);
    }

    /**
     * @param id       the pair's file, which its written line is named by
     * @param changes  its stats', in the order of their IDs
     * @param elements the damage types it adds
     * @param tags     the other tags it adds
     * @param statuses the statuses its added pieces leave
     * @param pieces   its other added pieces
     * @param settings what it changes of how the spell's own pieces work, as its file writes it
     * @param triggers whether it answers events
     */
    public record Pair(ResourceLocation id, List<Change> changes, List<ResourceLocation> elements, List<ResourceLocation> tags, List<ResourceLocation> statuses, List<ResourceLocation> pieces,
            List<Setting> settings, boolean triggers) {
        private static final StreamCodec<ByteBuf, List<ResourceLocation>> IDS = ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list());
        static final StreamCodec<ByteBuf, Pair> CODEC = StreamCodec.of((b, p) -> {
            ResourceLocation.STREAM_CODEC.encode(b, p.id);
            Change.CODEC.apply(ByteBufCodecs.list()).encode(b, p.changes);
            IDS.encode(b, p.elements);
            IDS.encode(b, p.tags);
            IDS.encode(b, p.statuses);
            IDS.encode(b, p.pieces);
            Setting.CODEC.apply(ByteBufCodecs.list()).encode(b, p.settings);
            b.writeBoolean(p.triggers);
        }, b -> new Pair(ResourceLocation.STREAM_CODEC.decode(b), Change.CODEC.apply(ByteBufCodecs.list()).decode(b), IDS.decode(b), IDS.decode(b), IDS.decode(b), IDS.decode(b),
                Setting.CODEC.apply(ByteBufCodecs.list()).decode(b), b.readBoolean()));

        public Pair {
            changes = List.copyOf(changes);
            elements = List.copyOf(elements);
            tags = List.copyOf(tags);
            settings = List.copyOf(settings);
            statuses = List.copyOf(statuses);
            pieces = List.copyOf(pieces);
        }

        static Pair of(final Defs.Pair p) {
            final List<Change> changes = new ArrayList<>();
            new TreeMap<>(p.stats()).forEach((stat, c) -> changes.add(new Change(stat, number(c.percent()), number(c.flat()), !c.percent().constant() || !c.flat().constant())));
            final Set<ResourceLocation> statuses = new LinkedHashSet<>();
            final Set<ResourceLocation> pieces = new LinkedHashSet<>();
            new TreeMap<>(p.addChildren()).values().forEach(l -> l.forEach(c -> name(c, statuses, pieces)));
            final List<Setting> settings = new ArrayList<>();
            new TreeMap<>(p.pieceSettings()).values().forEach(o -> o.asMap().forEach((k, v) -> settings.add(new Setting(k, v.isJsonPrimitive() ? v.getAsString() : v.toString()))));
            return new Pair(p.id(), changes, p.addDamageTypes(), p.addTags().stream().filter(t -> !p.addDamageTypes().contains(t)).toList(), List.copyOf(statuses), List.copyOf(pieces), settings,
                    !p.triggers().isEmpty());
        }
    }

    /** What a piece and those in it are called: one that leaves a status by the status, any other by itself. */
    static void name(final Model.PieceCall c, final Set<ResourceLocation> statuses, final Set<ResourceLocation> pieces) {
        if (c.read() instanceof Builtins.StatusSettings s) statuses.add(s.status());
        else pieces.add(c.piece());
        new TreeMap<>(c.children()).values().forEach(l -> l.forEach(k -> name(k, statuses, pieces)));
    }

    static double number(final Amount a) {
        return a instanceof Amount.Const k ? k.value() : 0;
    }

    public static final PairWords EMPTY = new PairWords(Map.of());

    public PairWords {
        pairs = Map.copyOf(pairs);
    }

    public static PairWords of(final Definitions d) {
        final Map<String, Pair> out = new HashMap<>();
        d.pairs().values().forEach(p -> out.put(PartsValue.key(p.spell(), p.glyph()), Pair.of(p)));
        return new PairWords(out);
    }

    public java.util.Optional<Pair> of(final ResourceLocation spell, final ResourceLocation glyph) {
        return java.util.Optional.ofNullable(pairs.get(PartsValue.key(spell, glyph)));
    }

    public static final StreamCodec<ByteBuf, PairWords> STREAM_CODEC = ByteBufCodecs.<ByteBuf, String, Pair, HashMap<String, Pair>>map(HashMap::new, ByteBufCodecs.STRING_UTF8, Pair.CODEC)
            .map(PairWords::new, p -> new HashMap<>(p.pairs()));
}
