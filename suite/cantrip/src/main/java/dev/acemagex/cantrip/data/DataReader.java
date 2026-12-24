package dev.acemagex.cantrip.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.PieceKind;
import dev.acemagex.cantrip.api.PieceReadEnv;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import dev.acemagex.cantrip.api.Who;
import dev.acemagex.cantrip.engine.Amount;
import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.engine.StatResolver;
import dev.acemagex.cantrip.piece.Builtins;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Spelling;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * Cantrip's reader: a pure function from every data file (by kind folder, by file ID, as JSON) to {@link Definitions} and
 * a log, with no game and no registry lookup (sketch 7; contract C3). Three passes: every file's ID by kind; every body,
 * with all IDs known; then refusal to a fixed point (a refused file refuses every file that names it, round after round,
 * each saying why). A file that fails is refused whole with one log line {@code refused <kind> <id>: <why>}; the rest load.
 */
public final class DataReader {

    /** The folders under {@code data/<namespace>/cantrip/}, in the order the kinds are read. */
    public static final List<String> KINDS = List.of("tag", "element", "recharge", "status", "control_group", "gem", "spell", "glyph", "pair",
            "frame", "wood", "enchantment", "named_effect", "curio_source", "curio_result", "kind", "type", "species", "resistance_display", "break_display");

    /** Folders earlier versions read and this one does not, each with where its content goes now: reported once, never read. */
    public static final Map<String, String> OLD_KINDS = new TreeMap<>(Map.of(
            "gem_effect", "pair/ (a glyph's design for a spell; the gem is the spell now)",
            "trinket", "curio_source/ and curio_result/ (joined through a named_effect/)",
            "inscription", "wood/ (bonuses by element or theme) and glyph/ (the symbol traced)",
            "creature_kind", "kind/ (one for each creature: its immunities) and type/ (any number: resistances that add)",
            "creature", "species/ (the whole answer for its entity types)"));

    private static final Map<String, String> LABELS = Map.ofEntries(Map.entry("tag", "tag"), Map.entry("element", "element"),
            Map.entry("recharge", "recharge profile"), Map.entry("status", "status"), Map.entry("control_group", "control group"),
            Map.entry("gem", "gem"), Map.entry("spell", "spell"), Map.entry("glyph", "glyph"), Map.entry("pair", "pair"), Map.entry("frame", "frame"),
            Map.entry("wood", "wood"), Map.entry("enchantment", "enchantment"), Map.entry("named_effect", "named effect"),
            Map.entry("curio_source", "curio source"), Map.entry("curio_result", "curio result"), Map.entry("kind", "kind"), Map.entry("type", "type"),
            Map.entry("species", "species"), Map.entry("resistance_display", "resistance display"), Map.entry("break_display", "break display"));

    private static final List<String> TRIGGER_KEYS = List.of("on", "as", "range", "match", "when", "include_free", "include_periodic", "include_minions",
            "include_assists", "once_per_cast", "cooldown");

    /** Each kind's keys (package-private: a test holds the schemas to them). */
    static final Map<String, List<String>> KEYS = Map.ofEntries(
            Map.entry("element", List.of("format", "damage_type", "colour", "default_resistance", "look")),
            Map.entry("tag", List.of("format", "kind")),
            Map.entry("spell", List.of("format", "gem", "tags", "damage_types", "level", "stats", "recharge", "cast", "channel", "look")),
            Map.entry("gem", List.of("format", "raw", "cut", "colour")),
            Map.entry("glyph", List.of("format", "paths")),
            Map.entry("pair", List.of("format", "spell", "glyph", "stats", "settings", "piece_settings", "add_children", "add_tags",
                    "add_damage_types", "triggers")),
            Map.entry("status", List.of("format", "stacking", "max_stacks", "duration", "boon", "pulse", "mob_effects", "controls", "groups", "show")),
            Map.entry("control_group", List.of("format", "clarity")),
            Map.entry("recharge", List.of("format", "time", "rest", "site", "items", "triggers", "respawn")),
            Map.entry("frame", List.of("format", "pattern", "bonuses", "resistances")),
            Map.entry("wood", List.of("format", "logs", "bonuses", "resistances", "colour")),
            Map.entry("enchantment", List.of("format", "cooldown", "break_effect")),
            Map.entry("named_effect", List.of("format", "deliver", "results")),
            Map.entry("curio_source", plus(TRIGGER_KEYS, "format", "items", "effect", "settings")),
            Map.entry("curio_result", List.of("format", "items", "effect", "do")),
            Map.entry("kind", List.of("format", "entities", "priority", "immunities", "triggers")),
            Map.entry("type", List.of("format", "entities", "resistances", "statuses", "triggers")),
            Map.entry("species", List.of("format", "entities", "kind", "types", "resistances", "break", "clarity", "statuses", "triggers", "behaviours")),
            Map.entry("resistance_display", List.of("format", "element", "show")),
            Map.entry("break_display", List.of("format", "steps", "on_fill", "on_break", "on_end")));

    private static final Map<String, DataFormat> FORMATS = formats();

    private static final ResourceLocation ZONE = Builtins.id("zone");
    private static final ResourceLocation SLOWNESS = ResourceLocation.withDefaultNamespace("slowness");
    /** The game's Slowness takes 15% of speed a level and stops a creature at the seventh: amplifier 6. */
    private static final int SLOWNESS_STOPS = 6;

    /** Why an event's {@code reason} can be what it is, by event: the only words a match may ask for. */
    static final Map<Model.EventKind, List<String>> REASONS = Map.of(
            Model.EventKind.SUMMON_LOST, List.of("killed", "expired", "dismissed"),
            Model.EventKind.HEALED, List.of("resistance", "piece", "game"),
            Model.EventKind.BREAK_ENDED, List.of("window", "death"),
            Model.EventKind.STATUS_ENDED, List.of("ran_out", "removed", "death", "replaced"),
            Model.EventKind.RESISTED, List.of("resistance", "hit_pre", "cancelled"),
            Model.EventKind.CHARGES, List.of("spent", "recharge", "rest", "site", "items", "triggers"));

    private DataReader() {
    }

    private static List<String> plus(final List<String> keys, final String... more) {
        final List<String> out = new ArrayList<>(keys);
        out.addAll(List.of(more));
        return List.copyOf(out);
    }

    private static Map<String, DataFormat> formats() {
        final Map<String, DataFormat> m = new HashMap<>();
        for (final String kind : KINDS) {
            m.put(kind, DataFormat.builder(ResourceLocation.fromNamespaceAndPath("cantrip", kind), 1).build());
        }
        return m;
    }

    /**
     * What one load read: the definitions, the log (one line per refusal, {@code refused <kind> <id>: <why>}), and the
     * reports: what the loader finds odd and lets stand ({@code <kind> <id>: <what>}), since the rules for writing parts are
     * the pack's to break on purpose [contract 2.9, "What the loader checks"].
     */
    public record Result(Definitions definitions, List<String> log, List<String> reports) {
        public Result {
            log = List.copyOf(log);
            reports = List.copyOf(reports);
        }
    }

    /**
     * @param filesByKind each kind folder's name to its files by ID (the file's ID is the path under the folder, as
     *                    {@code FileToIdConverter} gives it)
     */
    public static Result read(final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> filesByKind, final ReadEnv env) {
        return read(filesByKind, new TreeMap<>(), env);
    }

    /**
     * @param unread by kind and ID, why a file that is there could not be read: it is refused with that, and so is whoever
     *               names it
     */
    public static Result read(final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> filesByKind, final SortedMap<String, SortedMap<ResourceLocation, String>> unread,
            final ReadEnv env) {
        return new Run(filesByKind, unread, env).run();
    }

    // ---- bookkeeping ---------------------------------------------------------------------------------------------------

    private record Key(String kind, ResourceLocation id) {
    }

    private static final class Entry {
        final String kind;
        final ResourceLocation id;
        final JsonElement json;
        Object def;
        String error;
        final Set<Key> refs = new LinkedHashSet<>();

        Entry(final String kind, final ResourceLocation id, final JsonElement json) {
            this.kind = kind;
            this.id = id;
            this.json = json;
        }

        boolean alive() {
            return error == null && def != null;
        }
    }

