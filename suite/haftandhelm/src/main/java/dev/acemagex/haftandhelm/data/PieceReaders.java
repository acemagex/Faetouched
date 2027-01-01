package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/** Reads the files of what tools are made from and of what their pieces have about them, as {@link Readers} reads the rest. */
final class PieceReaders {

    /** The most places one tool has, which is as many as its parts at most. */
    static final int MOST_PIECES = Readers.MOST_PARTS;

    /** The most that a piece does to whoever strikes its wearer. */
    private static final double MOST_PRICKED = 1024;

    /** The least and the most that a trait multiplies a part's life by: never 0, which would be no life at all. */
    private static final double LEAST_LASTS = 0.01;
    private static final double MOST_TIMES = 100;

    /** What a trait can give, of which it gives one at least. */
    private static final List<String> GIVES = List.of("attributes", "against", "pricks", "lasts", "mining_speed", "damage");

    private PieceReaders() {
    }

    static Piece piece(final ResourceLocation id, final JsonElement json, final Map<ResourceLocation, Part> parts, final ReadEnv env) {
        final JsonObject o = Json.file(json, id, Readers.PIECE, List.of("format", "items", "place", "shape", "parts", "mining_speed", "too_hard", "attributes", "against", "pricks", "out_with", "sound"));
        final ItemMatch items = Readers.match(o.get("items"), "items", env);
        if (items.isEmpty()) throw new Json.Refusal("items: at least one item or tag");

        final Map<String, Part> brings = new LinkedHashMap<>();
        if (o.has("parts")) Readers.places(o, parts).forEach(brings::put);
        Optional<TagKey<Block>> tooHard = Optional.empty();
        if (o.has("too_hard")) {
            final String tag = Json.text(o.get("too_hard"), "too_hard");
            final ResourceLocation blocks = tag.startsWith("#") ? ResourceLocation.tryParse(tag.substring(1)) : null;
            if (blocks == null) throw new Json.Refusal("too_hard: \"" + tag + "\" is no block tag: # and its ID");
            tooHard = Optional.of(TagKey.create(Registries.BLOCK, blocks));
        }
        final List<Piece.Against> against = new ArrayList<>();
        if (o.has("against")) {
            for (final Map.Entry<String, JsonElement> e : Json.some(o.get("against"), "against").entrySet()) {
                against.add(new Piece.Against(Readers.damage(List.of(e.getKey()), "against", env), Json.within(e.getValue(), "against." + e.getKey(), 0, 1)));
            }
        }
        final ItemMatch out = Readers.match(o.get("out_with"), "out_with", env);
        return new Piece(id, items, Json.name(Json.text(o.get("place"), "place"), "place"), Json.name(Json.text(o.get("shape"), "shape"), "shape"), brings,
                o.has("mining_speed") ? Json.within(o.get("mining_speed"), "mining_speed", 0, 100) : 1, tooHard, Readers.attributes(o, "attributes", env), against,
                o.has("pricks") ? Json.within(o.get("pricks"), "pricks", 0, MOST_PRICKED) : 0, out.isEmpty() ? Optional.empty() : Optional.of(out), Readers.sound(o, "sound", ""), o);
    }

    static Trait trait(final ResourceLocation id, final JsonElement json, final Collection<Piece> pieces, final ReadEnv env, final Consumer<String> warn) {
        final JsonObject o = Json.file(json, id, Readers.TRAIT, List.of("format", "name", "places", "when", "attributes", "against", "pricks", "lasts", "mining_speed", "damage"));
        if (GIVES.stream().noneMatch(o::has)) throw new Json.Refusal("it gives nothing: one of " + String.join(", ", GIVES));
        final Set<String> places = new LinkedHashSet<>();
        for (final JsonElement e : Json.several(o.get("places"))) {
            final String place = Json.name(Json.text(e, "places"), "places");
            if (pieces.stream().noneMatch(p -> p.place().equals(place))) warn.accept("places: no piece file has the place \"" + place + "\"");
            places.add(place);
        }
        if (o.has("places") && places.isEmpty()) throw new Json.Refusal("places: at least one place; leave the key out for every place");

        if (!o.has("when")) throw new Json.Refusal("when: missing; a trait of every such item is better said in its piece file");
        noState("when", o.get("when"));
        final Condition when = Json.ok(env.rules().condition(o.get("when")), "when: ");
        alone("when", when.answersOnClient(), when.readsStackAlone());
        final Map<ResourceLocation, Quantity> attributes = new LinkedHashMap<>();
        if (o.has("attributes")) {
            for (final Map.Entry<String, JsonElement> e : Json.some(o.get("attributes"), "attributes").entrySet()) {
                attributes.put(Readers.attribute(e.getKey(), "attributes", env), amount(e.getValue(), "attributes." + e.getKey(), -Readers.MOST_ADDED, Readers.MOST_ADDED, env));
            }
        }
        final List<Trait.Against> against = new ArrayList<>();
        if (o.has("against")) {
            for (final Map.Entry<String, JsonElement> e : Json.some(o.get("against"), "against").entrySet()) {
                against.add(new Trait.Against(Readers.damage(List.of(e.getKey()), "against", env), amount(e.getValue(), "against." + e.getKey(), 0, 1, env)));
            }
        }
        final Optional<Quantity> pricks = o.has("pricks") ? Optional.of(amount(o.get("pricks"), "pricks", 0, MOST_PRICKED, env)) : Optional.empty();
        final Map<String, Quantity> lasts = new LinkedHashMap<>();
        if (o.has("lasts")) {
            for (final Map.Entry<String, JsonElement> e : Json.some(o.get("lasts"), "lasts").entrySet()) {
                lasts.put(Json.name(e.getKey(), "lasts"), amount(e.getValue(), "lasts." + e.getKey(), LEAST_LASTS, MOST_TIMES, env));
            }
        }
        final Optional<Quantity> speed = o.has("mining_speed") ? Optional.of(amount(o.get("mining_speed"), "mining_speed", 0, MOST_TIMES, env)) : Optional.empty();
        final Optional<Quantity> damage = o.has("damage") ? Optional.of(amount(o.get("damage"), "damage", 0, MOST_TIMES, env)) : Optional.empty();
        return new Trait(id, Json.text(o.get("name"), "name"), places, when, attributes, against, pricks, lasts, speed, damage, o);
    }

