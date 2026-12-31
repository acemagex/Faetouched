package dev.acemagex.stint.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Spelling;
import dev.acemagex.heddle.api.Subject;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.stint.api.InputReturn;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.api.Workpieces;
import dev.acemagex.stint.data.Defs.ClockDef;
import dev.acemagex.stint.data.Defs.FinishDef;
import dev.acemagex.stint.data.Defs.InputDef;
import dev.acemagex.stint.data.Defs.PieceRule;
import dev.acemagex.stint.data.Defs.RemainsDef;
import dev.acemagex.stint.data.Defs.RemainsItem;
import dev.acemagex.stint.data.Defs.ResultDef;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.SessionDef;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.data.Defs.TargetFile;
import dev.acemagex.stint.data.Defs.YieldDef;
import dev.acemagex.stint.step.Reveal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Reads one target file or one sequence file, with the checks one file can make alone (docs/data-formats-targets-and-sequences.md).
 * The checks across files (a target's sequence loaded, the floor) are {@link StintData#readAll}'s.
 * Every refusal is a message naming the file; nothing here touches the game, so plain tests read with it.
 */
public final class Readers {

    public static final String TARGET_FOLDER = "stint/target";
    public static final String SEQUENCE_FOLDER = "stint/sequence";
    public static final DataFormat TARGET_FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("stint", "target"), 1).build();
    public static final DataFormat SEQUENCE_FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("stint", "sequence"), 1).build();
    /** A sequence holds 1 to this many steps. */
    public static final int MAX_STEPS = 32;
    /** A step's ID: lower-case letters, digits and underscores, 1 to 32 characters. */
    public static final Pattern STEP_ID = Pattern.compile("[a-z0-9_]{1,32}");
    /** The keys of a target file that are Stint's; every other key is the kind's (Heddle reads them). A kind must not use these names (to be listed in Heddle's targets.md). */
    public static final Set<String> TARGET_KEYS = Set.of("format", "sequence", "numbers", "shown", "floor", "watch", "reveal", "session", "placed_from", "pattern");
    /** A step's keys, all Stint's: the step type's own settings sit under {@code "settings"} (as Knack's behaviours' do), so a key Stint adds later never meets one of a type's. */
    /** The longest {@code fail_text}: it stands on one line over the hotbar. */
    public static final int MAX_FAIL_TEXT = 100;
    public static final Set<String> STEP_KEYS = Set.of("id", "type", "optional", "length", "on_fail", "needs", "input", "settings", "ended_by", "fail_text");
    /** The step type that marks: only first in a sequence. */
    public static final ResourceLocation MARK = ResourceLocation.fromNamespaceAndPath("stint", "mark");
    /** 0.2.0: the step type whose props a beat's {@code along} and a drive's {@code props} name. */
    public static final ResourceLocation SET_PROPS = ResourceLocation.fromNamespaceAndPath("stint", "set_props");
    /** 0.2.0: the beat, never optional (two open at once would share one run). */
    public static final ResourceLocation BEAT = ResourceLocation.fromNamespaceAndPath("stint", "beat");
    /** 0.3.0: the memory step, never optional. */
    public static final ResourceLocation RECALL = ResourceLocation.fromNamespaceAndPath("stint", "recall");

    /** One of Stint's own step types: whether it sets props is known. */
    private static boolean ownType(final ResourceLocation type) {
        return type.getNamespace().equals(SET_PROPS.getNamespace());
    }

    /** The set_props step a built-in step's settings name, if any (a beat's along, a drive's props). */
    static Optional<String> propsStepNamed(final StepDef d) {
        if (d.settings() instanceof dev.acemagex.stint.step.BeatStep.Settings b) return b.along();
        if (d.settings() instanceof dev.acemagex.stint.step.Drive.Settings dr) return Optional.of(dr.props());
        if (d.settings() instanceof dev.acemagex.stint.step.RecallStep.Settings rc) return rc.along();
        if (d.settings() instanceof dev.acemagex.stint.step.HammerStep.Settings hm) return Optional.of(hm.props());
        if (d.settings() instanceof dev.acemagex.stint.step.TraceStep.Settings tr && tr.sourceSettings() instanceof dev.acemagex.stint.step.WebSource.Settings web) return Optional.of(web.along());
        if (d.settings() instanceof dev.acemagex.stint.step.ChiselStep.Settings ch && ch.sourceSettings() instanceof dev.acemagex.stint.step.WebSource.Settings web) return Optional.of(web.along());
        return Optional.empty();
    }

    private static final Set<String> SEQUENCE_KEYS = Set.of("format", "steps", "harvest", "yield", "hand_off", "remains", "clock", "finish", "results");
    private static final Set<String> FINISH_KEYS = Set.of("along", "light_ticks", "pop_ticks", "light_colour", "pop_sound", "effect");
    private static final Set<String> CLOCK_KEYS = Set.of("from", "through", "length", "zero");
    private static final Set<String> REVEAL_KEYS = Set.of("colour", "style", "edges", "flat_joins", "width");
    private static final Set<String> INPUT_KEYS = Set.of("item", "count", "returns", "name");
    private static final Set<String> RESULT_KEYS = Set.of("id", "count", "name");
    private static final Set<String> SESSION_KEYS = Set.of("idle_ticks", "max_distance");
    /** A step draws at most this many inputs, and a stint gives at most this many results (0.14.0). */
    public static final int MAX_INPUTS = 8;
    public static final int MAX_RESULTS = 8;
    /** A target file names at most this many items it was placed from, and as many patterns (0.21.0). */
    public static final int MAX_PIECES = 64;
    /** A target's own idle time is at most an hour, and its distance at most this many blocks (0.14.0). */
    public static final int MAX_IDLE_TICKS = 72000;
    public static final int MAX_SESSION_DISTANCE = 64;
    private static final Set<String> YIELD_KEYS = Set.of("score", "run");
    /** A step type's ID, a sequence's and a target file's are at most this long: they travel in every summary. */
    public static final int MAX_ID = 64;
    /** A target file shows at most this many numbers (the summary's preview). */
    public static final int MAX_SHOWN = 8;
    /** A watched zone reaches at most this many layers above its box. */
    public static final int MAX_WATCH_ABOVE = 8;

    /** Reads a target file's kind and settings: {@code Targets.read} in the game, a stand-in in tests. */
    @FunctionalInterface
    public interface TargetRead {
        DataResult<TargetSpec> read(JsonObject json, Set<String> callerKeys, RuleReader rules);
    }

    /** What reading needs: Heddle's rule reader for this load, the step types, the target kinds' reader, and which items there are. */
    public record Env(RuleReader rules, Function<ResourceLocation, Optional<StepType<?, ?, ?>>> types, TargetRead targets, Predicate<ResourceLocation> items) {
        /** With every item taken as known (tests with no game). */
        public Env(final RuleReader rules, final Function<ResourceLocation, Optional<StepType<?, ?, ?>>> types, final TargetRead targets) {
            this(rules, types, targets, id -> true);
        }
    }

    private Readers() {
    }

    /**
     * 0.7.0: Stint's own test files ({@code stint:test/...}, in its jar) load only when the test switch sets this, at
     * construction; without it the loader leaves them out unread (docs/testing.md).
     */
    public static volatile boolean stintTestFiles;

    /** Whether an ID is one of Stint's own test files. */
    public static boolean stintTestFile(final ResourceLocation id) {
        return id.getNamespace().equals("stint") && id.getPath().startsWith("test/");
    }

    /** A pack may not write under {@code stint:}; Stint's own test files load under the test switch alone. */
    public static String namespaceProblem(final ResourceLocation id) {
        if (stintTestFiles && stintTestFile(id)) return id.toString().length() > MAX_ID ? "a file's ID is at most " + MAX_ID + " characters" : null;
        if (id.getNamespace().equals("stint")) return "a pack may not write files under stint: (Stint's own namespace)";
        return id.toString().length() > MAX_ID ? "a file's ID is at most " + MAX_ID + " characters (it travels in every summary)" : null;
    }

    public static DataResult<TargetFile> target(final ResourceLocation id, final JsonElement element, final Env env) {
        final String ns = namespaceProblem(id);
        if (ns != null) return err(id, ns);
        if (!element.isJsonObject()) return err(id, "a target file is a JSON object");
        final JsonObject json = element.getAsJsonObject();
        final DataResult<Integer> format = TARGET_FORMAT.check(json, id);
        if (format.error().isPresent()) return DataResult.error(() -> format.error().get().message());
        final ResourceLocation sequence = location(json.get("sequence"));
        if (sequence == null) return err(id, "\"sequence\" names the sequence file a stint on this target plays (an ID)");
        final Map<String, Quantity> numbers = new LinkedHashMap<>();
        if (json.has("numbers")) {
            if (!json.get("numbers").isJsonObject()) return err(id, "\"numbers\" is an object of named quantities");
            for (final Map.Entry<String, JsonElement> e : json.getAsJsonObject("numbers").entrySet()) {
                if (!STEP_ID.matcher(e.getKey()).matches()) return err(id, "a number's name is lower-case letters, digits and underscores: " + e.getKey());
                final DataResult<Quantity> q = env.rules().quantity(e.getValue());
                if (q.error().isPresent()) return err(id, "number " + e.getKey() + ": " + q.error().get().message());
                numbers.put(e.getKey(), q.result().orElseThrow());
            }
        }
        final List<String> shown = new ArrayList<>();
        if (json.has("shown")) {
            if (!json.get("shown").isJsonArray()) return err(id, "\"shown\" is a list of number names");
            for (final JsonElement e : json.getAsJsonArray("shown")) {
                final String s = string(e);
                if (s == null || !numbers.containsKey(s)) return err(id, "\"shown\" names a number this file draws, not " + e);
                shown.add(s);
            }
            if (shown.size() > MAX_SHOWN) return err(id, "\"shown\" names at most " + MAX_SHOWN + " numbers");
        }
        // the builder's floor is named on every target file, so a vein file that forgets it is refused rather than losing the floor
        final String floor = string(json.get("floor"));
        if (!"ore".equals(floor) && !"none".equals(floor)) return err(id, "\"floor\" is required: \"ore\" (the builder's floor) or \"none\", not " + json.get("floor"));
        final boolean ore = "ore".equals(floor);
        int above = 0;
        if (json.has("watch")) {
            if (!json.get("watch").isJsonObject()) return err(id, "\"watch\" is an object: { \"above\": <0 to " + MAX_WATCH_ABOVE + "> }");
            final JsonObject w = json.getAsJsonObject("watch");
            for (final String k : w.keySet()) if (!k.equals("above")) return err(id, "\"watch\" has no key \"" + k + "\"");
            final Integer a = whole(w.get("above"));
            if (a == null || a < 0 || a > MAX_WATCH_ABOVE) return err(id, "\"watch\".\"above\" is a whole number from 0 to " + MAX_WATCH_ABOVE);
            above = a;
        }
        // 0.5.0 (B-171): how every client shows the members' open faces while the stint is in play; 0.8.0: a tint or an outline
        Optional<Reveal.Look> reveal = Optional.empty();
        if (json.has("reveal")) {
            final DataResult<Reveal.Look> look = reveal(id, json.get("reveal"));
            if (look.error().isPresent()) return DataResult.error(() -> look.error().get().message());
            reveal = look.result();
        }
        SessionDef session = SessionDef.DEFAULT;
        if (json.has("session")) {
            final DataResult<SessionDef> s = session(id, json.get("session"));
            if (s.error().isPresent()) return DataResult.error(() -> s.error().get().message());
            session = s.result().orElseThrow();
        }
        final DataResult<TargetSpec> spec = env.targets().read(json, TARGET_KEYS, env.rules());
        if (spec.error().isPresent()) return err(id, spec.error().get().message());
        final TargetSpec s = spec.result().orElseThrow();
        // by Heddle's kind IDs, as "watch" is: a zone or an entity has no members to tint; another mod's kind is not known here
        if (reveal.isPresent() && (s.kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone"))
                || s.kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "entity")))) {
            return err(id, "\"reveal\" tints a target's members, and " + s.kind() + " has none");
        }
        final DataResult<PieceRule> pieces = pieces(id, json, s.kind(), env);
        if (pieces.error().isPresent()) return DataResult.error(() -> pieces.error().get().message());
        final boolean zone = s.kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone"));
        if (json.has("watch") && !zone) return err(id, "\"watch\" is for a zone's target file (heddle:zone)");
        if (zone && ore) return err(id, "a zone is never ore: a disturbed zone fails its stint, and a stint on ore never fails");
        if (zone) {
            // a held zone is watched over its box and the layers above it, and Heddle watches at most ZoneWatches.MAX_VOLUME positions
            final int[] size = zoneMaxSize(json.get("max_size"));
            final long volume = (long) size[0] * (size[1] + above) * size[2];
            if (volume > WATCH_VOLUME) {
                return err(id, "a zone of max_size " + size[0] + " x " + size[1] + " x " + size[2] + " watched " + above + " layer(s) above holds " + volume
                        + " positions, more than Heddle watches (" + WATCH_VOLUME + "): lower max_size or watch.above");
            }
        }
        if (s.kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "block_blob"))) {
            // how big a vein may be is the file's own max_size (Heddle's, default 64); Stint's ceiling is what one summary
            // carries to every client, so a file asking for more is refused here rather than every large vein at its mark
            final Integer max = whole(json.get("max_size"));
            if (max != null && max > MAX_BLOB) {
                return err(id, "a blob's max_size is at most " + MAX_BLOB + " for a stint (every client is sent every member), not " + max);
            }
        }
        return DataResult.success(new TargetFile(id, s, sequence, numbers, shown, ore, above, reveal, session, pieces.result().orElseThrow()));
    }

    /** 0.21.0: {@code placed_from} and {@code pattern}, which workpieces a target file is for. */
    private static DataResult<PieceRule> pieces(final ResourceLocation id, final JsonObject json, final ResourceLocation kind, final Env env) {
        if (!json.has("placed_from") && !json.has("pattern")) return DataResult.success(PieceRule.ANY);
        if (kind.equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone")) || kind.equals(ResourceLocation.fromNamespaceAndPath("heddle", "entity"))) {
            return err(id, "\"placed_from\" and \"pattern\" ask about a workpiece, and " + kind + " is made of none");
        }
        final Set<ResourceLocation> items = new HashSet<>();
        final Set<TagKey<Item>> tags = new HashSet<>();
        final Set<ResourceLocation> patterns = new HashSet<>();
        for (final String key : List.of("placed_from", "pattern")) {
            if (!json.has(key)) continue;
            final boolean from = key.equals("placed_from");
            final String what = "\"" + key + "\" is " + (from ? "an item, a #tag" : "a pattern's ID") + " or a list of 1 to " + MAX_PIECES;
            final List<JsonElement> named = json.get(key).isJsonArray() ? json.getAsJsonArray(key).asList() : List.of(json.get(key));
            if (named.isEmpty() || named.size() > MAX_PIECES) return err(id, what);
            for (final JsonElement e : named) {
                final String s = string(e);
                final boolean tag = from && s != null && s.startsWith("#");
                final ResourceLocation rl = tag ? location(new JsonPrimitive(s.substring(1))) : location(e);
                if (rl == null) return err(id, what + ", not " + e);
                if (from && !tag && !env.items().test(rl)) return err(id, "\"placed_from\" names an item, and there is no item " + rl);
                if (tag) tags.add(TagKey.create(Registries.ITEM, rl));
                else (from ? items : patterns).add(rl);
            }
        }
        return DataResult.success(new PieceRule(items, tags, patterns));
    }

    /** 0.14.0: a target file's {@code session}, its own idle time and distance in place of Stint's. */
    private static DataResult<SessionDef> session(final ResourceLocation id, final JsonElement element) {
        if (!element.isJsonObject() || element.getAsJsonObject().isEmpty()) return err(id, "\"session\" is an object: { \"idle_ticks\"?, \"max_distance\"? }, with at least one of them");
        final DataResult<JsonObject> settled = Spelling.settle(element.getAsJsonObject(), SESSION_KEYS);
        if (settled.error().isPresent()) return err(id, "\"session\": " + settled.error().get().message());
        final JsonObject json = settled.getOrThrow();
        for (final String k : json.keySet()) if (!SESSION_KEYS.contains(k)) return err(id, "\"session\" has no key \"" + k + "\"");
        OptionalInt idle = OptionalInt.empty();
        if (json.has("idle_ticks")) {
            final Integer t = whole(json.get("idle_ticks"));
            if (t == null || t < 1 || t > MAX_IDLE_TICKS) return err(id, "\"session\".\"idle_ticks\" is a whole number from 1 to " + MAX_IDLE_TICKS + ", not " + json.get("idle_ticks"));
            idle = OptionalInt.of(t);
        }
        OptionalDouble distance = OptionalDouble.empty();
        if (json.has("max_distance")) {
            final Double b = number(json.get("max_distance"));
            if (b == null || !(b >= 0 && b <= MAX_SESSION_DISTANCE)) return err(id, "\"session\".\"max_distance\" is a number of blocks from 0 to " + MAX_SESSION_DISTANCE + ", not " + json.get("max_distance"));
            distance = OptionalDouble.of(b);
        }
        return DataResult.success(new SessionDef(idle, distance));
    }

    /** A target file's {@code reveal}: its colour, its style, and what only an outline takes (0.8.0). */
    private static DataResult<Reveal.Look> reveal(final ResourceLocation id, final JsonElement element) {
        if (!element.isJsonObject()) return err(id, "\"reveal\" is an object: { \"colour\": <an ARGB colour>, \"style\"?: tint or outline }");
        final DataResult<JsonObject> settled = Spelling.settle(element.getAsJsonObject(), REVEAL_KEYS);
        if (settled.error().isPresent()) return err(id, "\"reveal\": " + settled.error().get().message());
        final JsonObject rv = settled.getOrThrow();
        for (final String k : rv.keySet()) if (!REVEAL_KEYS.contains(k)) return err(id, "\"reveal\" has no key \"" + k + "\"");
        final Integer colour = argb(rv.get("colour"));
        if (colour == null) return err(id, "\"reveal\".\"colour\" is an ARGB colour: a whole number from 0 to 4294967295 (or written signed)");
        final Reveal.Style style = choice(rv.get("style"), Reveal.Style.TINT);
        if (style == null) return err(id, "\"reveal\".\"style\" is tint or outline, not " + rv.get("style"));
        if (style == Reveal.Style.TINT) {
            for (final String k : List.of("edges", "flat_joins", "width")) if (rv.has(k)) return err(id, "\"reveal\".\"" + k + "\" is for the style outline");
            return DataResult.success(Reveal.Look.tint(colour));
        }
        final Reveal.Edges edges = choice(rv.get("edges"), Reveal.Edges.NEAR);
        if (edges == null) return err(id, "\"reveal\".\"edges\" is near, facing or all, not " + rv.get("edges"));
        final Reveal.Width width = choice(rv.get("width"), Reveal.Width.THIN);
        if (width == null) return err(id, "\"reveal\".\"width\" is thin, medium or thick, not " + rv.get("width"));
        final Boolean flat = rv.has("flat_joins") ? bool(rv.get("flat_joins")) : Boolean.FALSE;
        if (flat == null) return err(id, "\"reveal\".\"flat_joins\" is true or false");
        return DataResult.success(new Reveal.Look(colour, style, edges, flat, width));
    }

    /** An enum's value written in lower case: the default when absent, null when it is none of them. */
    private static <E extends Enum<E>> E choice(final JsonElement e, final E def) {
        if (e == null) return def;
        final String s = string(e);
        for (final E v : def.getDeclaringClass().getEnumConstants()) if (v.name().toLowerCase(Locale.ROOT).equals(s)) return v;
        return null;
    }

    /**
     * A sequence's {@code clock} (0.8.0, docs/data-formats-veins-order.md): {@code from} and {@code through} required
     * steps in order, {@code zero} steps up to {@code through}. It never fails a stint, so it is allowed on ore.
     */
    private static DataResult<ClockDef> clock(final ResourceLocation id, final JsonElement element, final List<StepDef> steps, final Env env) {
        if (!element.isJsonObject()) return err(id, "\"clock\" is { \"from\", \"through\", \"length\", \"zero\" }");
        final JsonObject json = element.getAsJsonObject();
        for (final String k : json.keySet()) if (!CLOCK_KEYS.contains(k)) return err(id, "\"clock\" has no key \"" + k + "\"");
        final List<String> ids = steps.stream().map(StepDef::id).toList();
        final int from = ids.indexOf(string(json.get("from")));
        final int through = ids.indexOf(string(json.get("through")));
        if (from < 0 || through < 0) return err(id, "\"clock\" names the steps it runs \"from\" and \"through\"");
        if (from > through) return err(id, "\"clock\" runs from a step to itself or a later one");
        if (steps.get(from).optional() || steps.get(through).optional()) return err(id, "\"clock\" runs between required steps");
        // the step it runs through waits to be played once it runs out: a deadline of its own would end it unplayed
        if (steps.get(through).length().isPresent()) return err(id, "\"clock\" runs through " + ids.get(through) + ", which has a \"length\" of its own");
        for (int i = from; i <= through; i++) {
            if (steps.get(i).typeId().equals(dev.acemagex.stint.step.LiveSession.ID)) return err(id, "\"clock\" may not cover a live session (" + ids.get(i) + "): its own \"length\" ends it");
        }
        if (!json.has("length")) return err(id, "\"clock\".\"length\" is a quantity of ticks");
        final DataResult<Quantity> length = env.rules().quantity(json.get("length"));
        if (length.error().isPresent()) return err(id, "\"clock\".\"length\": " + length.error().get().message());
        if (!json.has("zero") || !json.get("zero").isJsonArray() || json.getAsJsonArray("zero").isEmpty()) return err(id, "\"clock\".\"zero\" lists the steps whose scores it costs");
        final Set<String> zero = new HashSet<>();
        for (final JsonElement e : json.getAsJsonArray("zero")) {
            final int at = ids.indexOf(string(e));
            if (at < 0 || at > through) return err(id, "\"clock\".\"zero\" names steps up to the one it runs through, not " + e);
            if (!zero.add(ids.get(at))) return err(id, "\"clock\".\"zero\" names " + ids.get(at) + " twice");
        }
        return DataResult.success(new ClockDef(ids.get(from), ids.get(through), length.result().orElseThrow(), zero));
    }

    /** Stint's own steps that take the player's clicks on the target, so a trace open beside one would share them (0.16.0). */
    static final Set<ResourceLocation> CLICKED = Set.of(SET_PROPS, BEAT, RECALL, dev.acemagex.stint.step.CarveStep.ID,
            dev.acemagex.stint.step.TraceStep.ID, dev.acemagex.stint.step.ChiselStep.ID, dev.acemagex.stint.step.HammerStep.ID, dev.acemagex.stint.step.SoundStep.ID,
            dev.acemagex.stint.step.LiveSession.ID, dev.acemagex.stint.link.LinkStep.ID);

    /**
     * 0.16.0: what is wrong with an optional trace, or null. The steps between one required step and the next are open together, that
     * next one too ({@link dev.acemagex.stint.seq.Progress#open}), so none of them may take the same clicks: another trace would even
     * share its scene. Two traces with a required step between them never meet, for the first is skipped as that step resolves.
     * A step's {@code needs} are no proof that two never meet: they are asked as each begins, and what they ask of may change.
     */
    private static String traceProblem(final List<StepDef> steps) {
        int from = 0;
        for (int to = 1; to <= steps.size(); to++) {
            if (to < steps.size() && steps.get(to - 1).optional()) continue;
            final List<StepDef> clicked = steps.subList(from, to).stream().filter(s -> CLICKED.contains(s.typeId())).toList();
            from = to;
            final StepDef line = clicked.stream().filter(s -> s.optional() && s.typeId().equals(dev.acemagex.stint.step.TraceStep.ID)).findFirst().orElse(null);
            final StepDef other = clicked.stream().filter(s -> s != line).findFirst().orElse(null);
            if (line == null || other == null) continue;
            return "steps " + clicked.stream().filter(s -> s == line || s == other).map(StepDef::id).collect(java.util.stream.Collectors.joining(" and "))
                    + " could be open at once and take the same clicks: " + line.id() + ", an optional stint:trace, stays open until the next required step is done, and "
                    + other.id() + " is a " + other.typeId();
        }
        return null;
    }

    public static DataResult<SequenceFile> sequence(final ResourceLocation id, final JsonElement element, final Env env) {
        final String ns = namespaceProblem(id);
        if (ns != null) return err(id, ns);
        if (!element.isJsonObject()) return err(id, "a sequence file is a JSON object");
        final JsonObject json = element.getAsJsonObject();
        final DataResult<Integer> format = SEQUENCE_FORMAT.check(json, id);
        if (format.error().isPresent()) return DataResult.error(() -> format.error().get().message());
        for (final String k : json.keySet()) if (!SEQUENCE_KEYS.contains(k)) return err(id, "a sequence file has no key \"" + k + "\"");
        if (!json.has("steps") || !json.get("steps").isJsonArray()) return err(id, "\"steps\" is a list of 1 to " + MAX_STEPS + " steps");
        final JsonArray arr = json.getAsJsonArray("steps");
        if (arr.isEmpty() || arr.size() > MAX_STEPS) return err(id, "a sequence holds 1 to " + MAX_STEPS + " steps, not " + arr.size());
        final List<StepDef> steps = new ArrayList<>();
        final Set<String> ids = new HashSet<>();
        for (final JsonElement e : arr) {
            final DataResult<StepDef> step = step(id, e, env);
            if (step.error().isPresent()) return DataResult.error(() -> step.error().get().message());
            final StepDef d = step.result().orElseThrow();
            if (!ids.add(d.id())) return err(id, "two steps are named " + d.id());
            steps.add(d);
        }
        if (steps.get(steps.size() - 1).optional()) return err(id, "the last step must be required (a sequence ends on a required step)");
        for (int i = 1; i < steps.size(); i++) {
            if (steps.get(i).typeId().equals(MARK)) return err(id, "stint:mark is only the first step (the click that began the stint)");
        }
        if (steps.get(0).typeId().equals(MARK) && steps.get(0).optional()) return err(id, "stint:mark is required");
        // 0.2.0: a set_props step names how many props: its input's count or its own count
        for (final StepDef d : steps) {
            if (d.typeId().equals(SET_PROPS) && d.input().isEmpty() && d.settings() instanceof dev.acemagex.stint.step.SetProps.Settings sp && sp.count().isEmpty()) {
                return err(id, "step " + d.id() + ": a stint:set_props step names an input or a count");
            }
            // 0.3.0: a minimum count above what Stint draws at begin would set props nothing was drawn for: draw each, or no input
            if (d.typeId().equals(SET_PROPS) && d.input().isPresent() && d.settings() instanceof dev.acemagex.stint.step.SetProps.Settings sp2
                    && sp2.minCount() > 0 && !sp2.drawEach()) {
                return err(id, "step " + d.id() + ": a stint:set_props step with an input draws it at begin; \"min_count\" needs \"draw\": \"each\"");
            }
            // 0.3.0: drawing one at a time needs something to draw, or the step could never begin
            if (d.typeId().equals(SET_PROPS) && d.input().isEmpty() && d.settings() instanceof dev.acemagex.stint.step.SetProps.Settings sp3 && sp3.drawEach()) {
                return err(id, "step " + d.id() + ": a stint:set_props step with \"draw\": \"each\" names an input to draw");
            }
        }
        // 0.2.0: a set_props step is required (two open at once, as optional steps may be, would share one scene and its picks)
        for (final StepDef d : steps) if (d.typeId().equals(SET_PROPS) && d.optional()) return err(id, "step " + d.id() + ": a stint:set_props step is required, never optional");
        // and a beat: two open at once would share the session's one run (Heddle holds one run per owner)
        for (final StepDef d : steps) if (d.typeId().equals(BEAT) && d.optional()) return err(id, "step " + d.id() + ": a stint:beat step is required, never optional");
        // 0.3.0: and a recall: two open at once would share one scene and its picks
        for (final StepDef d : steps) if (d.typeId().equals(RECALL) && d.optional()) return err(id, "step " + d.id() + ": a stint:recall step is required, never optional");
        // 0.7.0: and a carve, 0.11.0 a chisel: two open at once would share one scene and its picks
        for (final StepDef d : steps) {
            if ((d.typeId().equals(dev.acemagex.stint.step.CarveStep.ID) || d.typeId().equals(dev.acemagex.stint.step.ChiselStep.ID)) && d.optional()) {
                return err(id, "step " + d.id() + ": a " + d.typeId() + " step is required, never optional");
            }
        }
        final String live = liveProblem(steps);
        if (live != null) return err(id, live);
        final String shared = traceProblem(steps);
        if (shared != null) return err(id, shared);
        // 0.8.0: a hammer too, and "ended_by" names the next required step (an act on it ends this one), between required steps
        for (int i = 0; i < steps.size(); i++) {
            final StepDef d = steps.get(i);
            if (d.typeId().equals(dev.acemagex.stint.step.HammerStep.ID) && d.optional()) return err(id, "step " + d.id() + ": a stint:hammer step is required, never optional");
            // 0.18.0: and a sound step, whose clicks are on the same faces
            if (d.typeId().equals(dev.acemagex.stint.step.SoundStep.ID) && d.optional()) return err(id, "step " + d.id() + ": a stint:sound step is required, never optional");
            // 0.29.0: and a link, whose board shows one path at a time
            if (d.typeId().equals(dev.acemagex.stint.link.LinkStep.ID) && d.optional()) return err(id, "step " + d.id() + ": a stint:link step is required, never optional");
            if (d.endedBy().isEmpty()) continue;
            int next = i + 1;
            while (next < steps.size() && steps.get(next).optional()) next++;
            if (d.optional() || next >= steps.size() || !steps.get(next).id().equals(d.endedBy().get())) {
                return err(id, "step " + d.id() + ": \"ended_by\" names the next required step, and only a required step has one, not " + d.endedBy().get());
            }
            if (d.typeId().equals(dev.acemagex.stint.step.LiveSession.ID)) return err(id, "step " + d.id() + ": a live session ends by its own rules, never by a later step");
            // 0.9.0: nor does one end the step before it: a live step not begun names its client no mechanic to code an act by
            if (steps.get(next).typeId().equals(dev.acemagex.stint.step.LiveSession.ID)) {
                return err(id, "step " + d.id() + ": \"ended_by\" names " + d.endedBy().get() + ", a live session, which takes acts only once it has begun");
            }
        }
        // 0.2.0: a beat's "along" and a drive's "props" name an earlier stint:set_props step; 0.23.0: a hammer's may be another mod's
        for (int i = 0; i < steps.size(); i++) {
            final Optional<String> named = propsStepNamed(steps.get(i));
            if (named.isEmpty()) continue;
            final boolean others = steps.get(i).typeId().equals(dev.acemagex.stint.step.HammerStep.ID);
            boolean found = false;
            for (int j = 0; j < i; j++) if (steps.get(j).id().equals(named.get()) && (steps.get(j).typeId().equals(SET_PROPS) || others && !ownType(steps.get(j).typeId()))) found = true;
            if (!found) return err(id, "step " + steps.get(i).id() + " names " + named.get() + ", which is not a stint:set_props step before it" + (others ? ", nor another mod's step" : ""));
        }
        boolean harvest = true;
        if (json.has("harvest")) {
            final Boolean h = bool(json.get("harvest"));
            if (h == null) return err(id, "\"harvest\" is true or false");
            harvest = h;
        }
        final List<YieldDef> yields = new ArrayList<>();
        if (json.has("yield")) {
            final DataResult<List<YieldDef>> y = yields(id, json.get("yield"), ids, env, "yield");
            if (y.error().isPresent()) return DataResult.error(() -> y.error().get().message());
            yields.addAll(y.result().orElseThrow());
        }
        Optional<ResourceLocation> handOff = Optional.empty();
        if (json.has("hand_off")) {
            final ResourceLocation h = location(json.get("hand_off"));
            if (h == null) return err(id, "\"hand_off\" names a target file (an ID)");
            handOff = Optional.of(h);
        }
        Optional<RemainsDef> remains = Optional.empty();
        if (json.has("remains")) {
            final DataResult<RemainsDef> r = remains(id, json.get("remains"), ids, env);
            if (r.error().isPresent()) return DataResult.error(() -> r.error().get().message());
            remains = r.result();
        }
        Optional<ClockDef> clock = Optional.empty();
        if (json.has("clock")) {
            final DataResult<ClockDef> c = clock(id, json.get("clock"), steps, env);
            if (c.error().isPresent()) return DataResult.error(() -> c.error().get().message());
            clock = c.result();
        }
        Optional<FinishDef> finish = Optional.empty();
        if (json.has("finish")) {
            if (!harvest) return err(id, "\"finish\" is how the harvest goes, and this sequence has none (\"harvest\" false)");
            if (handOff.isPresent()) return err(id, "\"finish\" and \"hand_off\" do not go together: a finish takes the target block by block");
            final DataResult<FinishDef> f = finish(id, json.get("finish"), steps);
            if (f.error().isPresent()) return DataResult.error(() -> f.error().get().message());
            finish = f.result();
        }
        final List<ResultDef> results = new ArrayList<>();
        if (json.has("results")) {
            // a finish pays block by block, with no one moment to give a result at
            if (finish.isPresent()) return err(id, "\"results\" and \"finish\" do not go together: a finish takes the target block by block");
            final DataResult<List<ResultDef>> r = results(id, json.get("results"), env);
            if (r.error().isPresent()) return DataResult.error(() -> r.error().get().message());
            results.addAll(r.result().orElseThrow());
        }
        // 0.29.0: each visit to a sheet is a stint that completes, so whatever one pays would be paid at every visit
        if ((harvest || !yields.isEmpty() || !results.isEmpty()) && steps.stream().anyMatch(d -> d.typeId().equals(dev.acemagex.stint.link.LinkStep.ID))) {
            return err(id, "a sequence with a stint:link step has \"harvest\" false, and neither \"yield\" nor \"results\": every visit to the sheet completes it");
        }
        // 0.14.0: rules read inputs and results by one set of names
        final Set<String> names = new HashSet<>();
        for (final StepDef d : steps) for (final InputDef in : d.inputs()) if (in.name().isPresent() && !names.add(in.name().get())) return err(id, "two inputs are named " + in.name().get());
        for (final ResultDef r : results) if (r.name().isPresent() && !names.add(r.name().get())) return err(id, "a result has the name of another result or of an input: " + r.name().get());
        return DataResult.success(new SequenceFile(id, steps, harvest, yields, handOff, remains, clock, finish, results));
    }

    /** 0.14.0: {@code results}, what a completed stint gives. An item that is not there is refused here: found out at the end, it would cost the player their inputs. */
    private static DataResult<List<ResultDef>> results(final ResourceLocation id, final JsonElement element, final Env env) {
        if (!element.isJsonArray() || element.getAsJsonArray().isEmpty() || element.getAsJsonArray().size() > MAX_RESULTS) {
            return err(id, "\"results\" is a list of 1 to " + MAX_RESULTS + " stacks: { \"id\", \"count\"?, \"name\"? }");
        }
        final List<ResultDef> out = new ArrayList<>();
        for (final JsonElement e : element.getAsJsonArray()) {
            if (!e.isJsonObject()) return err(id, "a result is { \"id\", \"count\"?, \"name\"? }");
            final DataResult<JsonObject> settled = Spelling.settle(e.getAsJsonObject(), RESULT_KEYS);
            if (settled.error().isPresent()) return err(id, "a result: " + settled.error().get().message());
            final JsonObject s = settled.getOrThrow();
            for (final String k : s.keySet()) if (!RESULT_KEYS.contains(k)) return err(id, "a result has no key \"" + k + "\"");
            final ResourceLocation item = location(s.get("id"));
            if (item == null || !env.items().test(item)) return err(id, "a result's \"id\" names an item, and there is no item " + s.get("id"));
            final Integer count = s.has("count") ? whole(s.get("count")) : Integer.valueOf(1);
            if (count == null || count < 1 || count > 64) return err(id, "a result's \"count\" is a whole number from 1 to 64, not " + s.get("count"));
            final DataResult<Optional<String>> name = name(s);
            if (name.error().isPresent()) return err(id, "a result's " + name.error().get().message());
            out.add(new ResultDef(item, count, name.result().orElseThrow()));
        }
        return DataResult.success(out);
    }

    /** An input's or a result's {@code name}: what a rule's {@code "subject"} says, so Heddle's own form of one. */
    private static DataResult<Optional<String>> name(final JsonObject json) {
        if (!json.has("name")) return DataResult.success(Optional.empty());
        final String s = string(json.get("name"));
        if (s == null || !Subject.isValidName(s)) return DataResult.error(() -> "\"name\" is 1 to 64 lower-case letters, digits and underscores, not " + json.get("name"));
        // 0.19.0
        if (s.equals(Workpieces.PLACED_FROM)) return DataResult.error(() -> "\"name\" is not \"" + s + "\": rules read what a workpiece was placed from by that");
        return DataResult.success(Optional.of(s));
    }

    /** A finish's light runs at most this many ticks, and so does its pop. */
    public static final int MAX_FINISH_TICKS = 200;
    /** The light's colour when none is named: a warm, near-white gold. */
    private static final int LIGHT_COLOUR = 0xFFFFE082;

    /** 0.11.0: {@code finish}, how the harvest goes (docs/data-formats-veins-order.md). */
    private static DataResult<FinishDef> finish(final ResourceLocation id, final JsonElement element, final List<StepDef> steps) {
        if (!element.isJsonObject()) return err(id, "\"finish\" is an object: { \"along\", \"light_ticks\"?, \"pop_ticks\"?, \"light_colour\"?, \"pop_sound\"?, \"effect\"? }");
        final DataResult<JsonObject> settled = Spelling.settle(element.getAsJsonObject(), FINISH_KEYS);
        if (settled.error().isPresent()) return err(id, "\"finish\": " + settled.error().get().message());
        final JsonObject json = settled.getOrThrow();
        for (final String k : json.keySet()) if (!FINISH_KEYS.contains(k)) return err(id, "\"finish\" has no key \"" + k + "\"");
        final String along = string(json.get("along"));
        // only these two keep a line in their state; one that may be skipped may never have had it (0.16.0)
        final boolean line = steps.stream().anyMatch(d -> d.id().equals(along) && !d.optional()
                && (d.typeId().equals(dev.acemagex.stint.step.ChiselStep.ID) || d.typeId().equals(dev.acemagex.stint.step.TraceStep.ID)));
        if (!line) return err(id, "\"finish\".\"along\" names a required stint:chisel or stint:trace step of this sequence, not " + json.get("along"));
        final int[] ticks = {40, 40};
        final String[] keys = {"light_ticks", "pop_ticks"};
        for (int i = 0; i < keys.length; i++) {
            if (!json.has(keys[i])) continue;
            final Double t = number(json.get(keys[i]));
            if (t == null || t != Math.rint(t) || t < i || t > MAX_FINISH_TICKS) {
                return err(id, "\"finish\".\"" + keys[i] + "\" is a whole number from " + i + " to " + MAX_FINISH_TICKS + ", not " + json.get(keys[i]));
            }
            ticks[i] = t.intValue();
        }
        final Integer colour = json.has("light_colour") ? argb(json.get("light_colour")) : Integer.valueOf(LIGHT_COLOUR);
        if (colour == null) return err(id, "\"finish\".\"light_colour\" is an ARGB colour: a whole number from 0 to 4294967295 (or written signed)");
        for (final String k : List.of("pop_sound", "effect")) {
            if (json.has(k) && location(json.get(k)) == null) return err(id, "\"finish\".\"" + k + "\" is an ID, not " + json.get(k));
        }
        return DataResult.success(new FinishDef(along, ticks[0], ticks[1], colour,
                Optional.ofNullable(json.has("pop_sound") ? location(json.get("pop_sound")) : null), Optional.ofNullable(json.has("effect") ? location(json.get("effect")) : null)));
    }

    /** 0.9.0: why a sequence's live session cannot be played, or null: one at most, required, last, with a length, and first (or after the mark) when its mechanic takes begin arguments. */
    private static String liveProblem(final List<StepDef> steps) {
        for (int i = 0; i < steps.size(); i++) {
            final StepDef d = steps.get(i);
            if (!d.typeId().equals(StintData.LIVE_SESSION)) continue;
            if (d.optional()) return "step " + d.id() + ": a stint:live_session step is required, never optional";
            if (i != steps.size() - 1) return "step " + d.id() + ": a stint:live_session step is the sequence's last";
            if (d.length().isEmpty()) return "step " + d.id() + ": a stint:live_session step has a \"length\" in ticks (its mechanic may set another as it begins)";
            final boolean first = i == 0 || i == 1 && steps.get(0).typeId().equals(MARK);
            if (!first && d.settings() instanceof dev.acemagex.stint.step.LiveSession.Settings s && s.mechanic().beginArgs() != Void.class) {
                return "step " + d.id() + ": the mechanic " + s.mechanicId() + " takes arguments as its stint begins, so its step comes first, or straight after stint:mark";
            }
        }
        return null;
    }

    /** Stacks a failed stint leaves at most (0.7.0). */
    public static final int MAX_REMAINS = 8;
    private static final Set<String> REMAINS_KEYS = Set.of("items", "run", "consume");
    private static final Set<String> REMAINS_ITEM_KEYS = Set.of("id", "count");

    /** A list of yield entries ({@code yield}, and since 0.7.0 {@code remains.run}): each an outcome with an optional score. */
    private static DataResult<List<YieldDef>> yields(final ResourceLocation id, final JsonElement element, final Set<String> ids, final Env env, final String what) {
        if (!element.isJsonArray()) return err(id, "\"" + what + "\" is a list of { \"score\"?, \"run\" }");
        final List<YieldDef> out = new ArrayList<>();
        for (final JsonElement e : element.getAsJsonArray()) {
            if (!e.isJsonObject()) return err(id, "a " + what + " entry is an object");
            final JsonObject y = e.getAsJsonObject();
            for (final String k : y.keySet()) if (!YIELD_KEYS.contains(k)) return err(id, "a " + what + " entry has no key \"" + k + "\"");
            if (!y.has("run")) return err(id, "a " + what + " entry names an outcome to \"run\"");
            final DataResult<Outcome> run = env.rules().outcome(y.get("run"));
            if (run.error().isPresent()) return err(id, what + ": " + run.error().get().message());
            final Map<String, Double> score = new LinkedHashMap<>();
            if (y.has("score")) {
                if (!y.get("score").isJsonObject()) return err(id, "a " + what + "'s \"score\" maps step IDs to weights");
                for (final Map.Entry<String, JsonElement> w : y.getAsJsonObject("score").entrySet()) {
                    if (!ids.contains(w.getKey())) return err(id, "a " + what + "'s \"score\" names no step of this sequence: " + w.getKey());
                    final Double weight = number(w.getValue());
                    if (weight == null || weight <= 0 || !Double.isFinite(weight)) return err(id, "a " + what + "'s weight is a number above 0, not " + w.getValue());
                    score.put(w.getKey(), weight);
                }
            }
            out.add(new YieldDef(score, run.result().orElseThrow()));
        }
        return DataResult.success(out);
    }

    /** 0.7.0: {@code remains}, what a stint that ends failed leaves (docs/data-formats-carving-and-patterns.md). */
    private static DataResult<RemainsDef> remains(final ResourceLocation id, final JsonElement element, final Set<String> ids, final Env env) {
        if (!element.isJsonObject()) return err(id, "\"remains\" is an object: { \"items\"?, \"run\"?, \"consume\"? }");
        final JsonObject json = element.getAsJsonObject();
        for (final String k : json.keySet()) if (!REMAINS_KEYS.contains(k)) return err(id, "\"remains\" has no key \"" + k + "\"");
        final List<RemainsItem> items = new ArrayList<>();
        if (json.has("items")) {
            if (!json.get("items").isJsonArray()) return err(id, "\"remains.items\" is a list of { \"id\", \"count\" }");
            final JsonArray arr = json.getAsJsonArray("items");
            if (arr.size() > MAX_REMAINS) return err(id, "\"remains.items\" holds at most " + MAX_REMAINS + " stacks, not " + arr.size());
            for (final JsonElement e : arr) {
                if (!e.isJsonObject()) return err(id, "a remains stack is { \"id\", \"count\" }");
                final JsonObject s = e.getAsJsonObject();
                for (final String k : s.keySet()) if (!REMAINS_ITEM_KEYS.contains(k)) return err(id, "a remains stack has no key \"" + k + "\"");
                final ResourceLocation item = location(s.get("id"));
                if (item == null) return err(id, "a remains stack's \"id\" names an item");
                int count = 1;
                if (s.has("count")) {
                    final Double c = number(s.get("count"));
                    if (c == null || c != Math.rint(c) || c < 1 || c > 64) return err(id, "a remains stack's \"count\" is a whole number from 1 to 64, not " + s.get("count"));
                    count = c.intValue();
                }
                items.add(new RemainsItem(item, count));
            }
        }
        final List<YieldDef> run = new ArrayList<>();
        if (json.has("run")) {
            final DataResult<List<YieldDef>> y = yields(id, json.get("run"), ids, env, "remains.run");
            if (y.error().isPresent()) return DataResult.error(() -> y.error().get().message());
            run.addAll(y.result().orElseThrow());
        }
        boolean consume = false;
        if (json.has("consume")) {
            final Boolean b = bool(json.get("consume"));
            if (b == null) return err(id, "\"remains.consume\" is true or false");
            consume = b;
        }
        return DataResult.success(new RemainsDef(items, run, consume));
    }

    private static DataResult<StepDef> step(final ResourceLocation file, final JsonElement element, final Env env) {
        if (!element.isJsonObject()) return err(file, "a step is an object");
        final JsonObject json = element.getAsJsonObject();
        final String id = string(json.get("id"));
        if (id == null || !STEP_ID.matcher(id).matches()) return err(file, "a step's \"id\" is 1 to 32 lower-case letters, digits and underscores, not " + json.get("id"));
        final ResourceLocation typeId = location(json.get("type"));
        if (typeId == null) return err(file, "step " + id + ": \"type\" names a step type (an ID)");
        if (typeId.toString().length() > MAX_ID) return err(file, "step " + id + ": a step type's ID is at most " + MAX_ID + " characters (it travels in every summary)");
        final Optional<StepType<?, ?, ?>> type = env.types().apply(typeId);
        if (type.isEmpty()) return err(file, "step " + id + ": no step type " + typeId + " is registered (is the mod that adds it installed?)");
        boolean optional = false;
        if (json.has("optional")) {
            final Boolean o = bool(json.get("optional"));
            if (o == null) return err(file, "step " + id + ": \"optional\" is true or false");
            optional = o;
        }
        for (final String k : json.keySet()) {
            if (!STEP_KEYS.contains(k)) return err(file, "step " + id + ": a step has no key \"" + k + "\" (a step type's own settings go under \"settings\")");
        }
        Optional<Quantity> length = Optional.empty();
        if (json.has("length")) {
            final DataResult<Quantity> l = env.rules().quantity(json.get("length"));
            if (l.error().isPresent()) return err(file, "step " + id + ": \"length\" is a quantity of ticks (worked out when the step opens, at least 1): " + l.error().get().message());
            length = l.result();
        }
        OnFail onFail = OnFail.COUNT_AS_MISSED;
        if (json.has("on_fail")) {
            final String s = string(json.get("on_fail"));
            onFail = null;
            for (final OnFail f : OnFail.values()) if (f.key().equals(s)) onFail = f;
            if (onFail == null) return err(file, "step " + id + ": \"on_fail\" is count_as_missed, end_with_score or fail_stint, not " + json.get("on_fail"));
        }
        if (!type.get().offers().contains(onFail)) {
            final OnFail f = onFail;
            return err(file, "step " + id + ": " + typeId + " does not offer on_fail " + f.key() + " (it offers " + type.get().offers().stream().map(OnFail::key).toList() + ")");
        }
        Optional<Condition> needs = Optional.empty();
        if (json.has("needs")) {
            final DataResult<Condition> c = env.rules().condition(json.get("needs"));
            if (c.error().isPresent()) return err(file, "step " + id + ": needs: " + c.error().get().message());
            needs = c.result();
        }
        final HandRule hand = needs.isEmpty() ? HandRule.NONE : HandRule.of(json.get("needs"), env.rules());
        final List<InputDef> inputs = new ArrayList<>();
        if (json.has("input")) {
            // 0.14.0: one input, or a list of them
            final JsonElement given = json.get("input");
            if (given.isJsonArray() && (given.getAsJsonArray().isEmpty() || given.getAsJsonArray().size() > MAX_INPUTS)) return err(file, "step " + id + ": a list of inputs holds 1 to " + MAX_INPUTS);
            for (final JsonElement e : given.isJsonArray() ? given.getAsJsonArray().asList() : List.of(given)) {
                final DataResult<InputDef> in = input(file, id, e, env.rules());
                if (in.error().isPresent()) return DataResult.error(() -> in.error().get().message());
                inputs.add(in.result().orElseThrow());
            }
        }
        Optional<String> endedBy = Optional.empty();
        if (json.has("ended_by")) {
            final String s = string(json.get("ended_by"));
            if (s == null || !STEP_ID.matcher(s).matches()) return err(file, "step " + id + ": \"ended_by\" names a later step, not " + json.get("ended_by"));
            endedBy = Optional.of(s);
        }
        // 0.22.0: a step's own words for failing its stint
        Optional<String> failText = Optional.empty();
        if (json.has("fail_text")) {
            final String s = string(json.get("fail_text"));
            if (s == null || s.isBlank() || s.codePointCount(0, s.length()) > MAX_FAIL_TEXT) return err(file, "step " + id + ": \"fail_text\" is a translation key or plain text of 1 to " + MAX_FAIL_TEXT + " characters");
            if (onFail != OnFail.FAIL_STINT) return err(file, "step " + id + ": \"fail_text\" is read when the step fails its stint, and its \"on_fail\" is " + onFail.key() + ", not fail_stint");
            failText = Optional.of(s);
        }
        if (json.has("settings") && !json.get("settings").isJsonObject()) return err(file, "step " + id + ": \"settings\" is an object");
        final JsonObject own = json.has("settings") ? json.getAsJsonObject("settings").deepCopy() : new JsonObject();
        final DataResult<?> settings;
        try {
            settings = type.get().settings(new StepSettings(own, env.rules(), file, id));
        } catch (final RuntimeException ex) {
            return err(file, "step " + id + ": " + typeId + " failed reading its settings: " + ex);
        }
        if (settings.error().isPresent()) return err(file, "step " + id + ": " + settings.error().get().message());
        final StepDef d = new StepDef(id, typeId, type.get(), settings.result().orElseThrow(), optional, length, onFail, needs, hand, inputs, endedBy, failText);
        // set_props counts its props by its input, and a step that draws for itself draws one thing
        if (inputs.size() > 1 && (typeId.equals(SET_PROPS) || drawsItself(d))) return err(file, "step " + id + ": a " + typeId + " step takes one input, not " + inputs.size());
        return DataResult.success(d);
    }

    /** 0.3.0: whether a step draws its own inputs, by its settings ({@code StepType.drawsInputsItself(S)}). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean drawsItself(final StepDef d) {
        return ((StepType) d.type()).drawsInputsItself(d.settings());
    }

    private static DataResult<InputDef> input(final ResourceLocation file, final String step, final JsonElement element, final RuleReader rules) {
        if (!element.isJsonObject()) return err(file, "step " + step + ": \"input\" is { \"item\", \"count\", \"returns\"?, \"name\"? }, or a list of them");
        final JsonObject json = element.getAsJsonObject();
        for (final String k : json.keySet()) if (!INPUT_KEYS.contains(k)) return err(file, "step " + step + ": \"input\" has no key \"" + k + "\"");
        final String item = string(json.get("item"));
        if (item == null) return err(file, "step " + step + ": an input's \"item\" is an item ID or #tag");
        final boolean tag = item.startsWith("#");
        final ResourceLocation rl = ResourceLocation.tryParse(tag ? item.substring(1) : item);
        if (rl == null) return err(file, "step " + step + ": not an ID: " + item);
        if (!json.has("count")) return err(file, "step " + step + ": an input names its \"count\" (a quantity)");
        final DataResult<Quantity> count = rules.quantity(json.get("count"));
        if (count.error().isPresent()) return err(file, "step " + step + ": input count: " + count.error().get().message());
        InputReturn returns = InputReturn.NEVER;
        if (json.has("returns")) {
            final String r = string(json.get("returns"));
            if ("on_complete".equals(r)) returns = InputReturn.ON_COMPLETE;
            else if (!"never".equals(r)) return err(file, "step " + step + ": an input's \"returns\" is never or on_complete");
        }
        final DataResult<Optional<String>> name = name(json);
        if (name.error().isPresent()) return err(file, "step " + step + ": an input's " + name.error().get().message());
        return DataResult.success(tag ? InputDef.ofTag(rl, count.result().orElseThrow(), returns, name.result().orElseThrow())
                : new InputDef(Optional.of(rl), Optional.empty(), count.result().orElseThrow(), returns, name.result().orElseThrow()));
    }

    /** Stint's hard ceiling on a blob's {@code max_size}: the summary's member list ({@code Summary.MAX_MEMBERS}). */
    public static final int MAX_BLOB = dev.acemagex.stint.net.Summary.MAX_MEMBERS;

    /** Heddle's cap on one watch ({@code ZoneWatches.MAX_VOLUME}, 64 x 16 x 64). */
    public static final int WATCH_VOLUME = dev.acemagex.heddle.api.ZoneWatches.MAX_VOLUME;

    /** {@code heddle:zone}'s {@code max_size} as Heddle reads it ([x, y, z], each 1 to 64, default [16, 8, 16]); Heddle has refused anything else by now. */
    static int[] zoneMaxSize(final JsonElement e) {
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() != 3) return new int[] {16, 8, 16};
        final int[] out = new int[3];
        for (int i = 0; i < 3; i++) {
            final Integer v = whole(e.getAsJsonArray().get(i));
            out[i] = v == null ? 64 : v;
        }
        return out;
    }

    static <T> DataResult<T> err(final ResourceLocation file, final String why) {
        return DataResult.error(() -> file + ": " + why);
    }

    static String string(final JsonElement e) {
        return e instanceof JsonPrimitive p && p.isString() ? p.getAsString() : null;
    }

    static ResourceLocation location(final JsonElement e) {
        final String s = string(e);
        if (s == null || s.isEmpty() || !s.toLowerCase(Locale.ROOT).equals(s)) return null;
        final ResourceLocation rl = ResourceLocation.tryParse(s);
        return rl == null || rl.getPath().isEmpty() ? null : rl;
    }

    static Boolean bool(final JsonElement e) {
        return e instanceof JsonPrimitive p && p.isBoolean() ? p.getAsBoolean() : null;
    }

    static Double number(final JsonElement e) {
        return e instanceof JsonPrimitive p && p.isNumber() ? p.getAsDouble() : null;
    }

    static Integer whole(final JsonElement e) {
        final Double d = number(e);
        if (d == null || d != Math.rint(d) || d > Integer.MAX_VALUE || d < Integer.MIN_VALUE) return null;
        return d.intValue();
    }

    /** An ARGB colour, written unsigned (0 to 4294967295) or signed, as the recall step's colours; null if not one. */
    static Integer argb(final JsonElement e) {
        final Double d = number(e);
        if (d == null || d != Math.rint(d) || d > 4294967295.0 || d < Integer.MIN_VALUE) return null;
        return (int) (long) (double) d;
    }
}
