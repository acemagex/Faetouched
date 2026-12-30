package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.acemagex.haftandhelm.rule.HaftRules;
import dev.acemagex.haftandhelm.wear.PartWear;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Quantity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/** Reads one file of each kind, or refuses it. What only looks wrong is told to {@code warn}, and the file is kept. */
final class Readers {

    static final int MOST_PARTS = 16;

    private static final DataFormat PART = format("part");
    private static final DataFormat TOOL = format("tool");
    private static final DataFormat CAUSE = format("cause");
    private static final DataFormat MEND = format("mend");
    static final DataFormat PIECE = format("piece");
    static final DataFormat BUILD = format("build");
    static final DataFormat TRAIT = format("trait");

    /** What a part may lose to grinding where its file does not say. */
    private static final double CAN_LOSE = 0.5;
    /** The most that is added to an attribute, or taken off one. */
    static final double MOST_ADDED = 1024;
    /** The longest mend: a minute held, or that many strokes. */
    private static final int MOST_TAKEN = 1200;

    private Readers() {
    }

    private static DataFormat format(final String kind) {
        return DataFormat.builder(ResourceLocation.fromNamespaceAndPath("haftandhelm", kind), 1).build();
    }

    static Part part(final ResourceLocation id, final JsonElement json, final ReadEnv env) {
        final JsonObject o = Json.file(json, id, PART, List.of("format", "name", "states", "most", "can_lose"));
        final List<Part.State> states = new ArrayList<>();
        for (final JsonElement e : Json.several(o.get("states"))) {
            final String at = "states[" + states.size() + "]";
            final JsonObject s = Json.object(e, at);
            Json.onlyKeys(s, at, List.of("id", "name", "from", "fault", "symptoms"));
            final String name = Json.name(Json.text(s.get("id"), at + ".id"), at + ".id");
            final double from = Json.number(s.get("from"), at + ".from");
            if (states.isEmpty() && from != 0) throw new Json.Refusal(at + ".from: the first state begins at 0, not " + from);
            if (!states.isEmpty() && from <= states.getLast().from()) {
                throw new Json.Refusal(at + ".from: " + from + " is not past the state before it (" + states.getLast().from() + ")");
            }
            if (states.stream().anyMatch(x -> x.id().equals(name))) throw new Json.Refusal(at + ".id: a second state named \"" + name + "\"");
            states.add(new Part.State(name, Json.text(s.get("name"), at + ".name"), from, Json.yes(s.get("fault"), at + ".fault", false),
                    s.has("symptoms") ? symptoms(Json.some(s.get("symptoms"), at + ".symptoms"), at + ".symptoms", env) : Symptoms.NONE));
        }
        if (states.isEmpty()) throw new Json.Refusal("states: a list of at least one state");
        for (int i = 0; i < states.size(); i++) {
            final Symptoms s = states.get(i).symptoms();
            final String at = "states[" + i + "].symptoms";
            if (s.slips().isPresent()) other(states, s.slips().get().to(), at + ".slips.to", i, true);
            if (s.flies().isPresent()) other(states, s.flies().get().backTo(), at + ".flies.back_to", i, false);
        }
        final double most = Json.number(o.get("most"), "most");
        if (most < states.getLast().from() || most <= 0) {
            throw new Json.Refusal("most: " + most + " is less than where the last state begins (" + states.getLast().from() + "), so it would never be reached");
        }
        final double canLose = o.has("can_lose") ? Json.within(o.get("can_lose"), "can_lose", 0, PartWear.MOST_LOST) : CAN_LOSE;
        return new Part(id, Json.text(o.get("name"), "name"), states, most, canLose, o);
    }

    /** Refuses a state another names unless it is there, and on the side of that other it must be. */
    private static void other(final List<Part.State> states, final String name, final String at, final int from, final boolean later) {
        for (int i = 0; i < states.size(); i++) {
            if (states.get(i).id().equals(name) && (later ? i > from : i < from)) return;
        }
        throw new Json.Refusal(at + ": \"" + name + "\" is no " + (later ? "later" : "earlier") + " state of this part");
    }