    /** Refuses a rule that asks how worn a part of the piece is: a piece is no tool, so it would never hold. */
    private static void noState(final String where, final JsonElement rule) {
        if (Readers.states(rule).findAny().isPresent()) throw new Json.Refusal(where + ": a piece is no tool and has no part that part_state could ask about");
    }

    /** A number within these, or a Heddle quantity, whose answers are held within them. */
    private static Quantity amount(final JsonElement json, final String where, final double least, final double most, final ReadEnv env) {
        if (json.isJsonPrimitive()) Json.within(json, where, least, most);
        noState(where, json);
        final Quantity asked = Json.ok(env.rules().quantity(json), where + ": ");
        alone(where, asked.answersOnClient(), asked.readsStackAlone());
        return new Quantity() {
            @Override
            public double value(final RuleContext ctx) {
                return Math.clamp(asked.value(ctx), least, most);
            }

            @Override
            public JsonElement source() {
                return asked.source();
            }
        };
    }

    /**
     * Refuses a rule that could answer differently for the same stack. The game counts what a stack gives a body as it is put on,
     * and asks again to take it off; and the tooltip asks on a client.
     */
    private static void alone(final String where, final boolean onClient, final boolean stackAlone) {
        if (!onClient) throw new Json.Refusal(where + ": it needs the server, or a rule type in it is not there; a trait is asked on a client too");
        if (!stackAlone) throw new Json.Refusal(where + ": it reads more than the piece's own stack; where a rule could read several things, have it name the item (\"carrier\": \"item\")");
    }

    static Build build(final ResourceLocation id, final JsonElement json, final Collection<Tool> tools, final Collection<Piece> pieces, final Collection<Build> before,
            final ReadEnv env, final Consumer<String> warn) {
        final JsonObject o = Json.file(json, id, Readers.BUILD, List.of("format", "of", "may_have", "makes", "components"));
        final Map<String, Set<String>> of = shapes(o, "of", pieces, warn);
        if (of.isEmpty()) throw new Json.Refusal("of: at least one place");
        final Map<String, Set<String>> mayHave = o.has("may_have") ? shapes(o, "may_have", pieces, warn) : Map.of();
        for (final String place : mayHave.keySet()) if (of.containsKey(place)) throw new Json.Refusal("may_have: \"" + place + "\" is already in \"of\"");
        if (of.size() + mayHave.size() > MOST_PIECES) throw new Json.Refusal("of: at most " + MOST_PIECES + " places, with those it may have");

        final ResourceLocation makes = Json.id(o.get("makes"), "makes");
        if (!env.itemExists().test(makes)) throw new Json.Refusal("makes: no item " + makes + " exists");
        if (!env.itemWears().test(makes)) throw new Json.Refusal("makes: " + makes + " is neither a WearingItem nor a WearingArmor of dev.acemagex.haftandhelm.api.item, so it would be no tool of parts");
        if (tools.stream().noneMatch(t -> t.items().contains(makes))) throw new Json.Refusal("makes: no tool file names " + makes + ", so nothing would say what it can do");

        pieces.stream().filter(p -> p.items().items().contains(makes)).findFirst().ifPresent(p -> {
            throw new Json.Refusal("makes: " + makes + " is a piece itself, by the piece file " + p.id() + ", and a tool that was put together is no piece of another");
        });

        final DataComponentPatch components = !o.has("components") ? DataComponentPatch.EMPTY
                : Json.ok(DataComponentPatch.CODEC.parse(env.rules().registries().createSerializationContext(JsonOps.INSTANCE), o.get("components")), "components: ");
        final Build out = new Build(id, of, mayHave, makes, components, o);
        before.stream().filter(out::clashes).findFirst().ifPresent(b -> {
            throw new Json.Refusal("of: the same pieces could be the build " + b.id());
        });
        return out;
    }

    private static Map<String, Set<String>> shapes(final JsonObject o, final String key, final Collection<Piece> pieces, final Consumer<String> warn) {
        final Map<String, Set<String>> out = new LinkedHashMap<>();
        for (final Map.Entry<String, JsonElement> e : Json.object(o.get(key), key).entrySet()) {
            final String place = Json.name(e.getKey(), key);
            final Set<String> shapes = new LinkedHashSet<>();
            for (final JsonElement s : Json.several(e.getValue())) {
                final String shape = Json.name(Json.text(s, key + "." + place), key + "." + place);
                if (pieces.stream().noneMatch(p -> p.place().equals(place) && p.shape().equals(shape))) warn.accept(key + "." + place + ": no piece file has the shape \"" + shape + "\" there");
                shapes.add(shape);
            }
            if (shapes.isEmpty()) throw new Json.Refusal(key + "." + place + ": at least one shape");
            out.put(place, shapes);
        }
        return out;
    }
}