    /** A refusal: its message is the reason, said in the file's own terms. */
    private static final class Bad extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Bad(final String message) {
            super(message, null, false, false);
        }
    }

    private static Bad bad(final String message) {
        return new Bad(message);
    }

    /** A place in a spell's tree: the call, and whether it stands inside a pulse. */
    private record At(Model.PieceCall call, boolean inPulse) {
    }

    private enum Policy { ANY, FRAME, WOOD }

    // ---- one read ------------------------------------------------------------------------------------------------------

    private static final class Run {
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files;
        final SortedMap<String, SortedMap<ResourceLocation, String>> unread;
        final ReadEnv env;
        final Map<String, SortedMap<ResourceLocation, Entry>> byKind = new LinkedHashMap<>();
        final List<String> log = new ArrayList<>();
        final List<String> reports = new ArrayList<>();
        Entry cur;

        final PieceReadEnv penv = new PieceReadEnv() {
            @Override
            public boolean isStat(final ResourceLocation id) {
                return StatDef.all().containsKey(id);
            }

            @Override
            public boolean isElement(final ResourceLocation id) {
                return known("element", id);
            }

            @Override
            public boolean isStatus(final ResourceLocation id) {
                return known("status", id);
            }

            @Override
            public boolean isSpell(final ResourceLocation id) {
                return known("spell", id);
            }

            @Override
            public RuleReader rules() {
                return env.rules();
            }
        };

        Run(final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files, final SortedMap<String, SortedMap<ResourceLocation, String>> unread, final ReadEnv env) {
            this.files = files;
            this.unread = unread;
            this.env = env;
        }

        // ---- the three passes ----

        Result run() {
            // pass 1: every file's ID by kind; one that could not be read is refused, and a non-object
            for (final String kind : KINDS) {
                final SortedMap<ResourceLocation, Entry> m = new TreeMap<>();
                byKind.put(kind, m);
                unread.getOrDefault(kind, new TreeMap<>()).forEach((id, why) -> {
                    final Entry entry = new Entry(kind, id, null);
                    m.put(id, entry);
                    refuse(entry, why);
                });
                final SortedMap<ResourceLocation, JsonElement> in = files.get(kind);
                if (in == null) {
                    continue;
                }
                for (final Map.Entry<ResourceLocation, JsonElement> e : in.entrySet()) {
                    final Entry entry = new Entry(kind, e.getKey(), e.getValue());
                    m.put(e.getKey(), entry);
                    if (e.getValue() == null || !e.getValue().isJsonObject()) {
                        refuse(entry, "a " + LABELS.get(kind) + " file holds one JSON object");
                    }
                }
            }
            // pass 2: every body, with every ID known
            for (final String kind : KINDS) {
                for (final Entry entry : byKind.get(kind).values()) {
                    if (entry.error != null) {
                        continue;
                    }
                    cur = entry;
                    try {
                        final JsonObject o = Spelling.settle(entry.json.getAsJsonObject(), KEYS.get(kind)).getOrThrow(DataReader::bad);
                        final DataResult<Integer> format = FORMATS.get(kind).check(o, entry.id);
                        if (format.error().isPresent()) {
                            throw bad(withoutFile(format.error().get().message(), entry.id));
                        }
                        if (kind.equals("frame") && o.has("sockets")) {
                            throw bad("\"sockets\" is gone: every staff has four faces, whatever its frame, so take the key out");
                        }
                        keys(o, KEYS.get(kind), "a " + LABELS.get(kind) + " file");
                        entry.def = body(kind, entry.id, o);
                    } catch (final Bad b) {
                        refuse(entry, b.getMessage());
                    } catch (final RuntimeException x) {
                        refuse(entry, "reading it failed: " + x);
                    }
                    cur = null;
                }
            }
            // pass 3: refusal to a fixed point
            boolean changed = true;
            while (changed) {
                changed = false;
                final List<Entry> next = new ArrayList<>();
                final List<String> why = new ArrayList<>();
                for (final String kind : KINDS) {
                    for (final Entry entry : byKind.get(kind).values()) {
                        if (!entry.alive()) {
                            continue;
                        }
                        for (final Key ref : entry.refs) {
                            final Entry target = entry(ref);
                            if (target == null || !target.alive()) {
                                next.add(entry);
                                why.add("names " + LABELS.get(ref.kind()) + " " + ref.id() + ", which was refused");
                                break;
                            }
                        }
                    }
                }
                for (int i = 0; i < next.size(); i++) {
                    refuse(next.get(i), why.get(i));
                    changed = true;
                }
                // Only once nothing names a refused file any longer, so a file about to go cannot knock out a good one.
                if (!changed && duplicates()) {
                    changed = true;
                }
            }
            for (final Map.Entry<String, String> old : OLD_KINDS.entrySet()) {
                final SortedMap<ResourceLocation, JsonElement> left = files.get(old.getKey());
                if (left != null && !left.isEmpty()) {
                    reports.add(old.getKey() + "/ is now " + old.getValue() + ": " + left.size() + " file(s) there not read, the first " + left.firstKey());
                }
            }
            report();
            return new Result(build(), log, reports);
        }

        // ---- what is odd and let stand ----

        /** The definitions of one kind that were read and kept. */
        @SuppressWarnings("unchecked")
        <T> List<T> kept(final String kind) {
            return byKind.get(kind).values().stream().filter(Entry::alive).map(e -> (T) e.def).toList();
        }

        void report() {
            final List<Defs.CurioSource> sources = kept("curio_source");
            final List<Defs.CurioResult> results = kept("curio_result");
            for (final Defs.NamedEffect n : this.<Defs.NamedEffect>kept("named_effect")) {
                final List<Defs.CurioSource> makes = sources.stream().filter(s -> s.effect().equals(n.id())).toList();
                final List<Defs.CurioResult> adds = results.stream().filter(r -> r.effect().equals(n.id())).toList();
                if (makes.isEmpty()) reports.add("named_effect " + n.id() + ": no curio source makes it, so its results do nothing");
                if (adds.isEmpty()) reports.add("named_effect " + n.id() + ": no curio result adds to it, so its sources do nothing");
                final List<ResourceLocation> damaging = adds.stream().filter(r -> holds(r.actions(), Builtins.DamageSettings.class)).map(Defs.CurioResult::id).toList();
                for (final ResourceLocation again : damaging.subList(Math.min(1, damaging.size()), damaging.size())) {
                    reports.add("curio_result " + again + ": a second result of " + n.id() + " that deals damage, beside " + damaging.get(0)
                            + " (each named effect has one; its others do something else)");
                }
                for (final Defs.CurioResult r : adds) {
                    for (final Defs.CurioSource s : makes) {
                        waitsFor(s, r).ifPresent(what -> reports.add("curio_result " + r.id() + ": it " + what + ", which the source " + s.id()
                                + " of the same effect waits for (a result never brings about its own source's condition)"));
                    }
                }
            }
            for (final Defs.CurioSource s : sources) {
                if (!s.trigger().oncePerCast() && s.trigger().cooldown() == 0) {
                    reports.add("curio_source " + s.id() + ": neither \"once_per_cast\" nor a \"cooldown\", so it fires on every creature a cast reaches");
                }
            }
            for (final Defs.Wood w : this.<Defs.Wood>kept("wood")) {
                for (final Bonus b : w.bonuses()) {
                    if (b.scope() == Bonus.Scope.TAG && this.<Defs.Tag>def("tag", b.key()).filter(t -> t.kind() == Defs.TagKind.SCHOOL).isPresent()) {
                        reports.add("wood " + w.id() + ": a bonus on " + b.key() + ", a school (a playstyle is the frame's to buff)");
                    }
                }
            }
            for (final Defs.Status s : this.<Defs.Status>kept("status")) {
                if (s.groups().isEmpty() && s.mobEffects().stream().anyMatch(m -> m.effect().equals(SLOWNESS) && m.amplifier() >= SLOWNESS_STOPS)) {
                    reports.add("status " + s.id() + ": Slowness at amplifier " + SLOWNESS_STOPS + " or more stops its bearer, and it names no control group, so no clarity follows");
                }
            }
            for (final Defs.Spell s : this.<Defs.Spell>kept("spell")) permanentHolds("spell " + s.id(), List.of(s.cast()));
            for (final Defs.Pair p : this.<Defs.Pair>kept("pair")) {
                final List<Model.PieceCall> all = new ArrayList<>();
                p.addChildren().values().forEach(all::addAll);
                p.triggers().forEach(t -> all.addAll(t.actions()));
                permanentHolds("pair " + p.id(), all);
            }
            for (final Defs.Enchantment e : this.<Defs.Enchantment>kept("enchantment")) permanentHolds("enchantment " + e.id(), e.breakEffect());
            for (final Defs.NamedEffect n : this.<Defs.NamedEffect>kept("named_effect")) permanentHolds("named_effect " + n.id(), List.of(n.deliver()));
            for (final Defs.CurioResult r : results) permanentHolds("curio_result " + r.id(), r.actions());
            for (final Defs.Kind k : this.<Defs.Kind>kept("kind")) permanentHolds("kind " + k.id(), actionsOf(k.triggers()));
            for (final Defs.Type ty : this.<Defs.Type>kept("type")) permanentHolds("type " + ty.id(), actionsOf(ty.triggers()));
            for (final Defs.Species s : this.<Defs.Species>kept("species")) {
                permanentHolds("species " + s.id(), actionsOf(s.triggers()));
            }
        }

        static List<Model.PieceCall> actionsOf(final List<Model.Trigger> triggers) {
            return triggers.stream().flatMap(t -> t.actions().stream()).toList();
        }

        void permanentHolds(final String what, final List<Model.PieceCall> calls) {
            for (final ResourceLocation st : new java.util.TreeSet<>(applied(calls))) {
                if (this.<Defs.Status>def("status", st).filter(d -> !d.groups().isEmpty() && d.duration().isEmpty()).isPresent()) {
                    reports.add(what + ": applies " + st + ", a permanent hold: it never ends, so no clarity follows");
                }
            }
        }

        /** What of a result brings about the thing a source of its own effect waits for, if anything: a status, a ward or a
         *  heal [contract, writing rule 3]. */
        Optional<String> waitsFor(final Defs.CurioSource s, final Defs.CurioResult r) {
            final Set<ResourceLocation> gives = applied(r.actions());
            final Model.Trigger t = s.trigger();
            final Set<ResourceLocation> waited = new LinkedHashSet<>(t.match().targetStatus());
            if (t.on() == Model.EventKind.STATUS_APPLIED || t.on() == Model.EventKind.STATUS_ENDED) {
                if (t.match().status().isPresent()) waited.add(t.match().status().get());
                else if (!gives.isEmpty()) waited.addAll(gives);
            }
            for (final ResourceLocation st : new java.util.TreeSet<>(waited)) if (gives.contains(st)) return Optional.of("applies " + st);
            if ((t.on() == Model.EventKind.WARD_LOST || t.on() == Model.EventKind.WARDED) && holds(r.actions(), Builtins.WardSettings.class)) return Optional.of("gives a ward");
            if (t.on() == Model.EventKind.HEALED && r.actions().stream().anyMatch(c -> holdsPiece(c, Builtins.id("heal")))) return Optional.of("heals");
            return Optional.empty();
        }

        static boolean holds(final List<Model.PieceCall> calls, final Class<?> settings) {
            return flat(calls).stream().anyMatch(c -> settings.isInstance(c.read()));
        }

        static boolean holdsPiece(final Model.PieceCall call, final ResourceLocation piece) {
            return flat(List.of(call)).stream().anyMatch(c -> c.piece().equals(piece));
        }

        /** The statuses these calls apply, at any depth. */
        static Set<ResourceLocation> applied(final List<Model.PieceCall> calls) {
            final Set<ResourceLocation> out = new LinkedHashSet<>();
            for (final Model.PieceCall c : flat(calls)) if (c.read() instanceof Builtins.StatusSettings s) out.add(s.status());
            return out;
        }

        /** These calls and everything below them. */
        static List<Model.PieceCall> flat(final List<Model.PieceCall> calls) {
            final List<Model.PieceCall> out = new ArrayList<>();
            for (final Model.PieceCall c : calls) {
                out.add(c);
                for (final List<Model.PieceCall> kids : c.children().values()) out.addAll(flat(kids));
            }
            return out;
        }

        void refuse(final Entry e, final String why) {
            e.error = why;
            e.def = null;
            log.add("refused " + e.kind + " " + e.id + ": " + why);
        }

        Entry entry(final Key k) {
            final SortedMap<ResourceLocation, Entry> m = byKind.get(k.kind());
            return m == null ? null : m.get(k.id());
        }

        /** Whether a file of this kind and ID exists (read or not); records that the entry being read names it. */
        boolean known(final String kind, final ResourceLocation id) {
            final Entry e = entry(new Key(kind, id));
            if (e == null) {
                return false;
            }
            if (cur != null) {
                cur.refs.add(new Key(kind, id));
            }
            return true;
        }

        /** The definition of a file of this kind and ID where it was read (even if a later pass refuses it). */
        @SuppressWarnings("unchecked")
        <T> Optional<T> def(final String kind, final ResourceLocation id) {
            final Entry e = entry(new Key(kind, id));
            return e == null || e.def == null ? Optional.empty() : Optional.of((T) e.def);
        }

        // ---- duplicates: the lower file ID kept ----

        /** One kind at a time, gems before the pairs that hang on their spells: a refusal settles before the next kind is judged. */
        boolean duplicates() {
            return among("gem", (final Defs.Gem g, final Map<String, String> claims) -> {
                claim(claims, g.raw(), "a gem whose raw item is ");
                claims.put("cut " + g.cut(), "a gem whose cut item is " + g.cut());
            }) || among("wood", (final Defs.Wood w, final Map<String, String> claims) -> claim(claims, w.logs(), "a wood of the log "))
                    || among("species", (final Defs.Species s, final Map<String, String> claims) ->
                            s.entities().forEach(e -> claims.put(e.toString(), "a species of the entity type " + e)))
                    || among("break_display", (final Defs.BreakDisplay b, final Map<String, String> claims) -> claims.put("", "the pack's one break display"))
                    || among("resistance_display", (final Defs.ResistanceDisplay r, final Map<String, String> claims) -> claims.put(r.element().toString(), "a resistance display for " + r.element()))
                    || among("pair", (final Defs.Pair p, final Map<String, String> claims) ->
                            claims.put(p.spell() + " + " + p.glyph(), "a design for spell " + p.spell() + " and glyph " + p.glyph()));
        }

        void claim(final Map<String, String> claims, final Defs.Things things, final String what) {
            things.ids().forEach(i -> claims.put(i.toString(), what + i));
            things.tag().ifPresent(t -> claims.put("#" + t, what + "#" + t));
        }

        /** Refuses each file of a kind that claims what a lower one has. Files are visited in ID order, and only one that is
         *  kept holds its claims: a refused file never knocks out a third. */
        <T> boolean among(final String kind, final BiConsumer<T, Map<String, String>> claimsOf) {
            boolean any = false;
            final Map<String, Entry> held = new HashMap<>();
            for (final Entry e : byKind.get(kind).values()) {
                if (!e.alive()) {
                    continue;
                }
                final Map<String, String> claims = new LinkedHashMap<>();
                @SuppressWarnings("unchecked") final T def = (T) e.def;
                claimsOf.accept(def, claims);
                final Optional<String> clash = claims.keySet().stream().filter(held::containsKey).findFirst();
                if (clash.isPresent()) {
                    refuse(e, "duplicate: " + claims.get(clash.get()) + " is also in " + held.get(clash.get()).id + " (the lower ID is kept)");
                    any = true;
                } else {
                    claims.keySet().forEach(k -> held.put(k, e));
                }
            }
            return any;
        }

        // ---- the result ----

        Definitions build() {
            final SortedMap<ResourceLocation, Defs.Element> elements = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Tag> tags = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Spell> spells = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Gem> gems = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Glyph> glyphs = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Pair> pairs = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Status> statuses = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.ControlGroup> groups = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Recharge> recharges = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Frame> frames = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Wood> woods = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Enchantment> enchantments = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.NamedEffect> effects = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.CurioSource> sources = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.CurioResult> results = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Kind> kinds = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Type> types = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.Species> species = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.ResistanceDisplay> displays = new TreeMap<>();
            final SortedMap<ResourceLocation, Defs.BreakDisplay> breaks = new TreeMap<>();
            for (final String kind : KINDS) {
                for (final Entry e : byKind.get(kind).values()) {
                    if (!e.alive()) {
                        continue;
                    }
                    switch (kind) {
                        case "element" -> elements.put(e.id, (Defs.Element) e.def);
                        case "tag" -> tags.put(e.id, (Defs.Tag) e.def);
                        case "spell" -> spells.put(e.id, (Defs.Spell) e.def);
                        case "gem" -> gems.put(e.id, (Defs.Gem) e.def);
                        case "glyph" -> glyphs.put(e.id, (Defs.Glyph) e.def);
                        case "pair" -> pairs.put(e.id, (Defs.Pair) e.def);
                        case "status" -> statuses.put(e.id, (Defs.Status) e.def);
                        case "control_group" -> groups.put(e.id, (Defs.ControlGroup) e.def);
                        case "recharge" -> recharges.put(e.id, (Defs.Recharge) e.def);
                        case "frame" -> frames.put(e.id, (Defs.Frame) e.def);
                        case "wood" -> woods.put(e.id, (Defs.Wood) e.def);
                        case "enchantment" -> enchantments.put(e.id, (Defs.Enchantment) e.def);
                        case "named_effect" -> effects.put(e.id, (Defs.NamedEffect) e.def);
                        case "curio_source" -> sources.put(e.id, (Defs.CurioSource) e.def);
                        case "curio_result" -> results.put(e.id, (Defs.CurioResult) e.def);
                        case "kind" -> kinds.put(e.id, (Defs.Kind) e.def);
                        case "type" -> types.put(e.id, (Defs.Type) e.def);
                        case "species" -> species.put(e.id, (Defs.Species) e.def);
                        case "resistance_display" -> displays.put(e.id, (Defs.ResistanceDisplay) e.def);
                        case "break_display" -> breaks.put(e.id, (Defs.BreakDisplay) e.def);
                        default -> throw new IllegalStateException(kind);
                    }
                }
            }
            return new Definitions(env.generation(), elements, tags, spells, gems, glyphs, pairs, statuses, groups, recharges, frames, woods, enchantments,
                    effects, sources, results, kinds, types, species, displays, breaks, log);
        }

        // ---- the bodies ----

        Object body(final String kind, final ResourceLocation id, final JsonObject o) {
            return switch (kind) {
                case "element" -> element(id, o);
                case "tag" -> tag(id, o);
                case "spell" -> spell(id, o);
                case "gem" -> gem(id, o);
                case "glyph" -> new Defs.Glyph(id, id(need(o, "paths"), "paths"));
                case "pair" -> pair(id, o);
                case "status" -> status(id, o);
                case "control_group" -> controlGroup(id, o);
                case "recharge" -> recharge(id, o);
                case "frame" -> frame(id, o);
                case "wood" -> wood(id, o);
                case "enchantment" -> enchantment(id, o);
                case "named_effect" -> namedEffect(id, o);
                case "curio_source" -> curioSource(id, o);
                case "curio_result" -> curioResult(id, o);
                case "kind" -> kind(id, o);
                case "type" -> type(id, o);
                case "species" -> species(id, o);
                case "resistance_display" -> resistanceDisplay(id, o);
                case "break_display" -> breakDisplay(id, o);
                default -> throw new IllegalStateException(kind);
            };
        }

        Defs.Element element(final ResourceLocation id, final JsonObject o) {
            final ResourceLocation damageType = id(need(o, "damage_type"), "damage_type");
            if (!env.damageTypeExists().test(damageType)) throw bad("no damage type " + damageType + " (data/" + damageType.getNamespace() + "/damage_type/" + damageType.getPath() + ".json)");
            final int colour = colour(o);
            final int resistance = whole(need(o, "default_resistance"), "default_resistance", -100, 100);
            tagOfKind(id, Defs.TagKind.ELEMENT, "an element");
            return new Defs.Element(id, damageType, colour, resistance, look(o));
        }

        /** "look": for each moment a sound and an effect, and an "effect" of its own for a file that holds them all, which is
         *  each moment's that names none. An effect is a client's file, and a sound may be a resource pack's alone, so neither
         *  can be looked for here. */
        Look look(final JsonObject o) {
            if (!o.has("look")) return Look.NONE;
            final JsonObject l = obj(o.get("look"), "look");
            keys(l, java.util.stream.Stream.concat(java.util.stream.Stream.of("effect"), java.util.Arrays.stream(Look.Moment.values()).map(Look.Moment::key)).toList(), "a look");
            final Optional<ResourceLocation> whole = l.has("effect") ? Optional.of(id(l.get("effect"), "look.effect")) : Optional.empty();
            final Map<Look.Moment, Look.Cue> cues = new HashMap<>();
            Optional<ResourceLocation> item = Optional.empty();
            for (final Look.Moment m : Look.Moment.values()) {
                final Optional<ResourceLocation> part = whole.flatMap(m::of);
                if (!l.has(m.key())) {
                    if (part.isPresent()) cues.put(m, new Look.Cue(Optional.empty(), part));
                    continue;
                }
                final String at = "look." + m.key();
                final JsonObject c = obj(l.get(m.key()), at);
                keys(c, m == Look.Moment.TRAVEL ? List.of("sound", "effect", "item") : List.of("sound", "effect"), "\"" + at + "\"");
                if (c.isEmpty()) throw bad("\"" + at + "\" says nothing: leave it out");
                if (c.has("item")) {
                    item = Optional.of(id(c.get("item"), at + ".item"));
                    if (!item.get().equals(Look.NOTHING) && !env.itemExists().test(item.get())) throw bad("no item " + item.get());
                }
                cues.put(m, new Look.Cue(c.has("sound") ? Optional.of(sound(c.get("sound"), at + ".sound")) : Optional.empty(),
                        c.has("effect") ? Optional.of(id(c.get("effect"), at + ".effect")) : part));
            }
            return new Look(cues, item);
        }

        private Look.Sound sound(final JsonElement e, final String what) {
            if (e.isJsonPrimitive()) return new Look.Sound(id(e, what), 1, 1);
            final JsonObject s = obj(e, what);
            keys(s, List.of("id", "volume", "pitch"), "\"" + what + "\"");
            return new Look.Sound(id(need(s, "id"), what + ".id"), within(s, "volume", what, 0, 4), within(s, "pitch", what, 0.5, 2));
        }

        /** A number a sound may be given; 1 where it is not. */
        private static float within(final JsonObject o, final String key, final String what, final double min, final double max) {
            if (!o.has(key)) return 1;
            final double d = num(o.get(key), what + "." + key);
            if (d < min || d > max) throw bad("\"" + what + "." + key + "\" is " + min + " to " + max + ", not " + d);
            return (float) d;
        }

        int colour(final JsonObject o) {
            final String colour = text(need(o, "colour"), "colour");
            if (!colour.matches("^#[0-9A-Fa-f]{6}$")) {
                throw bad("\"colour\" must be #RRGGBB, not " + colour);
            }
            return Integer.parseInt(colour.substring(1), 16);
        }

        /** Every element, Kind, Type and Species needs a tag of its kind under the same ID. */
        void tagOfKind(final ResourceLocation id, final Defs.TagKind wanted, final String what) {
            if (!known("tag", id)) {
                throw bad("no tag of kind " + wanted.name().toLowerCase(Locale.ROOT) + " under the same ID (" + what + " needs one: data/" + id.getNamespace()
                        + "/cantrip/tag/" + id.getPath() + ".json)");
            }
            final Optional<Defs.Tag> t = def("tag", id);
            if (t.isPresent() && t.get().kind() != wanted) {
                throw bad("the tag " + id + " is of kind " + t.get().kind().name().toLowerCase(Locale.ROOT) + ", and " + what + " needs kind "
                        + wanted.name().toLowerCase(Locale.ROOT));
            }
        }

        Defs.Tag tag(final ResourceLocation id, final JsonObject o) {
            final String k = text(need(o, "kind"), "kind");
            for (final Defs.TagKind kind : Defs.TagKind.values()) {
                if (kind.name().toLowerCase(Locale.ROOT).equals(k)) {
                    return new Defs.Tag(id, kind);
                }
            }
            throw bad("\"kind\" must be one of " + String.join(", ", java.util.Arrays.stream(Defs.TagKind.values()).map(x -> x.name().toLowerCase(Locale.ROOT)).toList()) + ", not " + k);
        }

        Defs.Spell spell(final ResourceLocation id, final JsonObject o) {
            final Optional<ResourceLocation> gem = o.has("gem") ? Optional.of(ref("gem", text(o.get("gem"), "gem"), "gem")) : Optional.empty();
            final List<ResourceLocation> tags = refList(need(o, "tags"), "tag", "tags");
            final List<ResourceLocation> types = o.has("damage_types") ? refList(o.get("damage_types"), "element", "damage_types") : List.of();
            for (final ResourceLocation t : types) {
                if (!tags.contains(t)) {
                    throw bad("damage type " + t + " is not among the spell's tags");
                }
            }
            final int level = o.has("level") ? whole(o.get("level"), "level", 0, 100) : 1;
            final Map<ResourceLocation, BigDecimal> stats = new LinkedHashMap<>();
            if (o.has("stats")) {
                final JsonObject s = obj(o.get("stats"), "stats");
                for (final String key : s.keySet()) {
                    final ResourceLocation stat = stat(key);
                    stats.put(stat, StatResolver.input(num(s.get(key), "stats." + key)));
                }
            }
            final ResourceLocation recharge = ref("recharge", text(need(o, "recharge"), "recharge"), "recharge");
            final Defs.Channel channel = o.has("channel") ? channel(text(o.get("channel"), "channel"), stats) : Defs.Channel.WINDUP;
            // A stream casts its tree again and again for one charge: what a pulse may not hold, it may not either.
            final Model.PieceCall cast = call(need(o, "cast"), "cast", channel == Defs.Channel.STREAM);
            final Look look = look(o);
            if (channel == Defs.Channel.STREAM && o.has("look") && obj(o.get("look"), "look").has(Look.Moment.CHARGE.key())) {
                throw bad("\"look.charge\" shows a spell being wound up, and a stream is not: it is cast at once, and each pulse shows \"look.cast\"");
            }
            return new Defs.Spell(id, gem, tags, types, level, stats, recharge, cast, channel, look);
        }

        private Defs.Channel channel(final String name, final Map<ResourceLocation, BigDecimal> stats) {
            final Defs.Channel c = switch (name) {
                case "windup" -> Defs.Channel.WINDUP;
                case "stream" -> Defs.Channel.STREAM;
                default -> throw bad("\"channel\" is \"windup\" or \"stream\", not \"" + name + "\"");
            };
            if (!stats.containsKey(StatDef.CAST_TIME)) {
                throw bad("\"channel\" says how a spell is held, and this one is not: it has no stat cast_time");
            }
            if (c == Defs.Channel.STREAM && !stats.containsKey(StatDef.PULSE)) {
                throw bad("a stream is cast again each pulse: it needs the stat pulse");
            }
            return c;
        }

        Defs.Gem gem(final ResourceLocation id, final JsonObject o) {
            final Defs.Things raw = things(need(o, "raw"), "raw", env.itemExists(), "item");
            final ResourceLocation cut = id(need(o, "cut"), "cut");
            if (!env.itemExists().test(cut)) {
                throw bad("no item " + cut);
            }
            if (raw.ids().contains(cut)) {
                throw bad("\"cut\" is " + cut + ", which is also a raw item of this gem");
            }
            return new Defs.Gem(id, raw, cut, colour(o));
        }

        /** Game things a file lists: IDs, each checked, or one tag of the game's with a leading #, not checked. */
        Defs.Things things(final JsonElement e, final String what, final Predicate<ResourceLocation> exists, final String noun) {
            final JsonArray a = array(e, what);
            if (a.isEmpty()) {
                throw bad("\"" + what + "\" lists at least one " + noun);
            }
            final List<ResourceLocation> out = new ArrayList<>();
            for (final JsonElement x : a) {
                final String s = text(x, what);
                if (s.startsWith("#")) {
                    if (a.size() > 1) {
                        throw bad("\"" + what + "\" lists " + noun + " IDs or one " + noun + " tag, not both");
                    }
                    return new Defs.Things(List.of(), Optional.of(parse(s.substring(1), what)));
                }
                final ResourceLocation thing = parse(s, what);
                if (!exists.test(thing)) {
                    throw bad("no " + noun + " " + thing);
                }
                out.add(thing);
            }
            return new Defs.Things(out, Optional.empty());
        }

        /** "resistances": an element to a whole percentage. */
        Map<ResourceLocation, Integer> resistances(final JsonObject o) {
            return percentages(o, "resistances");
        }

        Map<ResourceLocation, Integer> percentages(final JsonObject o, final String what) {
            final Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
            if (o.has(what)) {
                final JsonObject r = obj(o.get(what), what);
                for (final String key : r.keySet()) {
                    out.put(ref("element", key, what), whole(r.get(key), what + "." + key, -1000, 1000));
                }
            }
            return out;
        }

        /** "resistances" of a Type or a Species: an element to a whole percentage or a Heddle quantity. */
        Map<ResourceLocation, Amount> amounts(final JsonObject o) {
            final Map<ResourceLocation, Amount> out = new LinkedHashMap<>();
            if (o.has("resistances")) {
                final JsonObject r = obj(o.get("resistances"), "resistances");
                for (final String key : r.keySet()) {
                    final JsonElement v = r.get(key);
                    if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber()) {
                        whole(v, "resistances." + key, -1000, 1000);
                    }
                    out.put(ref("element", key, "resistances"), amount(v, "resistances." + key));
                }
            }
            return out;
        }

        // ---- pairs ----

        Defs.Pair pair(final ResourceLocation id, final JsonObject o) {
            final ResourceLocation spellId = ref("spell", text(need(o, "spell"), "spell"), "spell");
            final ResourceLocation glyph = ref("glyph", text(need(o, "glyph"), "glyph"), "glyph");
            final Optional<Defs.Spell> spellOpt = def("spell", spellId);
            if (spellOpt.isEmpty()) {
                throw bad("names spell " + spellId + ", which was refused");
            }
            final Defs.Spell spell = spellOpt.get();
            final Map<ResourceLocation, Model.StatChange> stats = new LinkedHashMap<>();
            if (o.has("stats")) {
                final JsonObject s = obj(o.get("stats"), "stats");
                for (final String key : s.keySet()) {
                    final JsonObject change = obj(s.get(key), "stats." + key);
                    keys(change, List.of("percent", "flat"), "a pair's stat change");
                    stats.put(stat(key), new Model.StatChange(change.has("percent") ? amount(change.get("percent"), "percent") : Amount.ZERO,
                            change.has("flat") ? amount(change.get("flat"), "flat") : Amount.ZERO));
                }
            }
            final Map<String, At> tree = new LinkedHashMap<>();
            walk(spell.cast(), spell.channel() == Defs.Channel.STREAM, tree);
            final Map<String, JsonObject> settings = new LinkedHashMap<>();
            if (o.has("settings")) {
                settings.put("cast", obj(o.get("settings"), "settings"));
            }
            if (o.has("piece_settings")) {
                final JsonObject ps = obj(o.get("piece_settings"), "piece_settings");
                for (final String path : ps.keySet()) {
                    final JsonObject change = obj(ps.get(path), "piece_settings." + path);
                    final JsonObject merged = settings.containsKey(path) ? settings.get(path).deepCopy() : new JsonObject();
                    for (final String k : change.keySet()) {
                        merged.add(k, change.get(k));
                    }
                    settings.put(path, merged);
                }
            }
            for (final Map.Entry<String, JsonObject> e : settings.entrySet()) {
                checkSettings(tree, e.getKey(), e.getValue());
            }
            final Map<String, List<Model.PieceCall>> added = new LinkedHashMap<>();
            if (o.has("add_children")) {
                final JsonObject ac = obj(o.get("add_children"), "add_children");
                for (final String key : ac.keySet()) {
                    final int bar = key.indexOf('|');
                    final String path = bar < 0 ? "cast" : key.substring(0, bar);
                    final String list = bar < 0 ? key : key.substring(bar + 1);
                    added.put(path + "|" + list, addChildren(tree, path, list, ac.get(key)));
                }
            }
            final List<ResourceLocation> addTags = o.has("add_tags") ? refList(o.get("add_tags"), "tag", "add_tags") : List.of();
            final List<ResourceLocation> addTypes = o.has("add_damage_types") ? refList(o.get("add_damage_types"), "element", "add_damage_types") : List.of();
            final Set<ResourceLocation> allTags = new LinkedHashSet<>(spell.tags());
            allTags.addAll(addTags);
            final Set<ResourceLocation> allTypes = new LinkedHashSet<>(spell.damageTypes());
            allTypes.addAll(addTypes);
            for (final ResourceLocation t : allTypes) {
                if (!allTags.contains(t)) {
                    throw bad("damage type " + t + " would not be among the spell's tags (add_tags must add it)");
                }
            }
            final List<Model.Trigger> triggers = o.has("triggers") ? triggers(o.get("triggers"), id + "#triggers/", "triggers") : List.of();
            return new Defs.Pair(id, spellId, glyph, stats, settings, added, addTags, addTypes, triggers);
        }

        /** Settings for the piece at a path, a pair's or a curio source's: only keys the piece opens, and the merged settings
         *  must still read. */
        void checkSettings(final Map<String, At> tree, final String path, final JsonObject change) {
            final At at = tree.get(path);
            if (at == null) {
                throw bad("the spell has no piece at " + path + " (its pieces: " + String.join(", ", tree.keySet()) + ")");
            }
            checkSettings(at.call(), path, change);
        }

        void checkSettings(final Model.PieceCall call, final String path, final JsonObject change) {
            final EffectPiece<?> piece = env.pieces().get(call.piece());
            if (piece == null) {
                throw bad("no piece " + call.piece());
            }
            for (final String key : change.keySet()) {
                if (!piece.openSettings().contains(key)) {
                    throw bad("setting \"" + key + "\" of " + call.piece() + " at " + path + " is not open (open: "
                            + String.join(", ", piece.openSettings().stream().sorted().toList()) + ")");
                }
            }
            final JsonObject merged = call.settings().deepCopy();
            for (final String key : change.keySet()) {
                merged.add(key, change.get(key));
            }
            readPiece(piece, call.piece(), merged, path);
        }

        List<Model.PieceCall> addChildren(final Map<String, At> tree, final String path, final String list, final JsonElement calls) {
            final At at = tree.get(path);
            if (at == null) {
                throw bad("the spell has no piece at " + path + " (its pieces: " + String.join(", ", tree.keySet()) + ")");
            }
            final EffectPiece<?> piece = env.pieces().get(at.call().piece());
            if (piece == null || !piece.openChildren().contains(list)) {
                throw bad("child list \"" + list + "\" of " + at.call().piece() + " at " + path + " is not open (open: "
                        + (piece == null ? "none" : String.join(", ", piece.openChildren().stream().sorted().toList())) + ")");
            }
            final boolean inPulse = at.inPulse() || (at.call().piece().equals(ZONE) && list.equals("each_pulse"));
            final JsonArray a = array(calls, "add_children." + path + "|" + list);
            if (a.isEmpty()) {
                throw bad("add_children." + path + "|" + list + " adds at least one piece");
            }
            final int existing = at.call().children(list).size();
            final List<Model.PieceCall> out = new ArrayList<>();
            for (int i = 0; i < a.size(); i++) {
                out.add(call(a.get(i), path + "/" + list + "/" + (existing + i), inPulse));
            }
            return out;
        }

        void walk(final Model.PieceCall c, final boolean inPulse, final Map<String, At> out) {
            out.put(c.path(), new At(c, inPulse));
            for (final Map.Entry<String, List<Model.PieceCall>> e : c.children().entrySet()) {
                final boolean ip = inPulse || (c.piece().equals(ZONE) && e.getKey().equals("each_pulse"));
                for (final Model.PieceCall kid : e.getValue()) {
                    walk(kid, ip, out);
                }
            }
        }

        // ---- piece calls ----

        /** One piece call and its child lists. {@code path} is its place in the tree (the hit ledger keys on it). */
        Model.PieceCall call(final JsonElement e, final String path, final boolean inPulse) {
            final JsonObject o = obj(e, path);
            final JsonElement p = o.get("piece");
            if (p == null) {
                throw bad(path + ": a piece call names its \"piece\"");
            }
            final String name = text(p, path + ".piece");
            final ResourceLocation pid = name.contains(":") ? parse(name, path + ".piece") : Builtins.id(name);
            final EffectPiece<?> piece = env.pieces().get(pid);
            if (piece == null) {
                throw bad(path + ": no piece " + pid + " (registered: " + String.join(", ", env.pieces().keySet().stream().map(ResourceLocation::toString).sorted().toList()) + ")");
            }
            if (inPulse && Builtins.NOT_IN_PULSES.contains(pid)) {
                throw bad(path + ": " + pid + " may not run inside a pulse (a status's pulse, a zone's each_pulse, a stream's cast): it leaves something behind or casts, and a pulse spends no budget");
            }
            final JsonObject settings = o.deepCopy();
            settings.remove("piece");
            final Map<String, List<Model.PieceCall>> children = new LinkedHashMap<>();
            for (final String list : piece.children()) {
                if (!o.has(list)) {
                    continue;
                }
                settings.remove(list);
                final JsonArray a = array(o.get(list), path + "." + list);
                final boolean ip = inPulse || (pid.equals(ZONE) && list.equals("each_pulse"));
                final List<Model.PieceCall> kids = new ArrayList<>();
                for (int i = 0; i < a.size(); i++) {
                    kids.add(call(a.get(i), path + "/" + list + "/" + i, ip));
                }
                children.put(list, kids);
            }
            final Object read = readPiece(piece, pid, settings, path);
            return new Model.PieceCall(pid, settings, read, children, path);
        }

        Object readPiece(final EffectPiece<?> piece, final ResourceLocation pid, final JsonObject settings, final String path) {
            final DataResult<?> r = piece.read(settings.deepCopy(), penv);
            if (r.error().isPresent()) {
                throw bad(path + ": " + pid + ": " + r.error().get().message());
            }
            return r.result().orElse(null);
        }

        List<Model.PieceCall> calls(final JsonElement e, final String pathPrefix, final boolean inPulse, final String what) {
            final JsonArray a = array(e, what);
            if (a.isEmpty()) {
                throw bad("\"" + what + "\" holds at least one piece");
            }
            final List<Model.PieceCall> out = new ArrayList<>();
            for (int i = 0; i < a.size(); i++) {
                out.add(call(a.get(i), pathPrefix + i, inPulse));
            }
            return out;
        }

        // ---- boons, triggers, bonuses ----

        Model.Boon boon(final JsonElement e, final String keyPrefix, final Policy policy) {
            final JsonObject b = obj(e, "boon");
            keys(b, List.of("bonuses", "resistances", "triggers", "redirect", "controls"), "a boon");
            final List<Bonus> bonuses = b.has("bonuses") ? bonuses(b.get("bonuses"), policy, "bonuses") : List.of();
            final Map<ResourceLocation, Integer> resistances = resistances(b);
            final List<Model.Trigger> triggers = b.has("triggers") ? triggers(b.get("triggers"), keyPrefix + "boon/triggers/", "triggers") : List.of();
            Optional<Model.Redirect> redirect = Optional.empty();
            if (b.has("redirect")) {
                final JsonObject r = obj(b.get("redirect"), "redirect");
                keys(r, List.of("status"), "a redirect");
                redirect = Optional.of(new Model.Redirect(ref("status", text(need(r, "status"), "redirect.status"), "redirect.status")));
            }
            final Model.Controls controls = b.has("controls") ? controls(b.get("controls"), "controls") : Model.Controls.NONE;
            return new Model.Boon(bonuses, resistances, triggers, redirect, controls);
        }

        Model.Controls controls(final JsonElement e, final String what) {
            final JsonArray a = array(e, what);
            boolean silence = false;
            boolean root = false;
            OptionalInt floor = OptionalInt.empty();
            final Set<ResourceLocation> blocks = new LinkedHashSet<>();
            final String holds = "\"" + what + "\" holds \"silence\", \"root\", { \"floor\": N } or { \"blocks\": <control group> }, not ";
            for (final JsonElement c : a) {
                if (c.isJsonPrimitive() && c.getAsJsonPrimitive().isString()) {
                    switch (c.getAsString()) {
                        case "silence" -> silence = true;
                        case "root" -> root = true;
                        default -> throw bad(holds + c);
                    }
                } else if (c.isJsonObject()) {
                    final JsonObject f = c.getAsJsonObject();
                    keys(f, List.of("floor", "blocks"), "a control");
                    if (f.size() != 1) {
                        throw bad(holds + c);
                    }
                    if (f.has("floor")) {
                        floor = OptionalInt.of(whole(f.get("floor"), what + ".floor", 0, 100000));
                    } else {
                        blocks.add(ref("control_group", text(f.get("blocks"), what + ".blocks"), what + ".blocks"));
                    }
                } else {
                    throw bad(holds + c);
                }
            }
            return new Model.Controls(silence, root, floor, blocks);
        }

        List<Bonus> bonuses(final JsonElement e, final Policy policy, final String what) {
            final JsonArray a = array(e, what);
            final List<Bonus> out = new ArrayList<>();
            for (int i = 0; i < a.size(); i++) {
                out.add(bonus(a.get(i), policy, what + "[" + i + "]"));
            }
            return out;
        }

        Bonus bonus(final JsonElement e, final Policy policy, final String what) {
            final JsonObject o = obj(e, what);
            keys(o, List.of("scope", "spell", "tag", "stat", "percent", "flat"), "a bonus");
            final String scope = text(need(o, "scope"), what + ".scope");
            final ResourceLocation stat = stat(text(need(o, "stat"), what + ".stat"));
            final Amount percent = o.has("percent") ? amount(o.get("percent"), what + ".percent") : Amount.ZERO;
            final Amount flat = o.has("flat") ? amount(o.get("flat"), what + ".flat") : Amount.ZERO;
            switch (scope) {
                case "global" -> {
                    if (o.has("spell") || o.has("tag")) {
                        throw bad(what + ": a global bonus names no spell or tag");
                    }
                    return new Bonus(Bonus.Scope.GLOBAL, null, stat, percent, flat);
                }
                case "spell" -> {
                    if (policy != Policy.ANY) {
                        throw bad(what + ": a " + policy.name().toLowerCase(Locale.ROOT) + "'s bonuses are global or on a tag, not on one spell");
                    }
                    if (!o.has("spell") || o.has("tag")) {
                        throw bad(what + ": a spell-scope bonus names its \"spell\" (and no tag)");
                    }
                    return new Bonus(Bonus.Scope.SPELL, ref("spell", text(o.get("spell"), what + ".spell"), what + ".spell"), stat, percent, flat);
                }
                case "tag" -> {
                    if (!o.has("tag") || o.has("spell")) {
                        throw bad(what + ": a tag-scope bonus names its \"tag\" (and no spell)");
                    }
                    final ResourceLocation tag = ref("tag", text(o.get("tag"), what + ".tag"), what + ".tag");
                    final Optional<Defs.Tag> t = def("tag", tag);
                    if (policy == Policy.FRAME && t.isPresent() && t.get().kind() != Defs.TagKind.SCHOOL) {
                        throw bad(what + ": a frame's bonus on a tag needs a tag of kind school, and " + tag + " is of kind " + kindName(t.get()));
                    }
                    return new Bonus(Bonus.Scope.TAG, tag, stat, percent, flat);
                }
                default -> throw bad(what + ": \"scope\" must be spell, tag or global, not " + scope);
            }
        }

        String kindName(final Defs.Tag t) {
            return t.kind().name().toLowerCase(Locale.ROOT);
        }

        List<Model.Trigger> triggers(final JsonElement e, final String keyPrefix, final String what) {
            final JsonArray a = array(e, what);
            final List<Model.Trigger> out = new ArrayList<>();
            for (int i = 0; i < a.size(); i++) {
                out.add(trigger(a.get(i), keyPrefix + i, i, what + "[" + i + "]"));
            }
            return out;
        }

        Model.Trigger trigger(final JsonElement e, final String key, final int n, final String what) {
            final JsonObject o = obj(e, what);
            keys(o, plus(TRIGGER_KEYS, "any_spell", "do"), "a trigger");
            final Model.Trigger t = subscription(o, key, what + ".");
            final List<Model.PieceCall> actions = calls(need(o, "do"), "trigger/" + n + "/do/", false, what + ".do");
            if (t.on() == Model.EventKind.HIT_PRE) {
                for (final Model.PieceCall c : actions) {
                    if (!c.piece().equals(Builtins.MODIFY_HIT)) {
                        throw bad(what + ".do: a hit_pre trigger runs only " + Builtins.MODIFY_HIT + ", not " + c.piece() + " (it may change the hit, never make one)");
                    }
                }
            }
            return t.doing(actions);
        }

        /** Everything a trigger has but its actions: what a curio source is too. */
        Model.Trigger subscription(final JsonObject o, final String key, final String what) {
            final String in = what.isEmpty() ? "a source" : what.substring(0, what.length() - 1);
            // The contract names events as cantrip:hit and so on (2.9); the bare name is read the same.
            final String onText = text(need(o, "on"), what + "on");
            final String on = onText.startsWith("cantrip:") ? onText.substring("cantrip:".length()) : onText;
            final Model.EventKind kind = lower(Model.EventKind.class, on, what + "on");
            final Model.As as = o.has("as") ? lower(Model.As.class, text(o.get("as"), what + "as"), what + "as") : Model.As.CASTER;
            final double range = o.has("range") ? num(o.get("range"), what + "range") : 8;
            if (range <= 0 || range > 256) {
                throw bad(what + "range must lie between 0 and 256, not " + range);
            }
            final Model.Match match = o.has("match") ? match(o.get("match"), kind, what + "match") : Model.Match.ANY;
            Optional<Condition> when = Optional.empty();
            if (o.has("when")) {
                when = Optional.of(read(env.rules().condition(o.get("when")), what + "when"));
            }
            final Model.Include include = new Model.Include(flag(o, "include_free", in), flag(o, "include_periodic", in), flag(o, "include_minions", in),
                    flag(o, "include_assists", in));
            final int cooldown = o.has("cooldown") ? whole(o.get("cooldown"), what + "cooldown", 0, 10_000_000) : 0;
            return new Model.Trigger(key, kind, as, range, match, when, include, flag(o, "once_per_cast", in), cooldown, flag(o, "any_spell", in), List.of());
        }

        Model.Match match(final JsonElement e, final Model.EventKind on, final String what) {
            final JsonObject o = obj(e, what);
            keys(o, List.of("spell", "tag", "element", "status", "target_status", "has_stat", "reason", "fresh", "by_bearer", "source_living",
                    "relation", "broken", "same_species"), "a match");
            final Set<ResourceLocation> held = new LinkedHashSet<>();
            if (o.has("target_status")) {
                final JsonElement t = o.get("target_status");
                if (t.isJsonArray()) {
                    held.addAll(refList(t, "status", what + ".target_status"));
                    if (held.isEmpty()) {
                        throw bad("\"" + what + ".target_status\" names at least one status");
                    }
                } else {
                    held.add(ref("status", text(t, what + ".target_status"), what + ".target_status"));
                }
            }
            final Optional<ResourceLocation> hasStat = o.has("has_stat") ? Optional.of(stat(text(o.get("has_stat"), what + ".has_stat"))) : Optional.empty();
            Optional<String> reason = Optional.empty();
            if (o.has("reason")) {
                final String r = text(o.get("reason"), what + ".reason");
                final List<String> can = REASONS.getOrDefault(on, List.of());
                if (!can.contains(r)) {
                    throw bad("\"" + what + ".reason\" cannot be " + r + " on " + on.name().toLowerCase(Locale.ROOT)
                            + (can.isEmpty() ? ", an event with no reason" : " (its reasons: " + String.join(", ", can) + ")"));
                }
                reason = Optional.of(r);
            }
            return new Model.Match(optRef(o, "spell", "spell", what), optRef(o, "tag", "tag", what), optRef(o, "element", "element", what),
                    optRef(o, "status", "status", what), held, hasStat, reason, optBool(o, "fresh", what), optBool(o, "by_bearer", what),
                    optBool(o, "source_living", what),
                    o.has("relation") ? Optional.of(lower(Who.Relation.class, text(o.get("relation"), what + ".relation"), what + ".relation")) : Optional.empty(),
                    optBool(o, "broken", what), optBool(o, "same_species", what));
        }

        Optional<ResourceLocation> optRef(final JsonObject o, final String key, final String kind, final String what) {
            return o.has(key) ? Optional.of(ref(kind, text(o.get(key), what + "." + key), what + "." + key)) : Optional.empty();
        }

        Optional<Boolean> optBool(final JsonObject o, final String key, final String what) {
            return o.has(key) ? Optional.of(bool(o.get(key), what + "." + key)) : Optional.empty();
        }

        boolean flag(final JsonObject o, final String key, final String what) {
            return o.has(key) && bool(o.get(key), what + "." + key);
        }

        // ---- statuses, control groups, recharge, the staff's parts, curios, creatures ----

        Defs.Status status(final ResourceLocation id, final JsonObject o) {
            Model.Stacking stacking = Model.Stacking.REFRESH;
            if (o.has("stacking")) {
                stacking = lower(Model.Stacking.class, text(o.get("stacking"), "stacking"), "stacking");
            }
            final int maxStacks = o.has("max_stacks") ? whole(o.get("max_stacks"), "max_stacks", 1, 1000) : 1;
            final JsonElement d = need(o, "duration");
            final OptionalInt duration;
            if (d.isJsonPrimitive() && d.getAsJsonPrimitive().isString()) {
                if (!"permanent".equals(d.getAsString())) {
                    throw bad("\"duration\" is a whole number of ticks or \"permanent\", not " + d);
                }
                duration = OptionalInt.empty();
            } else {
                duration = OptionalInt.of(whole(d, "duration", 1, 100_000_000));
            }
            Model.Boon boon = o.has("boon") ? boon(o.get("boon"), id + "#", Policy.ANY) : Model.Boon.EMPTY;
            Optional<Model.Pulse> pulse = Optional.empty();
            if (o.has("pulse")) {
                final JsonObject p = obj(o.get("pulse"), "pulse");
                keys(p, List.of("every", "per_stack", "do"), "a pulse");
                final int every = whole(need(p, "every"), "pulse.every", 1, 100_000_000);
                pulse = Optional.of(new Model.Pulse(every, flag(p, "per_stack", "pulse"), calls(need(p, "do"), "pulse/do/", true, "pulse.do")));
                // A contagious status (sketch 11, B1): a pulse spends no budget, so a pulse that applies its own status
                // would spread through a crowd on no budget at all, each pulse one deeper, until the depth cap. Spreading
                // goes through a trigger, whose actions spend the root's and the bearer's budgets.
                // (Compared as the piece reads it, so a bare name, "plague" for cantrip:plague, counts too.)
                if (applied(pulse.get().actions()).contains(id)) {
                    throw bad("the pulse applies " + id + " itself: a pulse spends no budget, so a status may spread only through a trigger, whose actions do");
                }
            }
            final List<Model.MobEffectSpec> mobEffects = new ArrayList<>();
            if (o.has("mob_effects")) {
                final JsonArray a = array(o.get("mob_effects"), "mob_effects");
                for (int i = 0; i < a.size(); i++) {
                    final JsonObject m = obj(a.get(i), "mob_effects[" + i + "]");
                    keys(m, List.of("effect", "amplifier"), "a mob effect");
                    final ResourceLocation effect = id(need(m, "effect"), "mob_effects[" + i + "].effect");
                    if (!env.mobEffectExists().test(effect)) {
                        throw bad("no mob effect " + effect);
                    }
                    mobEffects.add(new Model.MobEffectSpec(effect, m.has("amplifier") ? whole(m.get("amplifier"), "mob_effects[" + i + "].amplifier", 0, 255) : 0));
                }
            }
            // a status's controls live in Defs.Status.controls: the status's own list and its boon's are read together,
            // and the boon is stored with none of its own
            Model.Controls controls = o.has("controls") ? controls(o.get("controls"), "controls") : Model.Controls.NONE;
            final Model.Controls fromBoon = boon.controls();
            if (fromBoon != Model.Controls.NONE) {
                if (controls.floor().isPresent() && fromBoon.floor().isPresent()) {
                    throw bad("a floor control is in both \"controls\" and the boon's \"controls\": write it once");
                }
                final Set<ResourceLocation> blocks = new LinkedHashSet<>(controls.blocks());
                blocks.addAll(fromBoon.blocks());
                controls = new Model.Controls(controls.silence() || fromBoon.silence(), controls.root() || fromBoon.root(),
                        controls.floor().isPresent() ? controls.floor() : fromBoon.floor(), blocks);
                boon = new Model.Boon(boon.bonuses(), boon.resistances(), boon.triggers(), boon.redirect(), Model.Controls.NONE);
            }
            final Set<ResourceLocation> groups = o.has("groups") ? new LinkedHashSet<>(refList(o.get("groups"), "control_group", "groups")) : Set.of();
            if (groups.isEmpty() && (controls.root() || controls.silence())) {
                throw bad("it holds its bearer (" + (controls.root() ? "root" : "silence") + ") and names no control group: \"groups\" says which clarity follows it");
            }
            Model.Show show = Model.Show.NONE;
            if (o.has("show")) {
                final JsonObject s = obj(o.get("show"), "show");
                keys(s, List.of("on_start", "on_change", "on_end"), "a show");
                show = new Model.Show(outcome(s, "on_start"), outcome(s, "on_change"), outcome(s, "on_end"));
            }
            return new Defs.Status(id, stacking, maxStacks, duration, boon, pulse, mobEffects, controls, groups, show);
        }

        Defs.ControlGroup controlGroup(final ResourceLocation id, final JsonObject o) {
            final ResourceLocation name = ref("status", text(need(o, "clarity"), "clarity"), "clarity");
            final Defs.Status clarity = this.<Defs.Status>def("status", name).orElseThrow(() -> bad("names status " + name + ", which was refused"));
            if (!clarity.controls().blocks().contains(id)) {
                throw bad("its clarity " + name + " does not block it: that status needs { \"blocks\": \"" + id + "\" } among its controls");
            }
            if (!clarity.groups().isEmpty()) {
                throw bad("its clarity " + name + " is itself in a control group, so a hold could refuse it");
            }
            if (clarity.duration().isEmpty()) {
                throw bad("its clarity " + name + " is permanent: one hold would make a creature immune for good");
            }
            return new Defs.ControlGroup(id, name);
        }

        Optional<Outcome> outcome(final JsonObject o, final String key) {
            return o.has(key) ? Optional.of(read(env.rules().outcome(o.get(key)), key)) : Optional.empty();
        }

        Defs.Recharge recharge(final ResourceLocation id, final JsonObject o) {
            Optional<Defs.TimeAvenue> time = Optional.empty();
            if (o.has("time")) {
                final JsonObject t = obj(o.get("time"), "time");
                keys(t, List.of("every", "amount", "in_combat"), "a time avenue");
                time = Optional.of(new Defs.TimeAvenue(whole(need(t, "every"), "time.every", 1, 100_000_000),
                        t.has("amount") ? whole(t.get("amount"), "time.amount", 1, 100_000) : 1, flag(t, "in_combat", "time")));
            }
            final Defs.Respawn respawn = o.has("respawn") ? lower(Defs.Respawn.class, text(o.get("respawn"), "respawn"), "respawn") : Defs.Respawn.KEEP;
            return new Defs.Recharge(id, time, restore(o, "rest"), restore(o, "site"), flag(o, "items", "recharge"), flag(o, "triggers", "recharge"), respawn);
        }

        Defs.Restore restore(final JsonObject o, final String key) {
            if (!o.has(key)) {
                return Defs.Restore.NONE;
            }
            final JsonElement e = o.get(key);
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
                return switch (e.getAsString()) {
                    case "all" -> Defs.Restore.ALL;
                    case "none" -> Defs.Restore.NONE;
                    default -> throw bad("\"" + key + "\" is \"all\", \"none\" or a whole number, not " + e);
                };
            }
            return new Defs.Restore(false, whole(e, key, 0, 100_000));
        }

        Defs.Frame frame(final ResourceLocation id, final JsonObject o) {
            return new Defs.Frame(id, id(need(o, "pattern"), "pattern"), o.has("bonuses") ? bonuses(o.get("bonuses"), Policy.FRAME, "bonuses") : List.of(),
                    resistances(o));
        }

        Defs.Wood wood(final ResourceLocation id, final JsonObject o) {
            return new Defs.Wood(id, things(need(o, "logs"), "logs", env.blockExists(), "block"),
                    o.has("bonuses") ? bonuses(o.get("bonuses"), Policy.WOOD, "bonuses") : List.of(), resistances(o), o.has("colour") ? Optional.of(colour(o)) : Optional.empty());
        }

        Defs.Enchantment enchantment(final ResourceLocation id, final JsonObject o) {
            final int cooldown = o.has("cooldown") ? whole(o.get("cooldown"), "cooldown", 0, 10_000_000) : 0;
            final List<Model.PieceCall> effect = calls(need(o, "break_effect"), id + "#break/", false, "break_effect");
            noSpellToReadFrom(effect, "an enchantment");
            return new Defs.Enchantment(id, cooldown, effect);
        }

        /** A part that is no spell's own has no spell to take a number or an element from. */
        void noSpellToReadFrom(final List<Model.PieceCall> calls, final String whose) {
            for (final Model.PieceCall c : flat(calls)) {
                if (c.read() instanceof Builtins.DamageSettings d && (d.element().isEmpty() || d.amount().isEmpty())) {
                    throw bad(c.path() + ": " + whose + " has no spell to take them from, so its damage names its \"element\" and its \"amount\"");
                }
                if (c.piece().equals(Builtins.id("heal")) && c.read() instanceof Builtins.AmountSettings h && h.amount().isEmpty()) {
                    throw bad(c.path() + ": " + whose + " has no spell to take it from, so its heal names its \"amount\"");
                }
            }
        }

        Defs.NamedEffect namedEffect(final ResourceLocation id, final JsonObject o) {
            final Model.PieceCall deliver = call(need(o, "deliver"), id + "#deliver", false);
            final EffectPiece<?> piece = env.pieces().get(deliver.piece());
            if (piece.kind() != PieceKind.DELIVERY) {
                throw bad("\"deliver\" is a delivery (a chain, a zone, a burst), not " + deliver.piece());
            }
            final String results = text(need(o, "results"), "results");
            if (!piece.openChildren().contains(results)) {
                throw bad("\"results\": " + deliver.piece() + " has no open child list \"" + results + "\" (open: "
                        + String.join(", ", piece.openChildren().stream().sorted().toList()) + ")");
            }
            noSpellToReadFrom(List.of(deliver), "a curio");
            return new Defs.NamedEffect(id, deliver, results);
        }

        Defs.NamedEffect effectOf(final JsonObject o) {
            final ResourceLocation name = ref("named_effect", text(need(o, "effect"), "effect"), "effect");
            return this.<Defs.NamedEffect>def("named_effect", name).orElseThrow(() -> bad("names named effect " + name + ", which was refused"));
        }

        Defs.CurioSource curioSource(final ResourceLocation id, final JsonObject o) {
            final Defs.Things items = things(need(o, "items"), "items", env.itemExists(), "item");
            final Defs.NamedEffect effect = effectOf(o);
            final Model.Trigger trigger = subscription(o, id + "#", "");
            if (trigger.on() == Model.EventKind.HIT_PRE) {
                throw bad("\"on\" cannot be hit_pre: a source makes an effect, it never changes a hit");
            }
            final JsonObject settings = o.has("settings") ? obj(o.get("settings"), "settings") : new JsonObject();
            checkSettings(effect.deliver(), effect.deliver().path(), settings);
            return new Defs.CurioSource(id, items, effect.id(), trigger, settings);
        }

        Defs.CurioResult curioResult(final ResourceLocation id, final JsonObject o) {
            final Defs.Things items = things(need(o, "items"), "items", env.itemExists(), "item");
            final Defs.NamedEffect effect = effectOf(o);
            final boolean pulses = effect.deliver().piece().equals(ZONE) && effect.results().equals("each_pulse");
            // Each call's path holds this file's ID, so two results of one effect are two hits to the ledger, never a repeat.
            final List<Model.PieceCall> actions = calls(need(o, "do"), id + "#do/", pulses, "do");
            noSpellToReadFrom(actions, "a curio");
            return new Defs.CurioResult(id, items, effect.id(), actions);
        }

        // ---- enemies [contract 2.13] ----

        Defs.Kind kind(final ResourceLocation id, final JsonObject o) {
            tagOfKind(id, Defs.TagKind.CREATURE_KIND, "a kind");
            final int priority = o.has("priority") ? whole(o.get("priority"), "priority", -1_000_000, 1_000_000) : 0;
            return new Defs.Kind(id, entities(o), priority, percentages(o, "immunities"), reactions(id, o, "a kind"));
        }

        Defs.Type type(final ResourceLocation id, final JsonObject o) {
            tagOfKind(id, Defs.TagKind.CREATURE_TYPE, "a type");
            return new Defs.Type(id, entities(o), amounts(o), starts(o), reactions(id, o, "a type"));
        }

        Defs.Species species(final ResourceLocation id, final JsonObject o) {
            tagOfKind(id, Defs.TagKind.SPECIES, "a species");
            final List<ResourceLocation> entities = new ArrayList<>();
            for (final JsonElement x : array(need(o, "entities"), "entities")) {
                final String s = text(x, "entities");
                if (s.startsWith("#")) {
                    throw bad("\"entities\" of a species lists entity types, not a tag (" + s + "): two species for one creature could not be told apart");
                }
                entities.add(entity(s));
            }
            if (entities.isEmpty()) {
                throw bad("\"entities\" lists at least one entity type");
            }
            final ResourceLocation kind = ref("kind", text(need(o, "kind"), "kind"), "kind");
            final List<ResourceLocation> types = o.has("types") ? refList(o.get("types"), "type", "types") : List.of();
            Defs.BreakRule breaks = Defs.BreakRule.NONE;
            if (o.has("break")) {
                final JsonObject b = obj(o.get("break"), "break");
                keys(b, List.of("share", "window", "lockout"), "a species' break");
                breaks = new Defs.BreakRule(optWhole(b, "share", "break", 1, 100), optWhole(b, "window", "break", 1, 72_000), optWhole(b, "lockout", "break", 0, 72_000));
            }
            final Map<ResourceLocation, Integer> clarity = new LinkedHashMap<>();
            if (o.has("clarity")) {
                final JsonObject c = obj(o.get("clarity"), "clarity");
                for (final String key : c.keySet()) {
                    clarity.put(ref("control_group", key, "clarity"), whole(c.get(key), "clarity." + key, 1, 72_000));
                }
            }
            final List<Defs.Behaviour> behaviours = new ArrayList<>();
            if (o.has("behaviours")) {
                final JsonArray all = array(o.get("behaviours"), "behaviours");
                for (int i = 0; i < all.size(); i++) behaviours.add(behaviour(all.get(i), "behaviours[" + i + "]"));
            }
            return new Defs.Species(id, entities, kind, types, amounts(o), breaks, clarity, starts(o), reactions(id, o, "a species"), behaviours);
        }

        /** The keys that are Cantrip's, the same for every behaviour; the rest are the behaviour's own, and it checks them. */
        Defs.Behaviour behaviour(final JsonElement x, final String what) {
            final JsonObject own = Spelling.settle(obj(x, what).deepCopy(), List.of("behaviour")).getOrThrow(DataReader::bad);
            final ResourceLocation name = id(need(own, "behaviour"), what + ".behaviour");
            final SpeciesBehaviour<?> does = env.behaviours().get(name);
            if (does == null) {
                throw bad("\"" + what + "\": there is no behaviour " + name + " (there are " + String.join(", ", env.behaviours().keySet().stream().map(ResourceLocation::toString).sorted().toList()) + ")");
            }
            final int chance = own.has("chance") ? whole(own.get("chance"), what + ".chance", 1, 100) : 100;
            final int cooldown = own.has("cooldown") ? whole(own.get("cooldown"), what + ".cooldown", 0, 72_000) : 0;
            final List<ResourceLocation> elements = own.has("elements") ? refList(own.get("elements"), "element", what + ".elements") : List.of();
            final Optional<Condition> when = own.has("when") ? Optional.of(read(env.rules().condition(own.get("when")), what + ".when")) : Optional.empty();
            final Optional<Outcome> show = own.has("show") ? Optional.of(read(env.rules().outcome(own.get("show")), what + ".show")) : Optional.empty();
            final boolean periodic = flag(own, "include_periodic", what);
            for (final String key : List.of("behaviour", "chance", "cooldown", "elements", "when", "show", "include_periodic")) own.remove(key);
            final DataResult<?> r = does.read(own, penv);
            if (r.error().isPresent()) {
                throw bad("\"" + what + "\": " + name + ": " + r.error().get().message());
            }
            return new Defs.Behaviour(name, does, r.result().orElse(null), chance, cooldown, elements, when, periodic, show);
        }

        OptionalInt optWhole(final JsonObject o, final String key, final String what, final int min, final int max) {
            return o.has(key) ? OptionalInt.of(whole(o.get(key), what + "." + key, min, max)) : OptionalInt.empty();
        }

        ResourceLocation entity(final String text) {
            final ResourceLocation t = parse(text, "entities");
            if (!env.entityExists().test(t)) {
                throw bad("no entity type " + t);
            }
            return t;
        }

        /** A Kind's or a Type's "entities": entity types, each checked, and the game's entity type tags, not checked. Absent: a
         *  file only a Species names. */
        Defs.Entities entities(final JsonObject o) {
            final List<ResourceLocation> types = new ArrayList<>();
            final List<ResourceLocation> tags = new ArrayList<>();
            if (o.has("entities")) {
                for (final JsonElement x : array(o.get("entities"), "entities")) {
                    final String s = text(x, "entities");
                    if (s.startsWith("#")) {
                        tags.add(parse(s.substring(1), "entities"));
                    } else {
                        types.add(entity(s));
                    }
                }
            }
            return new Defs.Entities(types, tags);
        }

        /** The statuses a creature is given when it first joins the world. */
        List<ResourceLocation> starts(final JsonObject o) {
            return o.has("statuses") ? refList(o.get("statuses"), "status", "statuses") : List.of();
        }

        /** A creature's reactions: triggers with no spell behind them, so their numbers are written out. */
        List<Model.Trigger> reactions(final ResourceLocation id, final JsonObject o, final String whose) {
            final List<Model.Trigger> out = o.has("triggers") ? triggers(o.get("triggers"), id + "#triggers/", "triggers") : List.of();
            noSpellToReadFrom(actionsOf(out), whose);
            return out;
        }

        Defs.BreakDisplay breakDisplay(final ResourceLocation id, final JsonObject o) {
            return new Defs.BreakDisplay(id, o.has("steps") ? whole(o.get("steps"), "steps", 1, 100) : 4, outcome(o, "on_fill"), outcome(o, "on_break"), outcome(o, "on_end"));
        }

        Defs.ResistanceDisplay resistanceDisplay(final ResourceLocation id, final JsonObject o) {
            final ResourceLocation element = ref("element", text(need(o, "element"), "element"), "element");
            return new Defs.ResistanceDisplay(id, element, read(env.rules().outcome(need(o, "show")), "show"));
        }

        // ---- values ----

        /** Reads an ID that names a file of this kind: it must exist (read or not), and this file now names it. */
        ResourceLocation ref(final String kind, final String text, final String what) {
            final ResourceLocation id = parse(text, what);
            if (!known(kind, id)) {
                throw bad("\"" + what + "\" names " + LABELS.get(kind) + " " + id + ", and there is no such file");
            }
            return id;
        }

        List<ResourceLocation> refList(final JsonElement e, final String kind, final String what) {
            final JsonArray a = array(e, what);
            final List<ResourceLocation> out = new ArrayList<>();
            for (final JsonElement x : a) {
                out.add(ref(kind, text(x, what), what));
            }
            return out;
        }

        /** A stat ID: a bare name means {@code cantrip:}; it must be a stat. */
        ResourceLocation stat(final String text) {
            final ResourceLocation id = parse(text.contains(":") ? text : "cantrip:" + text, "stat");
            if (!StatDef.all().containsKey(id)) {
                throw bad("no stat " + id + " (the stats: " + String.join(", ", StatDef.all().keySet().stream().map(r -> r.getPath()).toList()) + ")");
            }
            return id;
        }

        /** A bonus's number: a bare number is a constant, an object a Heddle quantity. */
        Amount amount(final JsonElement e, final String what) {
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
                return Amount.of(num(e, what));
            }
            if (e.isJsonObject()) {
                return new Amount.Rule(read(env.rules().quantity(e), what));
            }
            throw bad("\"" + what + "\" is a number or a Heddle quantity, not " + e);
        }

        <T> T read(final DataResult<T> r, final String what) {
            if (r.error().isPresent()) {
                throw bad(what + ": " + r.error().get().message());
            }
            return r.result().orElseThrow(() -> bad(what + ": nothing read"));
        }
    }

    // ---- plain JSON helpers ----------------------------------------------------------------------------------------------

    private static String withoutFile(final String message, final ResourceLocation id) {
        final String head = id + ": ";
        return message.startsWith(head) ? message.substring(head.length()) : message;
    }

    private static void keys(final JsonObject o, final List<String> allowed, final String what) {
        for (final String key : o.keySet()) {
            if (!allowed.contains(key)) {
                throw bad("unknown key \"" + key + "\": " + what + " holds " + String.join(", ", allowed));
            }
        }
    }

    private static JsonElement need(final JsonObject o, final String key) {
        final JsonElement e = o.get(key);
        if (e == null) {
            throw bad("no \"" + key + "\"");
        }
        return e;
    }

    private static JsonObject obj(final JsonElement e, final String what) {
        if (e == null || !e.isJsonObject()) {
            throw bad("\"" + what + "\" must be an object");
        }
        return e.getAsJsonObject();
    }

    private static JsonArray array(final JsonElement e, final String what) {
        if (e == null || !e.isJsonArray()) {
            throw bad("\"" + what + "\" must be a list");
        }
        return e.getAsJsonArray();
    }

    private static String text(final JsonElement e, final String what) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
            throw bad("\"" + what + "\" must be a string");
        }
        return e.getAsString();
    }

    private static boolean bool(final JsonElement e, final String what) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) {
            throw bad("\"" + what + "\" must be true or false");
        }
        return e.getAsBoolean();
    }

    private static double num(final JsonElement e, final String what) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            throw bad("\"" + what + "\" must be a number");
        }
        final double d = ((JsonPrimitive) e).getAsDouble();
        if (!Double.isFinite(d)) {
            throw bad("\"" + what + "\" must be a finite number");
        }
        return d;
    }

    private static int whole(final JsonElement e, final String what, final int min, final int max) {
        final double d = num(e, what);
        if (d != Math.rint(d)) {
            throw bad("\"" + what + "\" must be a whole number, not " + d);
        }
        if (d < min || d > max) {
            throw bad("\"" + what + "\" must lie between " + min + " and " + max + ", not " + (long) d);
        }
        return (int) d;
    }

    /** An ID that carries its namespace: only a piece's own name may leave it off. */
    private static ResourceLocation id(final JsonElement e, final String what) {
        return parse(text(e, what), what);
    }

    private static ResourceLocation parse(final String s, final String what) {
        final ResourceLocation r = s.contains(":") ? ResourceLocation.tryParse(s) : null;
        if (r == null) {
            throw bad("\"" + what + "\" must be an ID with its namespace (namespace:path), not " + s);
        }
        return r;
    }

    /** An enum value written in lower case. */
    private static <E extends Enum<E>> E lower(final Class<E> type, final String s, final String what) {
        for (final E e : EnumSet.allOf(type)) {
            if (e.name().toLowerCase(Locale.ROOT).equals(s)) {
                return e;
            }
        }
        throw bad("\"" + what + "\" must be one of " + EnumSet.allOf(type).stream().map(e -> e.name().toLowerCase(Locale.ROOT)).toList() + ", not " + s);
    }
}