    private static Symptoms symptoms(final JsonObject s, final String at, final ReadEnv env) {
        Json.onlyKeys(s, at, List.of("mining_speed", "damage", "protection", "attributes", "gap", "works", "rattle", "slips", "flies", "sound"));
        Optional<Symptoms.Gap> gap = Optional.empty();
        if (s.has("gap")) {
            final JsonObject g = Json.object(s.get("gap"), at + ".gap");
            Json.onlyKeys(g, at + ".gap", List.of("chance", "sound"));
            gap = Optional.of(new Symptoms.Gap(Json.within(g.get("chance"), at + ".gap.chance", 0, 1), sound(g, "sound", at + ".gap")));
        }
        Optional<Symptoms.Slip> slips = Optional.empty();
        if (s.has("slips")) {
            final JsonObject slip = Json.object(s.get("slips"), at + ".slips");
            Json.onlyKeys(slip, at + ".slips", List.of("chance", "to"));
            slips = Optional.of(new Symptoms.Slip(Json.within(slip.get("chance"), at + ".slips.chance", 0, 1), Json.text(slip.get("to"), at + ".slips.to")));
        }
        Optional<Symptoms.Flight> flies = Optional.empty();
        if (s.has("flies")) {
            final JsonObject flight = Json.object(s.get("flies"), at + ".flies");
            Json.onlyKeys(flight, at + ".flies", List.of("piece", "shows", "back_to"));
            final ResourceLocation shows = Json.id(flight.get("shows"), at + ".flies.shows");
            if (!env.itemExists().test(shows)) throw new Json.Refusal(at + ".flies.shows: no item " + shows + " exists");
            final Optional<String> piece = !flight.has("piece") ? Optional.empty() : Optional.of(Json.name(Json.text(flight.get("piece"), at + ".flies.piece"), at + ".flies.piece"));
            flies = Optional.of(new Symptoms.Flight(piece, shows, Json.text(flight.get("back_to"), at + ".flies.back_to")));
        }
        return new Symptoms(s.has("mining_speed") ? Json.within(s.get("mining_speed"), at + ".mining_speed", 0, 10) : 1,
                s.has("damage") ? Json.within(s.get("damage"), at + ".damage", 0, 10) : 1, s.has("protection") ? Json.within(s.get("protection"), at + ".protection", 0, 10) : 1,
                attributes(s, at + ".attributes", env), gap, Json.yes(s.get("works"), at + ".works", true), sound(s, "rattle", at), slips, flies, sound(s, "sound", at));
    }

    /** The key {@code attributes} of a piece or of a state's symptoms: what is added to each, by its ID. */
    static Map<ResourceLocation, Double> attributes(final JsonObject o, final String where, final ReadEnv env) {
        final Map<ResourceLocation, Double> out = new LinkedHashMap<>();
        if (!o.has("attributes")) return out;
        for (final Map.Entry<String, JsonElement> e : Json.some(o.get("attributes"), where).entrySet()) {
            out.put(attribute(e.getKey(), where, env), Json.within(e.getValue(), where + "." + e.getKey(), -MOST_ADDED, MOST_ADDED));
        }
        return out;
    }

    static ResourceLocation attribute(final String text, final String where, final ReadEnv env) {
        final ResourceLocation attribute = ResourceLocation.tryParse(text);
        if (attribute == null || !env.attributeExists().test(attribute)) throw new Json.Refusal(where + ": no attribute " + text + " exists");
        return attribute;
    }

