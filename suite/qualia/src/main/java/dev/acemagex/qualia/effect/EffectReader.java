package dev.acemagex.qualia.effect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.carry.Through;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Reads one effect file into an {@link EffectFile}, or refuses it with a message naming the file. Quale files load
 * first, so the file is checked against the definitions of the same load. Needs no game: the registries, the particle
 * reader and Heddle's reader are handed in, so the plain Java tests run it.
 */
public final class EffectReader {

    /** The effect file's format. */
    public static final DataFormat FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("qualia", "effect"), 1).build();
    /** The folder under {@code data/<namespace>/}. */
    public static final String FOLDER = "qualia/effect";
    public static final int MAX_AMPLIFIER = 255;
    /** The cures NeoForge 21.1 names ({@code EffectCures}). */
    public static final Set<String> CURES = Set.of("milk", "honey", "protected_by_totem");

    /**
     * A formula a client does not compute in 8a (it has no level to ask with): the client's reader gives this for every
     * {@code number}, and the item listener leaves such an entry out of the tooltip.
     */
    public static final Quantity NOT_ON_CLIENT = new Quantity() {
        @Override
        public double value(final dev.acemagex.heddle.api.RuleContext ctx) {
            return 0.0;
        }

        @Override
        public JsonElement source() {
            return com.google.gson.JsonNull.INSTANCE;
        }
    };

    private static final Set<String> FILE_KEYS = Set.of(DataFormat.KEY, "quale", "on", "attributes", "effects", "particles");
    private static final Set<String> ON_KEYS = Set.of("entities", "items", "slots");
    private static final Set<String> ATTRIBUTE_KEYS = Set.of("attribute", "operation", "through", "number", "when");
    private static final Set<String> EFFECT_KEYS = Set.of("effect", "amplifier", "when", "particles", "icon", "cures");
    private static final Set<String> PARTICLE_KEYS = Set.of("particle", "when", "every", "count", "spread", "speed", "on_gain");
    /** A look file's client particles: a client sees no writes, so there is no {@code on_gain}. */
    private static final Set<String> LOOK_PARTICLE_KEYS = Set.of("particle", "when", "every", "count", "spread", "speed");
    private static final double[] DEFAULT_SPREAD = {0.3, 0.5, 0.3};

    private final Function<ResourceLocation, Optional<Quale>> qualia;
    private final Predicate<ResourceLocation> entityTypes;
    private final Predicate<ResourceLocation> items;
    private final Predicate<ResourceLocation> attributes;
    private final Predicate<ResourceLocation> mobEffects;
    private final Function<JsonElement, DataResult<ParticleOptions>> particles;
    private final Function<JsonElement, DataResult<Quantity>> quantities;

    /**
     * @param qualia the declared qualia of this load
     * @param entityTypes whether an entity type ID is registered
     * @param items whether an item ID is registered
     * @param attributes whether an attribute ID is registered
     * @param mobEffects whether a mob effect ID is registered
     * @param particles reads a particle as data writes it
     * @param quantities Heddle's reader for quantities
     */
    public EffectReader(final Function<ResourceLocation, Optional<Quale>> qualia, final Predicate<ResourceLocation> entityTypes, final Predicate<ResourceLocation> items,
            final Predicate<ResourceLocation> attributes, final Predicate<ResourceLocation> mobEffects, final Function<JsonElement, DataResult<ParticleOptions>> particles,
            final Function<JsonElement, DataResult<Quantity>> quantities) {
        this.qualia = qualia;
        this.entityTypes = entityTypes;
        this.items = items;
        this.attributes = attributes;
        this.mobEffects = mobEffects;
        this.particles = particles;
        this.quantities = quantities;
    }

    /** The file an effect file's ID is read from, for messages. */
    public static ResourceLocation fileOf(final ResourceLocation id) {
        return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), FOLDER + "/" + id.getPath() + ".json");
    }

    /** Reads a file; every refusal starts with the file's name. */
    public DataResult<EffectFile> read(final ResourceLocation id, final ResourceLocation file, final JsonElement element) {
        DataResult<EffectFile> r;
        try {
            r = readInner(id, file, element);
        } catch (final RuntimeException e) {
            r = DataResult.error(() -> "reading it failed: " + e);
        }
        return r.mapError(m -> m.startsWith(file.toString()) ? m : file + ": " + m);
    }

    private DataResult<EffectFile> readInner(final ResourceLocation id, final ResourceLocation file, final JsonElement element) {
        if (element == null || !element.isJsonObject()) return DataResult.error(() -> "an effect file holds one JSON object");
        final JsonObject json = element.getAsJsonObject();
        final DataResult<Integer> format = FORMAT.check(json, file);
        if (format.error().isPresent()) return format.map(v -> null);
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("qualia")) {
            return DataResult.error(() -> "an effect file sits in a pack's or a mod's own namespace, not \"" + id.getNamespace() + "\"");
        }
        final DataResult<Void> keys = keys(json, FILE_KEYS, "an effect file");
        if (keys.error().isPresent()) return keys.map(v -> null);

        // on: entities, or items with slots
        final JsonElement onJson = json.get("on");
        if (onJson == null || !onJson.isJsonObject()) return DataResult.error(() -> "\"on\" is {\"entities\": [...]} or {\"items\": [...], \"slots\": ...}");
        final JsonObject on = onJson.getAsJsonObject();
        final DataResult<Void> onKeys = keys(on, ON_KEYS, "\"on\"");
        if (onKeys.error().isPresent()) return onKeys.map(v -> null);
        final boolean hasEntities = on.has("entities");
        final boolean hasItems = on.has("items");
        if (hasEntities == hasItems) return DataResult.error(() -> "\"on\" names either \"entities\" or \"items\", not " + (hasEntities ? "both" : "neither") + " (a quale that drives both has two files)");
        final Set<ResourceLocation> types = new LinkedHashSet<>();
        final Set<ResourceLocation> tags = new LinkedHashSet<>();
        final DataResult<Void> named = hasItems ? names(on.get("items"), "items", "item", items, types, tags) : names(on.get("entities"), "entities", "entity type", entityTypes, types, tags);
        if (named.error().isPresent()) return named.map(v -> null);
        Optional<EquipmentSlotGroup> slots = Optional.empty();
        if (hasItems) {
            final JsonElement s = on.get("slots");
            if (s == null) return DataResult.error(() -> "\"on\": an item file names its \"slots\", one of " + groupNames());
            final EquipmentSlotGroup group = s.isJsonPrimitive() && s.getAsJsonPrimitive().isString() ? group(s.getAsString()) : null;
            if (group == null) return DataResult.error(() -> "\"on\": \"slots\" is one of " + groupNames() + ", not " + s);
            slots = Optional.of(group);
            if (json.has("effects")) return DataResult.error(() -> "\"effects\" go on an entity file only (a mob effect while holding an item is not an effect file's)");
            if (json.has("particles")) return DataResult.error(() -> "\"particles\" go on an entity file only");
        } else if (on.has("slots")) {
            return DataResult.error(() -> "\"on\": \"slots\" goes with \"items\"");
        }

        // the quale, checked against this load's definitions
        final JsonElement qj = json.get("quale");
        final ResourceLocation qid = qj != null && qj.isJsonPrimitive() && qj.getAsJsonPrimitive().isString() && qj.getAsString().contains(":") ? ResourceLocation.tryParse(qj.getAsString()) : null;
        if (qid == null) return DataResult.error(() -> "\"quale\" is a quale's ID (namespace:path), not " + qj);
        final Optional<Quale> declared = qualia.apply(qid);
        if (declared.isEmpty()) return DataResult.error(() -> "\"quale\": no quale " + qid + " is declared");
        final Quale quale = declared.get();
        final Carrier carrier = hasItems ? Carrier.ITEM : Carrier.ENTITY;
        if (!quale.carries(carrier)) {
            return DataResult.error(() -> "\"quale\": " + qid + " does not sit on " + (hasItems ? "items" : "entities") + " (its carriers do not list \"" + (hasItems ? "item" : "entity") + "\")");
        }

        if (!json.has("attributes") && !json.has("effects") && !json.has("particles")) {
            return DataResult.error(() -> "an effect file has at least one of \"attributes\", \"effects\" and \"particles\"");
        }
        final List<EffectFile.AttributeEntry> attributeEntries = new ArrayList<>();
        final DataResult<Void> a = list(json, "attributes", (e, i) -> attribute(e, i, quale).map(x -> {
            attributeEntries.add(x);
            return null;
        }));
        if (a.error().isPresent()) return a.map(v -> null);
        final List<EffectFile.EffectEntry> effectEntries = new ArrayList<>();
        final DataResult<Void> ef = list(json, "effects", (e, i) -> effect(e, i, quale).map(x -> {
            effectEntries.add(x);
            return null;
        }));
        if (ef.error().isPresent()) return ef.map(v -> null);
        final List<EffectFile.ParticleEntry> particleEntries = new ArrayList<>();
        final DataResult<Void> p = list(json, "particles", (e, i) -> particle(e, i, quale).map(x -> {
            particleEntries.add(x);
            return null;
        }));
        if (p.error().isPresent()) return p.map(v -> null);
        return DataResult.success(new EffectFile(id, qid, hasItems, types, tags, slots, attributeEntries, effectEntries, particleEntries, json.deepCopy()));
    }

    private interface EntryReader {
        DataResult<Void> read(JsonElement e, int index);
    }

    private static DataResult<Void> list(final JsonObject json, final String key, final EntryReader reader) {
        final JsonElement l = json.get(key);
        if (l == null) return DataResult.success(null);
        if (!l.isJsonArray() || l.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"" + key + "\" is a list of one or more entries");
        final JsonArray arr = l.getAsJsonArray();
        for (int i = 0; i < arr.size(); i++) {
            final int at = i;
            final DataResult<Void> r = reader.read(arr.get(i), i);
            if (r.error().isPresent()) return r.mapError(m -> "\"" + key + "\"[" + at + "]: " + m);
        }
        return DataResult.success(null);
    }

    private DataResult<EffectFile.AttributeEntry> attribute(final JsonElement element, final int index, final Quale quale) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final JsonObject o = element.getAsJsonObject();
        final DataResult<Void> k = keys(o, ATTRIBUTE_KEYS, "an attribute entry");
        if (k.error().isPresent()) return k.map(v -> null);
        final DataResult<ResourceLocation> attr = registered(o.get("attribute"), "attribute", attributes);
        if (attr.error().isPresent()) return attr.map(v -> null);
        final JsonElement op = o.get("operation");
        final AttributeModifier.Operation operation = op != null && op.isJsonPrimitive() && op.getAsJsonPrimitive().isString() ? operation(op.getAsString()) : null;
        if (operation == null) return DataResult.error(() -> "\"operation\" is one of " + operationNames() + ", not " + op);
        if (o.has("through") && o.has("number")) return DataResult.error(() -> "an entry gives \"through\" or \"number\", not both (Heddle's curve shapes a formula)");
        Optional<Through> through = Optional.empty();
        if (o.has("through")) {
            final DataResult<Through> t = Through.read(o.get("through"));
            if (t.error().isPresent()) return t.map(v -> null);
            through = Optional.of(t.getOrThrow());
        }
        Optional<Quantity> number = Optional.empty();
        if (o.has("number")) {
            final DataResult<Quantity> n = quantities.apply(o.get("number"));
            if (n.error().isPresent()) return n.<EffectFile.AttributeEntry>map(v -> null).mapError(m -> "\"number\": " + m);
            number = Optional.of(n.getOrThrow());
        }
        final DataResult<Optional<EffectFile.When>> when = when(o.get("when"), quale);
        if (when.error().isPresent()) return when.map(v -> null);
        return DataResult.success(new EffectFile.AttributeEntry(index, attr.getOrThrow(), operation, through, number, when.getOrThrow()));
    }

    private DataResult<EffectFile.EffectEntry> effect(final JsonElement element, final int index, final Quale quale) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final JsonObject o = element.getAsJsonObject();
        final DataResult<Void> k = keys(o, EFFECT_KEYS, "an effect entry");
        if (k.error().isPresent()) return k.map(v -> null);
        final DataResult<ResourceLocation> eff = registered(o.get("effect"), "effect", mobEffects);
        if (eff.error().isPresent()) return eff.map(v -> null);
        EffectFile.Amplifier amplifier = EffectFile.Amplifier.ZERO;
        final JsonElement amp = o.get("amplifier");
        if (amp != null) {
            final DataResult<EffectFile.Amplifier> r = amplifier(amp);
            if (r.error().isPresent()) return r.<EffectFile.EffectEntry>map(v -> null).mapError(m -> "\"amplifier\": " + m);
            amplifier = r.getOrThrow();
        }
        final DataResult<Boolean> particlesFlag = flag(o, "particles", true);
        if (particlesFlag.error().isPresent()) return particlesFlag.map(v -> null);
        final DataResult<Boolean> icon = flag(o, "icon", true);
        if (icon.error().isPresent()) return icon.map(v -> null);
        final List<String> cures = new ArrayList<>();
        final JsonElement c = o.get("cures");
        if (c != null) {
            if (!c.isJsonArray()) return DataResult.error(() -> "\"cures\" is a list of cure names from " + CURES.stream().sorted().toList());
            for (final JsonElement e : c.getAsJsonArray()) {
                final String name = e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : null;
                if (name == null || !CURES.contains(name)) return DataResult.error(() -> "\"cures\": " + e + " is not a cure (" + String.join(", ", CURES.stream().sorted().toList()) + ")");
                if (!cures.contains(name)) cures.add(name);
            }
        }
        final DataResult<Optional<EffectFile.When>> when = when(o.get("when"), quale);
        if (when.error().isPresent()) return when.map(v -> null);
        return DataResult.success(new EffectFile.EffectEntry(index, eff.getOrThrow(), amplifier, when.getOrThrow(), particlesFlag.getOrThrow(), icon.getOrThrow(), cures));
    }

    private DataResult<EffectFile.Amplifier> amplifier(final JsonElement amp) {
        if (amp.isJsonPrimitive() && amp.getAsJsonPrimitive().isNumber()) {
            final double d = amp.getAsDouble();
            if (d != Math.rint(d) || d < 0 || d > MAX_AMPLIFIER) return DataResult.error(() -> "a whole number from 0 to " + MAX_AMPLIFIER + ", not " + amp);
            return DataResult.success(new EffectFile.Amplifier((int) d, Optional.empty(), Optional.empty()));
        }
        if (!amp.isJsonObject() || amp.getAsJsonObject().size() != 1 || !(amp.getAsJsonObject().has("through") || amp.getAsJsonObject().has("number"))) {
            return DataResult.error(() -> "a whole number, {\"through\": ...} or {\"number\": ...}, not " + amp);
        }
        final JsonObject a = amp.getAsJsonObject();
        if (a.has("through")) return Through.read(a.get("through")).map(t -> new EffectFile.Amplifier(0, Optional.of(t), Optional.empty()));
        return quantities.apply(a.get("number")).map(q -> new EffectFile.Amplifier(0, Optional.empty(), Optional.of(q))).mapError(m -> "\"number\": " + m);
    }

    private DataResult<EffectFile.ParticleEntry> particle(final JsonElement element, final int index, final Quale quale) {
        return readParticle(element, index, particles, w -> when(w, quale), true);
    }

    /**
     * A particle entry, for an effect file and (with {@code onGainAllowed} false) a look file's client particles.
     *
     * @param whens reads the entry's {@code when} (null when it has none)
     */
    public static DataResult<EffectFile.ParticleEntry> readParticle(final JsonElement element, final int index, final Function<JsonElement, DataResult<ParticleOptions>> particles,
            final Function<JsonElement, DataResult<Optional<EffectFile.When>>> whens, final boolean onGainAllowed) {
        if (!element.isJsonObject()) return DataResult.error(() -> "an entry is an object");
        final JsonObject o = element.getAsJsonObject();
        final DataResult<Void> k = keys(o, onGainAllowed ? PARTICLE_KEYS : LOOK_PARTICLE_KEYS, "a particle entry");
        if (k.error().isPresent()) return k.map(v -> null);
        final JsonElement pj = o.get("particle");
        if (pj == null) return DataResult.error(() -> "\"particle\" is required: a particle type's ID, or an object with its \"type\" and options");
        final DataResult<ParticleOptions> particle = particles.apply(pj);
        if (particle.error().isPresent()) return particle.<EffectFile.ParticleEntry>map(v -> null).mapError(m -> "\"particle\": " + m);
        final JsonElement every = o.get("every");
        if (every == null || !wholeAtLeast(every, 1)) return DataResult.error(() -> "\"every\" is a whole number of ticks, 1 or more, not " + every);
        int count = 1;
        final JsonElement cj = o.get("count");
        if (cj != null) {
            if (!wholeAtLeast(cj, 1)) return DataResult.error(() -> "\"count\" is a whole number, 1 or more, not " + cj);
            count = cj.getAsInt();
        }
        double[] spread = DEFAULT_SPREAD;
        final JsonElement sj = o.get("spread");
        if (sj != null) {
            if (!sj.isJsonArray() || sj.getAsJsonArray().size() != 3) return DataResult.error(() -> "\"spread\" is [x, y, z], three numbers of 0 or more, not " + sj);
            spread = new double[3];
            for (int i = 0; i < 3; i++) {
                final JsonElement n = sj.getAsJsonArray().get(i);
                if (!n.isJsonPrimitive() || !n.getAsJsonPrimitive().isNumber() || !Double.isFinite(n.getAsDouble()) || n.getAsDouble() < 0) {
                    return DataResult.error(() -> "\"spread\" is [x, y, z], three numbers of 0 or more, not " + sj);
                }
                spread[i] = n.getAsDouble();
            }
        }
        double speed = 0.0;
        final JsonElement sp = o.get("speed");
        if (sp != null) {
            if (!sp.isJsonPrimitive() || !sp.getAsJsonPrimitive().isNumber() || !Double.isFinite(sp.getAsDouble()) || sp.getAsDouble() < 0) {
                return DataResult.error(() -> "\"speed\" is a number of 0 or more, not " + sp);
            }
            speed = sp.getAsDouble();
        }
        final DataResult<Boolean> onGain = flag(o, "on_gain", false);
        if (onGain.error().isPresent()) return onGain.map(v -> null);
        final DataResult<Optional<EffectFile.When>> when = whens.apply(o.get("when"));
        if (when.error().isPresent()) return when.map(v -> null);
        return DataResult.success(new EffectFile.ParticleEntry(index, particle.getOrThrow(), when.getOrThrow(), every.getAsInt(), count, spread[0], spread[1], spread[2], speed,
                onGain.getOrThrow()));
    }

    /** {@code when}: one test the quale's shape offers, read once, so it is refused where {@code qualia:quale_is} would be. */
    public static DataResult<Optional<EffectFile.When>> when(final JsonElement w, final Quale quale) {
        if (w == null) return DataResult.success(Optional.empty());
        if (!w.isJsonObject() || w.getAsJsonObject().size() != 1) {
            return DataResult.error(() -> "\"when\" is one test, such as {\"at_least\": 50} (" + quale.id() + " offers " + quale.shape().tests().stream().sorted().toList() + "), not " + w);
        }
        final var test = w.getAsJsonObject().entrySet().iterator().next();
        final DataResult<IntPredicate> p = quale.shape().test(test.getKey(), test.getValue());
        if (p.error().isPresent()) return p.<Optional<EffectFile.When>>map(v -> null).mapError(m -> "\"when\": " + quale.id() + ": " + m);
        return DataResult.success(Optional.of(new EffectFile.When(test.getKey(), test.getValue().deepCopy(), p.getOrThrow())));
    }

    private static DataResult<Void> keys(final JsonObject o, final Set<String> allowed, final String what) {
        for (final String key : o.keySet()) {
            if (!allowed.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (" + what + " has " + String.join(", ", allowed.stream().sorted().toList()) + ")");
        }
        return DataResult.success(null);
    }

    private static DataResult<Void> names(final JsonElement list, final String key, final String what, final Predicate<ResourceLocation> registered,
            final Set<ResourceLocation> ids, final Set<ResourceLocation> tags) {
        if (list == null || !list.isJsonArray() || list.getAsJsonArray().isEmpty()) return DataResult.error(() -> "\"on\": \"" + key + "\" is a list of one or more " + what + " IDs or #tags");
        int i = 0;
        for (final JsonElement e : list.getAsJsonArray()) {
            final int at = i++;
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return DataResult.error(() -> "\"on\": \"" + key + "\"[" + at + "] is an ID or a #tag, not " + e);
            final String text = e.getAsString();
            final boolean tag = text.startsWith("#");
            final String idText = tag ? text.substring(1) : text;
            final ResourceLocation rl = idText.contains(":") ? ResourceLocation.tryParse(idText) : null;
            if (rl == null) return DataResult.error(() -> "\"on\": \"" + key + "\"[" + at + "]: \"" + text + "\" is not an ID (namespace:path) or a #tag");
            if (tag) {
                tags.add(rl);
            } else {
                if (!registered.test(rl)) return DataResult.error(() -> "\"on\": \"" + key + "\"[" + at + "]: no " + what + " " + rl + " is registered");
                ids.add(rl);
            }
        }
        return DataResult.success(null);
    }

    private static DataResult<ResourceLocation> registered(final JsonElement e, final String key, final Predicate<ResourceLocation> registered) {
        final ResourceLocation rl = e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && e.getAsString().contains(":") ? ResourceLocation.tryParse(e.getAsString()) : null;
        if (rl == null) return DataResult.error(() -> "\"" + key + "\" is an ID (namespace:path), not " + e);
        if (!registered.test(rl)) return DataResult.error(() -> "\"" + key + "\": no " + (key.equals("effect") ? "mob effect" : key) + " " + rl + " is registered");
        return DataResult.success(rl);
    }

    private static DataResult<Boolean> flag(final JsonObject o, final String key, final boolean fallback) {
        final JsonElement f = o.get(key);
        if (f == null) return DataResult.success(fallback);
        if (!f.isJsonPrimitive() || !f.getAsJsonPrimitive().isBoolean()) return DataResult.error(() -> "\"" + key + "\" is true or false, not " + f);
        return DataResult.success(f.getAsBoolean());
    }

    private static boolean wholeAtLeast(final JsonElement e, final int min) {
        return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() && e.getAsDouble() == Math.rint(e.getAsDouble()) && e.getAsDouble() >= min && e.getAsDouble() <= Integer.MAX_VALUE;
    }

    /** A slot group by its serialized name, or null. */
    public static EquipmentSlotGroup group(final String name) {
        for (final EquipmentSlotGroup g : EquipmentSlotGroup.values()) if (g.getSerializedName().equals(name)) return g;
        return null;
    }

    private static List<String> groupNames() {
        final List<String> out = new ArrayList<>();
        for (final EquipmentSlotGroup g : EquipmentSlotGroup.values()) out.add(g.getSerializedName());
        return out;
    }

    /** An operation by its serialized name, or null. */
    public static AttributeModifier.Operation operation(final String name) {
        for (final AttributeModifier.Operation op : AttributeModifier.Operation.values()) if (op.getSerializedName().equals(name)) return op;
        return null;
    }

    private static List<String> operationNames() {
        final List<String> out = new ArrayList<>();
        for (final AttributeModifier.Operation op : AttributeModifier.Operation.values()) out.add(op.getSerializedName());
        return out;
    }
}
