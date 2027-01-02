package dev.acemagex.effluvia.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.effluvia.data.Definitions.Bleach;
import dev.acemagex.effluvia.data.Definitions.Detector;
import dev.acemagex.effluvia.data.Definitions.Emission;
import dev.acemagex.effluvia.data.Definitions.Intake;
import dev.acemagex.effluvia.data.Definitions.Mask;
import dev.acemagex.effluvia.data.Definitions.Sensor;
import dev.acemagex.effluvia.data.GameNames.Cloud;
import dev.acemagex.effluvia.data.GameNames.Kind;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.Gas;
import dev.acemagex.heddle.api.DataFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * Turns data files into {@link Definitions}. A file with any fault is left out whole, and all its faults are told, so a
 * mistyped number never becomes a rule that quietly does something else.
 */
public final class DefinitionReader {

    public static final List<String> KINDS = List.of("gas", "reaction", "intake", "sensor", "mask", "detector", "bleach", "emission");
    static final List<String> FACES = List.of("up", "down", "north", "east", "south", "west");
    static final int BLEACH_REACH = 4;
    static final int SENSOR_EVERY_MIN = 20;
    private static final int RIG_CELLS = 4;
    private static final int MANY = 1_000_000;
    private static final int HEIGHT = 4096;
    private static final int LAYERS = CellAccess.MAX_LAYERS;
    private static final Map<String, DataFormat> FORMATS = new HashMap<>();

    static {
        KINDS.forEach(k -> FORMATS.put(k, DataFormat.builder(ResourceLocation.fromNamespaceAndPath("effluvia", k), 1).build()));
    }

    /**
     * What a reload gave.
     *
     * @param refused  the files left out, each "kind id" with its faults
     * @param warnings what works but may not be meant
     */
    public record Loaded(Definitions definitions, Map<String, List<String>> refused, List<String> warnings) {
    }

    private interface Parser<T> {
        T parse(String id, JsonView view);
    }

    private final GameNames game;
    private final Map<String, List<String>> refused = new LinkedHashMap<>();
    private final List<String> warnings = new ArrayList<>();
    private final Map<String, GasFile> gases = new TreeMap<>();
    /** Kind, key and name to the file that has the name for itself. */
    private final Map<String, String> taken = new HashMap<>();
    /** Gases whose cloud block is not one of ours. */
    private final List<String> foreign = new ArrayList<>();
    /** The file being read. */
    private Set<String> faults = new LinkedHashSet<>();
    /** The names it wants for itself, taken once it proves good. */
    private final Map<String, String> wanted = new HashMap<>();

    private DefinitionReader(final GameNames game) {
        this.game = game;
    }

    /**
     * @param files  by kind, then by id
     * @param broken files that could not be read at all: "kind id" to what is wrong
     */
    public static Loaded read(final Map<String, ? extends Map<String, JsonElement>> files, final Map<String, String> broken, final GameNames game) {
        final DefinitionReader r = new DefinitionReader(game);
        broken.forEach((file, why) -> r.refused.put(file, List.of(why)));
        return r.all(files);
    }

    private Loaded all(final Map<String, ? extends Map<String, JsonElement>> files) {
        for (final GasFile g : each(files, "gas", this::gas)) {
            gases.put(g.id(), g);
        }
        if (!foreign.isEmpty()) {
            warnings.add("the cloud blocks of these gases are not Effluvia's, so it leaves them alone: " + String.join(", ", foreign));
        }
        final List<Reaction> reactions = each(files, "reaction", this::reaction);
        final List<Intake> intakes = each(files, "intake", this::intake);
        final List<Sensor> sensors = each(files, "sensor", this::sensor);
        final List<Mask> masks = each(files, "mask", (id, v) -> new Mask(id, own(v, "item", known(v, "item", Kind.ITEM), "mask " + id), gasSet(v)));
        final List<Detector> detectors = each(files, "detector", this::detector);
        final List<Bleach> bleaches = each(files, "bleach", this::bleach);
        final List<Emission> emissions = each(files, "emission", this::emission);
        final Definitions d = new Definitions(List.copyOf(gases.values()), reactions, intakes, sensors, masks, detectors, bleaches, emissions);
        sameOrder("reaction", d.reactions().stream().map(r -> Map.entry(r.id(), r.order())).toList());
        sameOrder("bleach", d.bleaches().stream().map(b -> Map.entry(b.id(), b.order())).toList());
        return new Loaded(d, refused, warnings);
    }