    /** Kinds of damage by ID, and {@code #tags} of them. */
    static DamageMatch damage(final Collection<String> texts, final String where, final ReadEnv env) {
        final Set<ResourceLocation> types = new LinkedHashSet<>();
        final Set<TagKey<DamageType>> tags = new LinkedHashSet<>();
        for (final String text : texts) {
            final ResourceLocation id = Json.id(new JsonPrimitive(text.startsWith("#") ? text.substring(1) : text), where);
            if (text.startsWith("#")) tags.add(TagKey.create(Registries.DAMAGE_TYPE, id));
            else if (!env.damageExists().test(id)) throw new Json.Refusal(where + ": no damage type " + id + " exists");
            else types.add(id);
        }
        return new DamageMatch(types, tags);
    }

    static Optional<ResourceLocation> sound(final JsonObject o, final String key, final String at) {
        return o.has(key) ? Optional.of(Json.id(o.get(key), at.isEmpty() ? key : at + "." + key)) : Optional.empty();
    }

    static Tool tool(final ResourceLocation id, final JsonElement json, final Map<ResourceLocation, Part> parts, final ReadEnv env, final Consumer<String> warn) {
        final JsonObject o = Json.file(json, id, TOOL, List.of("format", "items", "parts", "abilities"));
        final List<ResourceLocation> items = new ArrayList<>();
        for (final JsonElement e : Json.several(o.get("items"))) {
            final ResourceLocation item = Json.id(e, "items");
            if (!env.itemExists().test(item)) throw new Json.Refusal("items: no item " + item + " exists");
            if (!env.itemWears().test(item)) {
                warn.accept("items: " + item + " is neither a WearingItem nor a WearingArmor of dev.acemagex.haftandhelm.api.item, so its parts never wear");
            }
            items.add(item);
        }
        if (items.isEmpty()) throw new Json.Refusal("items: at least one item");

        final Map<String, Part> own = places(o, parts);
        final Set<String> abilities = new LinkedHashSet<>();
        for (final JsonElement e : Json.several(o.get("abilities"))) {
            final String ability = Json.text(e, "abilities");
            if (!env.abilityExists().test(ability)) warn.accept("abilities: nothing in the game asks for an ability \"" + ability + "\"");
            abilities.add(ability);
        }
        return new Tool(id, items, own, abilities, o);
    }

    /** The key {@code parts} of a tool or a piece: each part file by the place it has. */
    static Map<String, Part> places(final JsonObject o, final Map<ResourceLocation, Part> parts) {
        final Map<String, Part> out = new LinkedHashMap<>();
        for (final Map.Entry<String, JsonElement> e : Json.object(o.get("parts"), "parts").entrySet()) {
            final String place = Json.name(e.getKey(), "parts");
            final ResourceLocation part = Json.id(e.getValue(), "parts." + place);
            if (!parts.containsKey(part)) throw new Json.Refusal("parts." + place + ": no part file " + part + " was loaded");
            out.put(place, parts.get(part));
        }
        if (out.isEmpty() || out.size() > MOST_PARTS) throw new Json.Refusal("parts: 1 to " + MOST_PARTS + " parts, not " + out.size());
        return out;
    }

    /** Item IDs and {@code #tags}, one or a list; empty when the key is absent. */
    static ItemMatch match(@Nullable final JsonElement json, final String where, final ReadEnv env) {
        final Set<ResourceLocation> items = new LinkedHashSet<>();
        final Set<TagKey<Item>> tags = new LinkedHashSet<>();
        for (final JsonElement e : Json.several(json)) {
            final String text = Json.text(e, where);
            final ResourceLocation item = Json.id(new JsonPrimitive(text.startsWith("#") ? text.substring(1) : text), where);
            if (text.startsWith("#")) tags.add(TagKey.create(Registries.ITEM, item));
            else if (!env.itemExists().test(item)) throw new Json.Refusal(where + ": no item " + item + " exists");
            else items.add(item);
        }
        return new ItemMatch(items, tags);
    }

