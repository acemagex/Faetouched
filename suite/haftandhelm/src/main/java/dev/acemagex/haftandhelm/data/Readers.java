package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.acemagex.haftandhelm.rule.HaftRules;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.Quantity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;

/** Reads one file of each kind, or refuses it. What only looks wrong is told to {@code warn}, and the file is kept. */
final class Readers {

    static final int MOST_PARTS = 16;

    private static final DataFormat PART = format("part");
    private static final DataFormat TOOL = format("tool");
    private static final DataFormat CAUSE = format("cause");

    private Readers() {
    }

    private static DataFormat format(final String kind) {
        return DataFormat.builder(ResourceLocation.fromNamespaceAndPath("haftandhelm", kind), 1).build();
    }

    static Part part(final ResourceLocation id, final JsonElement json) {
        final JsonObject o = Json.file(json, id, PART, List.of("format", "name", "states", "most"));
        final List<Part.State> states = new ArrayList<>();
        for (final JsonElement e : Json.several(o.get("states"))) {
            final String at = "states[" + states.size() + "]";
            final JsonObject s = Json.object(e, at);
            Json.onlyKeys(s, at, List.of("id", "name", "from", "fault"));
            final String name = Json.name(Json.text(s.get("id"), at + ".id"), at + ".id");
            final double from = Json.number(s.get("from"), at + ".from");
            if (states.isEmpty() && from != 0) throw new Json.Refusal(at + ".from: the first state begins at 0, not " + from);
            if (!states.isEmpty() && from <= states.getLast().from()) {
                throw new Json.Refusal(at + ".from: " + from + " is not past the state before it (" + states.getLast().from() + ")");
            }
            if (states.stream().anyMatch(x -> x.id().equals(name))) throw new Json.Refusal(at + ".id: a second state named \"" + name + "\"");
            states.add(new Part.State(name, Json.text(s.get("name"), at + ".name"), from, Json.yes(s.get("fault"), at + ".fault")));
        }
        if (states.isEmpty()) throw new Json.Refusal("states: a list of at least one state");
        final double most = Json.number(o.get("most"), "most");
        if (most < states.getLast().from() || most <= 0) {
            throw new Json.Refusal("most: " + most + " is less than where the last state begins (" + states.getLast().from() + "), so it would never be reached");
        }
        return new Part(id, Json.text(o.get("name"), "name"), states, most, o);
    }

    static Tool tool(final ResourceLocation id, final JsonElement json, final Map<ResourceLocation, Part> parts, final ReadEnv env, final Consumer<String> warn) {
        final JsonObject o = Json.file(json, id, TOOL, List.of("format", "items", "parts", "abilities"));
        final List<ResourceLocation> items = new ArrayList<>();
        for (final JsonElement e : Json.several(o.get("items"))) {
            final ResourceLocation item = Json.id(e, "items");
            if (!env.itemExists().test(item)) throw new Json.Refusal("items: no item " + item + " exists");
            if (!env.itemWears().test(item)) {
                warn.accept("items: " + item + " is not of the class dev.acemagex.haftandhelm.api.item.WearingItem, so its parts never wear");
            }
            items.add(item);
        }
        if (items.isEmpty()) throw new Json.Refusal("items: at least one item");

        final Map<String, Part> own = new LinkedHashMap<>();
        for (final Map.Entry<String, JsonElement> e : Json.object(o.get("parts"), "parts").entrySet()) {
            final String place = Json.name(e.getKey(), "parts");
            final ResourceLocation part = Json.id(e.getValue(), "parts." + place);
            if (!parts.containsKey(part)) throw new Json.Refusal("parts." + place + ": no part file " + part + " was loaded");
            own.put(place, parts.get(part));
        }
        if (own.isEmpty() || own.size() > MOST_PARTS) throw new Json.Refusal("parts: 1 to " + MOST_PARTS + " parts, not " + own.size());

        final Set<String> abilities = new LinkedHashSet<>();
        for (final JsonElement e : Json.several(o.get("abilities"))) {
            final String ability = Json.text(e, "abilities");
            if (!env.abilityExists().test(ability)) warn.accept("abilities: nothing in the game asks for an ability \"" + ability + "\"");
            abilities.add(ability);
        }
        return new Tool(id, items, own, abilities, o);
    }

    static Cause cause(final ResourceLocation id, final JsonElement json, final Map<ResourceLocation, Tool> tools, final ReadEnv env, final Consumer<String> warn) {
        final JsonObject o = Json.file(json, id, CAUSE, List.of("format", "on", "tools", "when", "wear"));
        final Map<String, Cause.On> events = Arrays.stream(Cause.On.values()).collect(Collectors.toMap(Cause.On::key, x -> x));
        final String on = Json.text(o.get("on"), "on");
        if (!events.containsKey(on)) throw new Json.Refusal("on: \"" + on + "\" is not " + Json.among(events.keySet()));

        final Set<ResourceLocation> about = new LinkedHashSet<>();
        for (final JsonElement e : Json.several(o.get("tools"))) {
            final ResourceLocation tool = Json.id(e, "tools");
            if (tools.containsKey(tool)) about.add(tool);
            else warn.accept("tools: no tool file " + tool + " was loaded");
        }
        if (o.has("tools") && about.isEmpty()) throw new Json.Refusal("tools: at least one tool file that was loaded; leave the key out for every tool");

        final Optional<Condition> when = o.has("when") ? Optional.of(Json.ok(env.rules().condition(o.get("when")), "when: ")) : Optional.empty();
        final List<Tool> its = tools.values().stream().filter(t -> about.isEmpty() || about.contains(t.id())).toList();
        final Map<String, Quantity> wear = new LinkedHashMap<>();
        for (final Map.Entry<String, JsonElement> e : Json.object(o.get("wear"), "wear").entrySet()) {
            final String place = Json.name(e.getKey(), "wear");
            wear.put(place, Json.ok(env.rules().quantity(e.getValue()), "wear." + place + ": "));
            if (its.stream().noneMatch(t -> t.parts().containsKey(place))) warn.accept("wear." + place + ": no tool it is about has a part there");
        }
        if (wear.isEmpty()) throw new Json.Refusal("wear: at least one part to wear");
        askedStates(o.get("when"), its, warn);
        askedStates(o.get("wear"), its, warn);
        return new Cause(id, events.get(on), about, when, wear);
    }

    /** Warns of each {@code haftandhelm:part_state} anywhere in these rules that none of these tools could ever answer yes to. */
    private static void askedStates(final JsonElement rule, final List<Tool> tools, final Consumer<String> warn) {
        if (rule instanceof JsonArray list) list.forEach(e -> askedStates(e, tools, warn));
        if (!(rule instanceof JsonObject o)) return;
        if (o.get("type") instanceof JsonPrimitive type && type.getAsString().equals(HaftRules.PART_STATE.toString())
                && o.get("part") instanceof JsonPrimitive place && o.get("at_least") instanceof JsonPrimitive state
                && tools.stream().map(t -> t.parts().get(place.getAsString())).noneMatch(p -> p != null && p.indexOf(state.getAsString()).isPresent())) {
            warn.accept("part_state: no tool it is about has a part " + place + " with a state " + state + ", so it never holds");
        }
        o.entrySet().forEach(e -> askedStates(e.getValue(), tools, warn));
    }
}
