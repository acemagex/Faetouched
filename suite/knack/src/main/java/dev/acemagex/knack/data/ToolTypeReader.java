package dev.acemagex.knack.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackSource;
import dev.acemagex.knack.api.Pick;
import dev.acemagex.knack.api.SlotKind;
import dev.acemagex.knack.api.SlotSpec;
import dev.acemagex.knack.api.ToolType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads one tool type file into a {@link ToolType}, or refuses it with a message naming the tool type
 * (suite/knack/docs/knack-files.md). A knack a slot names that has no file, or that cannot sit in a passive slot, is left
 * out of the slot with a warning; the file is kept.
 */
public final class ToolTypeReader {

    public static final DataFormat FORMAT = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("knack", "tool_type"), 1).build();
    /** Where tool type files sit in a data pack: {@code data/<namespace>/knack/tool_type/<path>.json}. */
    public static final String FOLDER = "knack/tool_type";
    static final List<String> KEYS = List.of("format", "stacks", "order", "slots");
    private static final List<String> SLOT_KEYS = List.of("id", "kind", "source", "knacks", "pick");
    private static final Set<String> PICK_KEYS = Set.of("when", "knack");

    private ToolTypeReader() {
    }

    /**
     * Reads a tool type; every refusal starts with {@code tool type <id>:}, and every warning too.
     *
     * @param knacks the knacks this load accepted (a slot's knacks are checked against them)
     * @param warn takes each warning (a knack left out of a slot)
     */
    public static DataResult<ToolType> read(final ResourceLocation id, final JsonElement element, final ReadEnv env,
            final Map<ResourceLocation, KnackDefinition<?>> knacks, final Consumer<String> warn) {
        DataResult<ToolType> r;
        try {
            r = readInner(id, element, env, knacks, m -> warn.accept("tool type " + id + ": " + m));
        } catch (final RuntimeException e) {
            r = DataResult.error(() -> "reading it failed: " + e);
        }
        return r.mapError(m -> "tool type " + id + ": " + m);
    }

    private static DataResult<ToolType> readInner(final ResourceLocation id, final JsonElement element, final ReadEnv env,
            final Map<ResourceLocation, KnackDefinition<?>> knacks, final Consumer<String> warn) {
        if (element == null || !element.isJsonObject()) return DataResult.error(() -> "a tool type file holds one JSON object");
        final JsonObject json = element.getAsJsonObject();
        final DataResult<Integer> format = FORMAT.check(json, id);
        if (format.error().isPresent()) return DataResult.error(() -> KnackReader.withoutFile(format.error().get().message(), id));
        final Optional<String> ns = KnackReader.namespaceRefusal(id);
        if (ns.isPresent()) return DataResult.error(ns::get);
        for (final String key : json.keySet()) {
            if (!KEYS.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\": a tool type file holds " + String.join(", ", KEYS));
        }
        final DataResult<Condition> stacks = clientCondition(json.get("stacks"), "stacks", env);
        if (stacks.error().isPresent()) return DataResult.error(() -> stacks.error().get().message());

        int order = 0;
        final JsonElement o = json.get("order");
        if (o != null) {
            if (!o.isJsonPrimitive() || !o.getAsJsonPrimitive().isNumber() || o.getAsDouble() != Math.rint(o.getAsDouble())
                    || Math.abs(o.getAsDouble()) > Integer.MAX_VALUE) {
                return DataResult.error(() -> "order: a whole number, not " + o);
            }
            order = o.getAsInt();
        }

        final JsonElement s = json.get("slots");
        if (s == null || !s.isJsonArray() || s.getAsJsonArray().isEmpty()) return DataResult.error(() -> "slots: a list of at least one slot");
        final List<SlotSpec> slots = new ArrayList<>();
        final Set<String> ids = new HashSet<>();
        final List<String> active = new ArrayList<>();
        for (final JsonElement e : s.getAsJsonArray()) {
            final DataResult<SlotSpec> slot = slot(e, env, knacks, warn);
            if (slot.error().isPresent()) return DataResult.error(() -> slot.error().get().message());
            final SlotSpec spec = slot.getOrThrow();
            if (!ids.add(spec.id())) return DataResult.error(() -> "two slots named \"" + spec.id() + "\"");
            if (spec.kind() == SlotKind.ACTIVE) active.add(spec.id());
            slots.add(spec);
        }
        if (active.size() > 1) {
            return DataResult.error(() -> "two active slots (\"" + String.join("\" and \"", active) + "\"): a tool never has more than one active knack");
        }
        return DataResult.success(new ToolType(id, order, stacks.getOrThrow(), slots, json));
    }

    private static DataResult<SlotSpec> slot(final JsonElement e, final ReadEnv env, final Map<ResourceLocation, KnackDefinition<?>> knacks,
            final Consumer<String> warn) {
        if (!e.isJsonObject()) return DataResult.error(() -> "slots: each slot is an object, not " + e);
        final JsonObject o = e.getAsJsonObject();
        final JsonElement idJson = o.get("id");
        final String id = idJson != null && idJson.isJsonPrimitive() && idJson.getAsJsonPrimitive().isString() ? idJson.getAsString() : null;
        if (id == null) return DataResult.error(() -> "slots: a slot needs an \"id\"");
        if (!id.matches("[a-z0-9_]{1,32}")) return DataResult.error(() -> "slot \"" + id + "\": an ID is 1 to 32 of a-z, 0-9 and _");
        final String where = "slot \"" + id + "\"";
        for (final String key : o.keySet()) {
            if (!SLOT_KEYS.contains(key)) return DataResult.error(() -> where + ": unknown key \"" + key + "\": a slot holds " + String.join(", ", SLOT_KEYS));
        }
        final JsonElement k = o.get("kind");
        final SlotKind kind;
        if (k != null && k.isJsonPrimitive() && "active".equals(k.getAsString())) kind = SlotKind.ACTIVE;
        else if (k != null && k.isJsonPrimitive() && "passive".equals(k.getAsString())) kind = SlotKind.PASSIVE;
        else return DataResult.error(() -> where + ": \"kind\" is active or passive, not " + k);
        final JsonElement src = o.get("source");
        final KnackSource source;
        final String sourceText = src != null && src.isJsonPrimitive() && src.getAsJsonPrimitive().isString() ? src.getAsString() : "";
        switch (sourceText) {
            case "conferred" -> source = KnackSource.CONFERRED;
            case "innate" -> source = KnackSource.INNATE;
            case "derived" -> source = KnackSource.DERIVED;
            default -> {
                return DataResult.error(() -> where + ": one source per slot (\"source\": \"conferred\" holds \"knacks\"; \"innate\" and \"derived\" hold \"pick\")");
            }
        }
        final boolean conferred = source == KnackSource.CONFERRED;
        if ((conferred && o.has("pick")) || (!conferred && o.has("knacks"))) {
            return DataResult.error(() -> where + ": one source per slot (\"source\": \"conferred\" holds \"knacks\"; \"innate\" and \"derived\" hold \"pick\")");
        }
        final List<ResourceLocation> allowed = new ArrayList<>();
        final List<Pick> picks = new ArrayList<>();
        if (conferred) {
            final JsonElement list = o.get("knacks");
            if (list == null || !list.isJsonArray()) return DataResult.error(() -> where + ": \"knacks\" is a list of knack IDs");
            for (final JsonElement ke : list.getAsJsonArray()) {
                final ResourceLocation knack = ke.isJsonPrimitive() && ke.getAsJsonPrimitive().isString() ? ResourceLocation.tryParse(ke.getAsString()) : null;
                if (knack == null) return DataResult.error(() -> where + ": " + ke + " is not a knack ID");
                if (usable(knack, kind, where, env, knacks, warn) && !allowed.contains(knack)) allowed.add(knack);
            }
        } else {
            final JsonElement list = o.get("pick");
            if (list == null || !list.isJsonArray()) return DataResult.error(() -> where + ": \"pick\" is a list of { \"when\", \"knack\" }");
            for (final JsonElement pe : list.getAsJsonArray()) {
                if (!pe.isJsonObject()) return DataResult.error(() -> where + ": each pick is { \"when\", \"knack\" }, not " + pe);
                final JsonObject p = pe.getAsJsonObject();
                for (final String key : p.keySet()) {
                    if (!PICK_KEYS.contains(key)) return DataResult.error(() -> where + ": unknown key \"" + key + "\" in a pick: a pick holds when, knack");
                }
                final JsonElement kn = p.get("knack");
                final ResourceLocation knack = kn != null && kn.isJsonPrimitive() && kn.getAsJsonPrimitive().isString() ? ResourceLocation.tryParse(kn.getAsString()) : null;
                if (knack == null) return DataResult.error(() -> where + ": a pick needs a \"knack\" ID");
                final DataResult<Condition> when = clientCondition(p.get("when"), where + ": pick.when", env);
                if (when.error().isPresent()) return DataResult.error(() -> when.error().get().message());
                if (usable(knack, kind, where, env, knacks, warn)) picks.add(new Pick(when.getOrThrow(), knack));
            }
        }
        return DataResult.success(new SlotSpec(id, kind, source, allowed, picks));
    }

    /** Whether a slot keeps a knack it names: it has a file, and a passive slot holds only a behaviour that may be passive. */
    private static boolean usable(final ResourceLocation knack, final SlotKind kind, final String where, final ReadEnv env, final Map<ResourceLocation, KnackDefinition<?>> knacks,
            final Consumer<String> warn) {
        final KnackDefinition<?> d = knacks.get(knack);
        if (d == null) {
            warn.accept(where + ": no knack " + knack + " (left out)");
            return false;
        }
        if (kind == SlotKind.PASSIVE && !env.specs().apply(d.behaviourId()).orElseGet(() -> d.behaviour().spec()).passive()) { // the spec stored at registration
            warn.accept(where + ": " + knack + " is activated (" + d.behaviourId() + ") and cannot sit in a passive slot (left out)");
            return false;
        }
        return true;
    }

    /** A condition that must answer on a client; refused naming an unknown type rather than "needs the server". */
    private static DataResult<Condition> clientCondition(final JsonElement json, final String where, final ReadEnv env) {
        if (json == null) return DataResult.error(() -> where + ": a Heddle condition is required");
        // knack:has asks what the stack carries, which is what this condition decides: it would ask itself forever
        if (names(json, "knack:has")) return DataResult.error(() -> where + ": knack:has asks a stack's knacks, which a tool type decides: it cannot be part of a tool type's condition");
        final DataResult<Condition> c = env.rules().condition(json);
        if (c.error().isPresent()) return DataResult.error(() -> where + ": " + c.error().get().message());
        if (!c.getOrThrow().answersOnClient()) {
            final Optional<ResourceLocation> unknown = unknownType(json, env);
            if (unknown.isPresent()) return DataResult.error(() -> where + ": no rule type " + unknown.get() + " is registered");
            final JsonElement type = json.isJsonObject() ? json.getAsJsonObject().get("type") : null;
            final String named = type == null ? "the condition" : type.getAsString();
            return DataResult.error(() -> where + ": " + named + " needs the server; a tool type's condition must answer on a client");
        }
        return c;
    }

    /** Whether the JSON names this rule type anywhere (walking nested objects and lists). */
    static boolean names(final JsonElement json, final String type) {
        if (json.isJsonArray()) {
            for (final JsonElement e : json.getAsJsonArray()) if (names(e, type)) return true;
            return false;
        }
        if (!json.isJsonObject()) return false;
        for (final Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
            if (e.getKey().equals("type") && e.getValue().isJsonPrimitive() && type.equals(e.getValue().getAsString())) return true;
            if (names(e.getValue(), type)) return true;
        }
        return false;
    }

    /** The first rule type named in the JSON (walking nested objects and lists) that nobody registered; a type without a
     *  namespace is Heddle's, as Heddle reads it. A {@code minecraft:} type is never a rule type (it is vanilla JSON held
     *  by a rule, such as an entity predicate inside {@code heddle:predicate}) and is skipped, so it is never named as an
     *  unknown rule type. */
    public static Optional<ResourceLocation> unknownType(final JsonElement json, final ReadEnv env) {
        if (json.isJsonArray()) {
            for (final JsonElement e : json.getAsJsonArray()) {
                final Optional<ResourceLocation> u = unknownType(e, env);
                if (u.isPresent()) return u;
            }
            return Optional.empty();
        }
        if (!json.isJsonObject()) return Optional.empty();
        final JsonObject o = json.getAsJsonObject();
        final JsonElement type = o.get("type");
        if (type != null && type.isJsonPrimitive() && type.getAsJsonPrimitive().isString()) {
            final String text = type.getAsString();
            final ResourceLocation t = ResourceLocation.tryParse(text.contains(":") ? text : "heddle:" + text);
            if (t != null && !t.getNamespace().equals("minecraft") && !env.ruleTypeKnown().test(t)) return Optional.of(t);
        }
        for (final Map.Entry<String, JsonElement> e : o.entrySet()) {
            if (e.getKey().equals("type")) continue;
            final Optional<ResourceLocation> u = unknownType(e.getValue(), env);
            if (u.isPresent()) return u;
        }
        return Optional.empty();
    }
}