    static Mend mend(final ResourceLocation id, final JsonElement json, final Map<ResourceLocation, Part> parts, final ReadEnv env, final Consumer<String> warn) {
        final JsonObject o = Json.file(json, id, MEND, List.of("format", "name", "where", "parts", "with", "to", "at_least", "takes", "uses", "dulls", "grinds", "mark", "sound"));
        final Map<String, Mend.Where> places = Arrays.stream(Mend.Where.values()).collect(Collectors.toMap(Mend.Where::key, x -> x));
        final String in = Json.text(o.get("where"), "where");
        if (!places.containsKey(in)) throw new Json.Refusal("where: \"" + in + "\" is not " + Json.among(places.keySet()));
        final Mend.Where where = places.get(in);

        final String to = Json.text(o.get("to"), "to");
        final Optional<String> atLeast = o.has("at_least") ? Optional.of(Json.text(o.get("at_least"), "at_least")) : Optional.empty();
        final Set<ResourceLocation> mends = new LinkedHashSet<>();
        for (final JsonElement e : Json.several(o.get("parts"))) {
            final ResourceLocation part = Json.id(e, "parts");
            if (!parts.containsKey(part)) {
                warn.accept("parts: no part file " + part + " was loaded");
                continue;
            }
            final OptionalInt end = parts.get(part).indexOf(to);
            if (end.isEmpty()) throw new Json.Refusal("to: the part " + part + " has no state \"" + to + "\"");
            if (atLeast.isPresent() && parts.get(part).indexOf(atLeast.get()).orElse(-1) <= end.getAsInt()) {
                throw new Json.Refusal("at_least: \"" + atLeast.get() + "\" is no state of the part " + part + " past \"" + to + "\"");
            }
            mends.add(part);
        }
        if (mends.isEmpty()) throw new Json.Refusal("parts: at least one part file that was loaded");

        final ItemMatch with = match(o.get("with"), "with", env);
        final boolean bare = with.isEmpty();
        if (bare && where == Mend.Where.BENCH) throw new Json.Refusal("with: a mend at a bench is done with something: an empty hand takes the tool back");
        final int uses = o.has("uses") ? Json.whole(o.get("uses"), "uses", 0, 64) : 0;
        final int dulls = o.has("dulls") ? Json.whole(o.get("dulls"), "dulls", 0, 10_000) : 0;
        if (bare && uses + dulls > 0) throw new Json.Refusal("with: missing, so there is nothing \"uses\" or \"dulls\" could take from");

        Optional<Mend.Mark> mark = Optional.empty();
        if (o.has("mark")) {
            final JsonObject m = Json.object(o.get("mark"), "mark");
            Json.onlyKeys(m, "mark", List.of("id", "name"));
            mark = Optional.of(new Mend.Mark(Json.name(Json.text(m.get("id"), "mark.id"), "mark.id"), Json.text(m.get("name"), "mark.name")));
        }
        return new Mend(id, Json.text(o.get("name"), "name"), where, mends, bare ? Optional.empty() : Optional.of(with), to, atLeast,
                Json.whole(o.get("takes"), "takes", 1, MOST_TAKEN), uses, dulls, o.has("grinds") ? Json.within(o.get("grinds"), "grinds", 0, 1) : 0, mark, sound(o, "sound", ""), o);
    }