    private void sameOrder(final String kind, final List<Map.Entry<String, Integer>> sorted) {
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i).getValue().equals(sorted.get(i - 1).getValue())) {
                warnings.add(kind + " " + sorted.get(i - 1).getKey() + " and " + sorted.get(i).getKey() + " have the same order, "
                        + sorted.get(i).getValue() + ": their names decide which is tried first");
            }
        }
    }

    private <T> List<T> each(final Map<String, ? extends Map<String, JsonElement>> files, final String kind, final Parser<T> parser) {
        final List<T> out = new ArrayList<>();
        final Map<String, JsonElement> of = files.get(kind);
        if (of == null) {
            return out;
        }
        for (final Map.Entry<String, JsonElement> e : new TreeMap<>(of).entrySet()) {
            faults = new LinkedHashSet<>();
            wanted.clear();
            T one = null;
            if (!e.getValue().isJsonObject()) {
                faults.add("is no JSON object");
            } else {
                final JsonObject json = e.getValue().getAsJsonObject();
                final JsonView v = new JsonView(json, "", faults);
                v.has(DataFormat.KEY);
                FORMATS.get(kind).check(json, ResourceLocation.parse(e.getKey())).error().ifPresent(x -> faults.add(x.message()));
                if (faults.isEmpty()) {
                    one = parser.parse(e.getKey(), v);
                    v.done();
                }
            }
            if (faults.isEmpty()) {
                out.add(one);
                taken.putAll(wanted);
            } else {
                refused.put(kind + " " + e.getKey(), List.copyOf(faults));
            }
        }
        return out;
    }

    // --- The kinds ---

    private GasFile gas(final String id, final JsonView v) {
        final String cloud = own(v, "cloud", v.id("cloud"), "gas " + id);
        final String fluid = own(v, "fluid", known(v, "fluid", Kind.FLUID), "gas " + id);
        final int before = faults.size();
        final int density = v.whole("density", -MANY, MANY);
        final boolean told = faults.size() == before;
        if (density == 0) {
            v.fault("density", "must not be 0: below it a gas rises, above it a gas sinks");
        }
        final boolean rising = density < 0;
        final Cloud is = cloud.isEmpty() ? Cloud.FOREIGN : game.cloud(cloud);
        if (is == Cloud.NONE) {
            v.fault("cloud", "there is no block " + cloud + " with layers from 1 to " + LAYERS);
        } else if (told && is != Cloud.FOREIGN && rising != (is == Cloud.RISING)) {
            v.fault("density", "makes the gas " + (rising ? "rise" : "sink") + ", but its cloud block hangs the other way");
        }
        final double drift = v.has("drift") ? v.number("drift", 0, 1) : rising ? Gas.DRIFT_RISING : Gas.DRIFT_SINKING;
        if (told && !rising) {
            for (final String k : List.of("ceiling", "ceilings")) {
                if (v.has(k)) {
                    v.fault(k, "is for a gas that rises");
                }
            }
        }
        final int ceiling = !v.has("ceiling") ? Gas.NO_CEILING : v.isText("ceiling", "top") ? Gas.WORLD_TOP : v.whole("ceiling", -HEIGHT, HEIGHT);
        final Map<String, Integer> ceilings = v.has("ceilings") ? v.heights("ceilings", -HEIGHT, HEIGHT) : null;
        final Settles settles = v.has("settles") ? v.object("settles", s -> new Settles(standing(s, "into"), s.whole("after", 1, MANY, 20))) : null;
        final Gas motion = new Gas(id, rising, density, v.whole("interval", 1, 1000), drift, ceiling, ceilings == null ? Map.of() : ceilings,
                settles == null ? 0 : settles.after);
        final List<GasFile.Effect> effects = v.has("effects") ? v.objects("effects", this::effect) : List.of();
        if (is == Cloud.FOREIGN && faults.isEmpty()) {
            foreign.add(id);
        }
        return new GasFile(id, cloud, fluid, motion, settles == null ? null : settles.into, effects);
    }

    private record Settles(String into, int after) {
    }

    private GasFile.Effect effect(final JsonView v) {
        if (one(v, "effect", "damage").equals("damage")) {
            return new GasFile.Damage(known(v, "damage", Kind.DAMAGE), v.number("amount", 0, MANY), v.whole("every", 1, MANY, 10));
        }
        return new GasFile.Potion(known(v, "effect", Kind.EFFECT), v.whole("seconds", 1, MANY), v.whole("amplifier", 0, 255, 0));
    }

    private Reaction reaction(final String id, final JsonView v) {
        final String gas = gasNamed(v, "gas");
        final List<Reaction.Partner> with = v.has("with") ? v.objects("with", p -> partner(p, gas)) : List.of();
        final List<Condition> when = conditions(v);
        if (!v.has("with") && !v.has("when")) {
            v.fault("with", "is missing, and so is when: the rule needs one of them");
        }
        final int minLayers = v.whole("min_layers", 1, LAYERS, 1);
        final double chance = v.has("chance") ? v.number("chance", 0, 1) : 1;
        if (chance == 0) {
            v.fault("chance", "must be above 0: the rule would never fire");
        }
        final boolean all = v.isText("consume", "all");
        final int consume = all ? Reaction.ALL : v.whole("consume", 0, LAYERS);
        final int consumeOther = v.whole("consume_other", 0, LAYERS, 0);
        final boolean gasPartners = with.stream().allMatch(p -> p instanceof Reaction.OfGas);
        final boolean noGas = with.stream().noneMatch(p -> p instanceof Reaction.OfGas);
        if (consumeOther > 0 && noGas) {
            v.fault("consume_other", "is for a rule with a partner gas");
        }
        final Reaction.Result result = v.has("result") ? v.object("result", this::result) : null;
        if (consume == 0 && (result == null || !result.changesBlock())) {
            v.fault("consume", "may be 0 only when the result changes a block");
        }
        final boolean emptied = all || consume == LAYERS;
        switch (result) {
            case Reaction.MakeGas g when g.atPartner() && (with.isEmpty() || !gasPartners) ->
                    v.fault("result.at", "\"partner\" needs partners that are all gases");
            case Reaction.PutBlock b when !b.atPartner() && !emptied ->
                    v.fault("consume", "must be \"all\" or " + LAYERS + ": the block takes the whole cell");
            case Reaction.PutFluid f when !f.atPartner() && !emptied ->
                    v.fault("consume", "must be \"all\" or " + LAYERS + ": the fluid takes the whole cell");
            case null, default -> {
            }
        }
        final boolean changesPartner = result instanceof Reaction.SetState || result instanceof Reaction.Tick
                || result instanceof Reaction.PutBlock b && b.atPartner() || result instanceof Reaction.PutFluid f && f.atPartner();
        if (changesPartner && (with.isEmpty() || !noGas)) {
            v.fault("result", "changes the partner, so every partner must be a block or a fluid");
        }
        if (result instanceof final Reaction.SetState s) {
            with.forEach(p -> hasState(v, "result.state", p instanceof final Reaction.OfBlock b ? b.ref() : "", s.state()));
        }
        final Reaction.Burst burst = v.has("burst") ? v.object("burst", this::burst) : null;
        if (burst instanceof Reaction.Explosion && result != null && result.changesBlock()) {
            v.fault("burst", "must be particles when the result changes a block");
        }
        final String vibration = !v.has("vibration") ? null : v.isFalse("vibration") ? Reaction.SILENT : known(v, "vibration", Kind.EVENT);
        final int bleach = v.has("bleach_radius") ? v.whole("bleach_radius", 1, BLEACH_REACH) : 0;
        final Reaction.Rig rig = v.has("rig") ? v.object("rig", s -> rig(s, with.isEmpty())) : null;
        return new Reaction(id, v.whole("order", -MANY, MANY), gas, with, when, minLayers, chance, consume, consumeOther, result, burst,
                v.flag("skip_ultrawarm"), vibration, bleach, rig);
    }

    private Reaction.Rig rig(final JsonView v, final boolean alone) {
        final List<String> named = Stream.of("gas", "block", "fluid").filter(v::has).toList();
        if (named.size() > 1) {
            v.fault("", "can name only one of gas, block, fluid");
        } else if (alone) {
            Stream.of("gas", "block", "fluid", "floor", "cells").filter(v::has).limit(1).forEach(k -> v.fault(k, "is for a rule with partners"));
        }
        for (final String[] pair : new String[][] {{"state", "block"}, {"layers", "gas"}}) {
            if (v.has(pair[0]) && !v.has(pair[1])) {
                v.fault(pair[0], "needs " + pair[1]);
            }
        }
        final Reaction.Partner partner = switch (named.isEmpty() ? "" : named.getFirst()) {
            case "gas" -> new Reaction.OfGas(gasNamed(v, "gas"));
            case "fluid" -> new Reaction.OfFluid(standing(v, "fluid"), true);
            case "block" -> {
                final Map<String, String> state = v.has("state") ? v.state("state") : null;
                final Reaction.OfBlock b = new Reaction.OfBlock(known(v, "block", Kind.BLOCK), state == null ? Map.of() : state, false);
                hasState(v, "state", b.ref(), b.state());
                yield b;
            }
            default -> null;
        };
        return new Reaction.Rig(partner, v.has("floor") ? known(v, "floor", Kind.BLOCK) : null, v.whole("layers", 1, LAYERS, 0),
                v.whole("cells", 1, RIG_CELLS, 1), v.has("expect") ? v.line("expect") : null);
    }

    private Reaction.Partner partner(final JsonView v, final String gas) {
        switch (one(v, "gas", "block", "fluid")) {
            case "gas" -> {
                final String other = gasNamed(v, "gas");
                if (!other.isEmpty() && other.equals(gas)) {
                    v.fault("gas", "is the reacting gas itself");
                }
                return new Reaction.OfGas(other);
            }
            case "block" -> {
                final Map<String, String> state = v.has("state") ? v.state("state") : null;
                final Reaction.OfBlock b = new Reaction.OfBlock(knownRef(v, "block", Kind.BLOCK), state == null ? Map.of() : state, v.flag("growing"));
                hasState(v, "state", b.ref(), b.state());
                return b;
            }
            default -> {
                return new Reaction.OfFluid(knownRef(v, "fluid", Kind.FLUID), v.flag("source"));
            }
        }
    }

    private Reaction.Result result(final JsonView v) {
        switch (one(v, "gas", "block", "fluid", "state", "tick")) {
            case "gas" -> {
                final boolean atPartner = v.has("at") && atPartner(v);
                final boolean flip = v.has("when_full") && !v.word("when_full", List.of("flip")).isEmpty();
                if (flip && !atPartner) {
                    v.fault("when_full", "is for a product placed at the partner");
                }
                if (v.has("ratio")) {
                    if (v.has("layers")) {
                        v.fault("ratio", "and layers both say how much gas is made");
                    }
                    final double ratio = v.number("ratio", 0, LAYERS);
                    if (ratio == 0) {
                        v.fault("ratio", "must be above 0");
                    }
                    return new Reaction.MakeGas(gasNamed(v, "gas"), 0, ratio, atPartner, flip);
                }
                final int layers = !v.has("layers") || v.isText("layers", "same") ? 0 : v.whole("layers", 1, LAYERS);
                return new Reaction.MakeGas(gasNamed(v, "gas"), layers, 0, atPartner, flip);
            }
            case "block" -> {
                return new Reaction.PutBlock(known(v, "block", Kind.BLOCK), atPartner(v));
            }
            case "fluid" -> {
                return new Reaction.PutFluid(standing(v, "fluid"), atPartner(v));
            }
            case "state" -> {
                final Map<String, String> state = v.state("state");
                return new Reaction.SetState(state == null ? Map.of() : state);
            }
            default -> {
                return new Reaction.Tick(v.whole("tick", 1, 64));
            }
        }
    }

    private static boolean atPartner(final JsonView v) {
        return v.word("at", List.of("self", "partner")).equals("partner");
    }

    private Reaction.Burst burst(final JsonView v) {
        if (one(v, "particle", "power_per_layer").equals("particle")) {
            return new Reaction.Particles(known(v, "particle", Kind.PARTICLE), v.whole("count", 1, 1000, 1));
        }
        return new Reaction.Explosion(v.number("power_per_layer", 0, 100), v.number("max_power", 0, 100), v.flag("fire"), v.flag("breaks_blocks"));
    }

    private Intake intake(final String id, final JsonView v) {
        return new Intake(id, gasNamed(v, "gas"), knownRef(v, "block", Kind.BLOCK), v.whole("every", 1, MANY), conditions(v));
    }

    private Sensor sensor(final String id, final JsonView v) {
        final List<String> faces = v.has("faces") ? v.words("faces", FACES) : FACES;
        final int read = v.has("faces") ? v.length("faces") : FACES.size();
        final String block = known(v, "block", Kind.BLOCK);
        final String property = v.has("property") ? v.name("property") : null;
        if (property != null && !property.isEmpty()) {
            hasState(v, "property", block, Map.of(property, "true"));
        }
        return new Sensor(id, block, gasSet(v), faces, v.whole("min_layers", 1, LAYERS, 1),
                v.whole("min_faces", 1, read, 1), v.whole("spend", 0, LAYERS * read, 0),
                v.whole("every", SENSOR_EVERY_MIN, MANY, SENSOR_EVERY_MIN), property);
    }

    private Emission emission(final String id, final JsonView v) {
        final String block = own(v, "block", known(v, "block", Kind.BLOCK), "emission " + id);
        if (!block.isEmpty() && game.has(Kind.BLOCK, block) && !game.gives(block)) {
            v.fault("block", block + " is not made by EffluviaApi.giving, so it would give nothing");
        }
        final double chance = v.has("chance") ? v.number("chance", 0, 1) : 1;
        if (chance == 0) {
            v.fault("chance", "must be above 0: the block would never give");
        }
        final String turnsInto = v.has("turns_into") ? known(v, "turns_into", Kind.BLOCK) : null;
        if (turnsInto != null && turnsInto.equals(block)) {
            v.fault("turns_into", "is the block itself");
        }
        if (v.has("turn_chance") && turnsInto == null) {
            v.fault("turn_chance", "needs turns_into");
        }
        final double turnChance = v.has("turn_chance") ? v.number("turn_chance", 0, 1) : 1;
        if (turnChance == 0) {
            v.fault("turn_chance", "must be above 0: leave turns_into out instead");
        }
        return new Emission(id, block, gasNamed(v, "gas"), v.whole("layers", 1, LAYERS, 1), chance, turnsInto, turnChance);
    }

    private Detector detector(final String id, final JsonView v) {
        final String item = own(v, "item", known(v, "item", Kind.ITEM), "detector " + id);
        final Map<String, String> signals = v.names("signals");
        if (signals != null) {
            signals.keySet().forEach(g -> isGas(v, "signals", g));
        }
        return new Detector(id, item, signals == null ? Map.of() : signals);
    }

    private Bleach bleach(final String id, final JsonView v) {
        final List<String> except = v.has("except") ? v.ids("except") : List.of();
        except.forEach(b -> isKnown(v, "except", Kind.BLOCK, b));
        final String to = known(v, "to", Kind.BLOCK);
        if (!to.isEmpty() && game.has(Kind.BLOCK, to) && game.air(to)) {
            v.fault("to", "must not be air");
        }
        return new Bleach(id, v.whole("order", -MANY, MANY), knownRef(v, "from", Kind.BLOCK), to, new LinkedHashSet<>(except));
    }

    // --- Names ---

    /** The one of these keys that is there; it is a fault if none or several are. */
    private static String one(final JsonView v, final String... keys) {
        final List<String> there = Stream.of(keys).filter(v::has).toList();
        if (there.size() != 1) {
            v.fault("", "needs exactly one of " + String.join(", ", keys));
        }
        return there.isEmpty() ? keys[0] : there.getFirst();
    }

    private List<Condition> conditions(final JsonView v) {
        if (!v.has("when")) {
            return List.of();
        }
        return v.words("when", Stream.of(Condition.values()).map(Condition::key).toList()).stream()
                .map(k -> Condition.valueOf(k.toUpperCase(Locale.ROOT))).sorted(Comparator.comparingInt(c -> c.cost)).toList();
    }

    private String known(final JsonView v, final String key, final Kind kind) {
        final String id = v.id(key);
        isKnown(v, key, kind, id);
        return id;
    }

    /** A fluid that is put into the world. */
    private String standing(final JsonView v, final String key) {
        final String id = known(v, key, Kind.FLUID);
        if (!id.isEmpty() && game.has(Kind.FLUID, id) && !game.stands(id)) {
            v.fault(key, id + " has no block to stand in the world as");
        }
        return id;
    }

    /** Looks only at a block that is named itself: what a tag holds is not known yet. */
    private void hasState(final JsonView v, final String key, final String ref, final Map<String, String> state) {
        if (!ref.isEmpty() && !ref.startsWith("#") && game.has(Kind.BLOCK, ref)) {
            state.forEach((k, value) -> {
                if (!game.hasState(ref, k, value)) {
                    v.fault(key, ref + " cannot have " + k + "=" + value);
                }
            });
        }
    }

    private String knownRef(final JsonView v, final String key, final Kind kind) {
        final String ref = v.ref(key);
        if (!ref.startsWith("#")) {
            isKnown(v, key, kind, ref);
        }
        return ref;
    }

    private void isKnown(final JsonView v, final String key, final Kind kind, final String id) {
        if (!id.isEmpty() && !game.has(kind, id)) {
            v.fault(key, "there is no " + kind.word + " " + id);
        }
    }

    private String gasNamed(final JsonView v, final String key) {
        final String id = v.id(key);
        isGas(v, key, id);
        return id;
    }

    private void isGas(final JsonView v, final String key, final String id) {
        if (!id.isEmpty() && !gases.containsKey(id)) {
            v.fault(key, "there is no gas " + id + (refused.containsKey("gas " + id) ? ": its file was refused" : ""));
        }
    }

    private Set<String> gasSet(final JsonView v) {
        final List<String> ids = v.ids("gases");
        ids.forEach(g -> isGas(v, "gases", g));
        return new LinkedHashSet<>(ids);
    }

    /** A name only one file of its kind may use. {@code file} is the kind and the id. */
    private String own(final JsonView v, final String key, final String name, final String file) {
        final String use = file.substring(0, file.indexOf(' ')) + " " + key + " " + name;
        final String other = taken.get(use);
        if (other != null) {
            v.fault(key, name + " is taken by " + other);
        }
        wanted.put(use, file);
        return name;
    }
}
