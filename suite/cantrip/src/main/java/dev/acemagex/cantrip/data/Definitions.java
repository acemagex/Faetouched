package dev.acemagex.cantrip.data;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * Everything one load read (sketch 2): every kind's definitions by ID, sorted so every iteration is the same on every
 * load (sketch D1), with the indexes the engine asks by, and the generation the pipeline's cache keys on.
 */
public record Definitions(long generation,
        SortedMap<ResourceLocation, Defs.Element> elements,
        SortedMap<ResourceLocation, Defs.Tag> tags,
        SortedMap<ResourceLocation, Defs.Spell> spells,
        SortedMap<ResourceLocation, Defs.Gem> gems,
        SortedMap<ResourceLocation, Defs.Glyph> glyphs,
        SortedMap<ResourceLocation, Defs.Pair> pairs,
        SortedMap<ResourceLocation, Defs.Status> statuses,
        SortedMap<ResourceLocation, Defs.ControlGroup> controlGroups,
        SortedMap<ResourceLocation, Defs.Recharge> recharges,
        SortedMap<ResourceLocation, Defs.Frame> frames,
        SortedMap<ResourceLocation, Defs.Wood> woods,
        SortedMap<ResourceLocation, Defs.Enchantment> enchantments,
        SortedMap<ResourceLocation, Defs.NamedEffect> namedEffects,
        SortedMap<ResourceLocation, Defs.CurioSource> curioSources,
        SortedMap<ResourceLocation, Defs.CurioResult> curioResults,
        SortedMap<ResourceLocation, Defs.Kind> kinds,
        SortedMap<ResourceLocation, Defs.Type> types,
        SortedMap<ResourceLocation, Defs.Species> species,
        SortedMap<ResourceLocation, Defs.ResistanceDisplay> resistanceDisplays,
        SortedMap<ResourceLocation, Defs.BreakDisplay> breakDisplays,
        List<String> refused) {

    public static final Definitions EMPTY = new Definitions(0, new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(),
            new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), new TreeMap<>(), List.of());

    public Definitions {
        elements = frozen(elements);
        tags = frozen(tags);
        spells = frozen(spells);
        gems = frozen(gems);
        glyphs = frozen(glyphs);
        pairs = frozen(pairs);
        statuses = frozen(statuses);
        controlGroups = frozen(controlGroups);
        recharges = frozen(recharges);
        frames = frozen(frames);
        woods = frozen(woods);
        enchantments = frozen(enchantments);
        namedEffects = frozen(namedEffects);
        curioSources = frozen(curioSources);
        curioResults = frozen(curioResults);
        kinds = frozen(kinds);
        types = frozen(types);
        species = frozen(species);
        resistanceDisplays = frozen(resistanceDisplays);
        breakDisplays = frozen(breakDisplays);
        refused = List.copyOf(refused);
    }

    private static <V> SortedMap<ResourceLocation, V> frozen(final SortedMap<ResourceLocation, V> m) {
        return Collections.unmodifiableSortedMap(new TreeMap<>(m));
    }

    /** The design for a spell and a glyph, if one was read (at most one: a second is refused at load). */
    public Optional<Defs.Pair> design(final ResourceLocation spell, final ResourceLocation glyph) {
        for (final Defs.Pair p : pairs.values()) {
            if (p.spell().equals(spell) && p.glyph().equals(glyph)) return Optional.of(p);
        }
        return Optional.empty();
    }

    /** A gem type's cuts: the spells that name it, in ID order [contract 2.6]. */
    public List<ResourceLocation> cuts(final ResourceLocation gem) {
        return spells.values().stream().filter(s -> s.gem().filter(gem::equals).isPresent()).map(Defs.Spell::id).toList();
    }

    /**
     * What a creature of this entity type is [contract 2.13]: its Species' answer when one names it (at most one: a second
     * is refused at load), else the Kind with the highest priority (then the lowest ID) and every Type whose lists hold it.
     * {@code inTag}: which of the game's entity type tags it is in.
     */
    public Nature nature(final ResourceLocation entityType, final Predicate<ResourceLocation> inTag) {
        for (final Defs.Species s : species.values()) if (s.entities().contains(entityType)) return Nature.of(s);
        Optional<ResourceLocation> kind = Optional.empty();
        int best = 0;
        for (final Defs.Kind k : kinds.values()) {                                           // in ID order, so an equal priority keeps the lower ID
            if (!k.entities().has(entityType, inTag) || kind.isPresent() && k.priority() <= best) continue;
            kind = Optional.of(k.id());
            best = k.priority();
        }
        return new Nature(kind, types.values().stream().filter(t -> t.entities().has(entityType, inTag)).map(Defs.Type::id).toList(), Optional.empty());
    }

    /**
     * Every different creature the files describe, by a name for it: each Species, and each entity type or entity type tag a
     * Kind's or a Type's list names and no Species does. A creature that two lists reach through two different names is not
     * added up here, since which tags it is in is the game's to say.
     */
    public SortedMap<String, Nature> natures() {
        final SortedMap<String, Nature> out = new TreeMap<>();
        species.values().forEach(s -> out.put("species " + s.id(), Nature.of(s)));
        final Set<ResourceLocation> ids = new TreeSet<>();
        final Set<ResourceLocation> tags = new TreeSet<>();
        for (final Defs.Entities e : Stream.concat(kinds.values().stream().map(Defs.Kind::entities), types.values().stream().map(Defs.Type::entities)).toList()) {
            ids.addAll(e.types());
            tags.addAll(e.tags());
        }
        species.values().forEach(s -> ids.removeAll(s.entities()));
        ids.forEach(i -> out.put(i.toString(), nature(i, t -> false)));
        tags.forEach(t -> out.put("#" + t, nature(NO_TYPE, t::equals)));
        return out;
    }

    private static final ResourceLocation NO_TYPE = ResourceLocation.fromNamespaceAndPath("cantrip", "no_type");

    /** The pack's break display, if it has one. */
    public Optional<Defs.BreakDisplay> breakDisplay() {
        return breakDisplays.values().stream().findFirst();
    }

    /** Counts of each kind, for the load line and the bare run's check. */
    public Map<String, Integer> counts() {
        final Map<String, Integer> m = new java.util.LinkedHashMap<>();
        m.put("elements", elements.size());
        m.put("tags", tags.size());
        m.put("spells", spells.size());
        m.put("gems", gems.size());
        m.put("glyphs", glyphs.size());
        m.put("pairs", pairs.size());
        m.put("statuses", statuses.size());
        m.put("control groups", controlGroups.size());
        m.put("recharge profiles", recharges.size());
        m.put("frames", frames.size());
        m.put("woods", woods.size());
        m.put("enchantments", enchantments.size());
        m.put("named effects", namedEffects.size());
        m.put("curio sources", curioSources.size());
        m.put("curio results", curioResults.size());
        m.put("kinds", kinds.size());
        m.put("types", types.size());
        m.put("species", species.size());
        m.put("resistance displays", resistanceDisplays.size());
        m.put("break displays", breakDisplays.size());
        return m;
    }
}