    static Cause cause(final ResourceLocation id, final JsonElement json, final Map<ResourceLocation, Tool> tools, final Collection<Piece> pieces, final ReadEnv env,
            final Consumer<String> warn) {
        final JsonObject o = Json.file(json, id, CAUSE, List.of("format", "on", "tools", "by", "when", "wear"));
        final Map<String, Cause.On> events = Arrays.stream(Cause.On.values()).collect(Collectors.toMap(Cause.On::key, x -> x));
        final String on = Json.text(o.get("on"), "on");
        if (!events.containsKey(on)) throw new Json.Refusal("on: \"" + on + "\" is not " + Json.among(events.keySet()));
        final Cause.On event = events.get(on);

        final Set<ResourceLocation> about = new LinkedHashSet<>();
        for (final JsonElement e : Json.several(o.get("tools"))) {
            final ResourceLocation tool = Json.id(e, "tools");
            if (tools.containsKey(tool)) about.add(tool);
            else warn.accept("tools: no tool file " + tool + " was loaded");
        }
        if (o.has("tools") && about.isEmpty()) throw new Json.Refusal("tools: at least one tool file that was loaded; leave the key out for every tool");
        for (final ResourceLocation tool : about) {
            if (tools.get(tool).items().stream().noneMatch(i -> env.itemIsWorn().test(i) == event.isWorn()) && event != Cause.On.DAMAGE) {
                warn.accept("tools: " + tool + (event.isWorn() ? " is worn by nobody" : " is worn, not used") + ", so nothing is ever \"" + on + "\" to it");
            }
        }

        Optional<DamageMatch> by = Optional.empty();
        if (o.has("by")) {
            if (event != Cause.On.STRUCK) throw new Json.Refusal("by: only a cause on \"struck\" has a kind of damage");
            final List<String> kinds = new ArrayList<>();
            for (final JsonElement e : Json.several(o.get("by"))) kinds.add(Json.text(e, "by"));
            if (kinds.isEmpty()) throw new Json.Refusal("by: at least one damage type or tag; leave the key out for every blow");
            by = Optional.of(damage(kinds, "by", env));
        }
        final Optional<Condition> when = o.has("when") ? Optional.of(Json.ok(env.rules().condition(o.get("when")), "when: ")) : Optional.empty();
        // a piece may bring any tool a part, so what one brings is never told as missing
        final List<Map<String, Part>> its = Stream.concat(tools.values().stream().filter(t -> about.isEmpty() || about.contains(t.id())).map(Tool::parts), pieces.stream().map(Piece::parts)).toList();
        final Map<String, Quantity> wear = new LinkedHashMap<>();
        for (final Map.Entry<String, JsonElement> e : Json.object(o.get("wear"), "wear").entrySet()) {
            final String place = Json.name(e.getKey(), "wear");
            wear.put(place, Json.ok(env.rules().quantity(e.getValue()), "wear." + place + ": "));
            if (its.stream().noneMatch(parts -> parts.containsKey(place))) warn.accept("wear." + place + ": no tool it is about has a part there");
        }
        if (wear.isEmpty()) throw new Json.Refusal("wear: at least one part to wear");
        askedStates(o.get("when"), its, warn);
        askedStates(o.get("wear"), its, warn);
        return new Cause(id, event, about, by, when, wear);
    }

    /** Warns of each {@code haftandhelm:part_state} anywhere in these rules that none of these tools could ever answer yes to. */
    private static void askedStates(final JsonElement rule, final List<Map<String, Part>> tools, final Consumer<String> warn) {
        states(rule).forEach(o -> {
            if (o.get("part") instanceof JsonPrimitive place && o.get("at_least") instanceof JsonPrimitive state
                    && tools.stream().map(parts -> parts.get(place.getAsString())).noneMatch(p -> p != null && p.indexOf(state.getAsString()).isPresent())) {
                warn.accept("part_state: no tool it is about has a part " + place + " with a state " + state + ", so it never holds");
            }
        });
    }

    /** Each {@code haftandhelm:part_state} anywhere in this rule. */
    static Stream<JsonObject> states(final JsonElement rule) {
        if (rule instanceof JsonArray list) return list.asList().stream().flatMap(Readers::states);
        if (!(rule instanceof JsonObject o)) return Stream.empty();
        final boolean is = o.get("type") instanceof JsonPrimitive type && type.getAsString().equals(HaftRules.PART_STATE.toString());
        return Stream.concat(is ? Stream.of(o) : Stream.empty(), o.entrySet().stream().flatMap(e -> states(e.getValue())));
    }
}
