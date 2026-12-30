package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Look;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What a client knows of the pack's parts ({@code cantrip:parts}, sent on joining and after a reload): enough to write a
 * staff's tooltip, to colour its HUD, to show a spell as it should look, and to say which cuts and glyphs there are. What a pair does comes in {@link PairWords}.
 *
 * @param spells each spell
 * @param gems   each gem type
 * @param glyphs every glyph
 * @param pairs  the pairs that have a design, as {@code <spell>|<glyph>}
 */
public record PartsValue(SortedMap<ResourceLocation, Spell> spells, SortedMap<ResourceLocation, Gem> gems, SortedSet<ResourceLocation> glyphs, Set<String> pairs) {

    /** @param colour its gem type's, else its first element's
     *  @param gem    the gem type it is a cut of; none for a spell only a trigger casts
     *  @param look   its own and its element's, settled */
    public record Spell(int colour, Optional<ResourceLocation> gem, int level, Look look) {
        static final StreamCodec<ByteBuf, Spell> CODEC = StreamCodec.composite(ByteBufCodecs.INT, Spell::colour,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Spell::gem, ByteBufCodecs.VAR_INT, Spell::level, Look.CODEC, Spell::look, Spell::new);
    }

    /** @param raw the items that are it uncut, or one tag of the game's
     *  @param cut the item a cut one is */
    public record Gem(Defs.Things raw, ResourceLocation cut, int colour) {
        static final StreamCodec<ByteBuf, Gem> CODEC = StreamCodec.composite(Wire.THINGS, Gem::raw, ResourceLocation.STREAM_CODEC, Gem::cut, ByteBufCodecs.INT, Gem::colour, Gem::new);
    }

    public static final PartsValue EMPTY = new PartsValue(new TreeMap<>(), new TreeMap<>(), new TreeSet<>(), Set.of());
    static final int PLAIN = 0xFFFFFF;

    public PartsValue {
        spells = Collections.unmodifiableSortedMap(new TreeMap<>(spells));
        gems = Collections.unmodifiableSortedMap(new TreeMap<>(gems));
        glyphs = Collections.unmodifiableSortedSet(new TreeSet<>(glyphs));
        pairs = Set.copyOf(pairs);
    }

    public static PartsValue of(final Definitions d) {
        final SortedMap<ResourceLocation, Spell> spells = new TreeMap<>();
        d.spells().values().forEach(s -> spells.put(s.id(), new Spell(colour(d, s), s.gem(), s.level(), Look.of(d, s))));
        final SortedMap<ResourceLocation, Gem> gems = new TreeMap<>();
        d.gems().values().forEach(g -> gems.put(g.id(), new Gem(g.raw(), g.cut(), g.colour() & 0xFFFFFF)));
        final Set<String> pairs = new HashSet<>();
        d.pairs().values().forEach(p -> pairs.add(key(p.spell(), p.glyph())));
        return new PartsValue(spells, gems, new TreeSet<>(d.glyphs().keySet()), pairs);
    }

    /** A spell's colour: its gem type's, else its first element's, else white. */
    public static int colour(final Definitions d, final Defs.Spell s) {
        return s.gem().map(d.gems()::get).map(Defs.Gem::colour)
                .or(() -> s.damageTypes().stream().findFirst().map(d.elements()::get).map(Defs.Element::colour)).orElse(PLAIN) & 0xFFFFFF;
    }

    static String key(final ResourceLocation spell, final ResourceLocation glyph) {
        return spell + "|" + glyph;
    }

    public boolean designed(final ResourceLocation spell, final ResourceLocation glyph) {
        return pairs.contains(key(spell, glyph));
    }

    public int colour(final ResourceLocation spell) {
        return spells.containsKey(spell) ? spells.get(spell).colour() : PLAIN;
    }

    /** How a spell looks and sounds; as any other of its delivery for one that is not known. */
    public Look look(final ResourceLocation spell) {
        return spells.containsKey(spell) ? spells.get(spell).look() : Look.NONE;
    }

    /** The item a spell's cut gem is; none for a spell that is a cut of none. */
    public Optional<ResourceLocation> cut(final ResourceLocation spell) {
        return Optional.ofNullable(spells.get(spell)).flatMap(Spell::gem).map(gems::get).map(Gem::cut);
    }

    /** Whether a spell is a cut that its reader has not found: it is told of, and not named. */
    public boolean secret(final ResourceLocation spell, final Set<ResourceLocation> known) {
        return !known.contains(spell) && cut(spell).isPresent();
    }

    /** A gem type's cuts, the lightest first. */
    public List<ResourceLocation> cuts(final ResourceLocation gem) {
        return spells.entrySet().stream().filter(e -> e.getValue().gem().filter(gem::equals).isPresent())
                .sorted(Map.Entry.<ResourceLocation, Spell>comparingByValue(java.util.Comparator.comparingInt(Spell::level)).thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).toList();
    }

    public static final StreamCodec<ByteBuf, PartsValue> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, Spell.CODEC), p -> new HashMap<>(p.spells()),
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, Gem.CODEC), p -> new HashMap<>(p.gems()),
            ByteBufCodecs.collection(HashSet::new, ResourceLocation.STREAM_CODEC), p -> new HashSet<>(p.glyphs()),
            ByteBufCodecs.collection(HashSet::new, ByteBufCodecs.STRING_UTF8), p -> new HashSet<>(p.pairs()),
            (spells, gems, glyphs, pairs) -> new PartsValue(new TreeMap<>(spells), new TreeMap<>(gems), new TreeSet<>(glyphs), pairs));
}
