package dev.acemagex.heddle.effect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.heddle.effect.Reading.Refused;
import dev.acemagex.heddle.effect.Reading.Span;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * One layer of an effect: what is drawn (sprites of the particle atlas, a vanilla particle or a Photon effect), when within
 * its moment, how many, from what shape, how they move and how they look over their life. Distances are blocks, times are
 * ticks, and speeds are blocks a second. Internal.
 */
public record EffectLayer(What what, int start, int length, int burst, int every, EffectCurve rate, Span life, Shape shape, float radius,
                          Span speed, float push, float lift, float drag, float swirl, EffectCurve size, float vary, EffectColours colour,
                          EffectCurve opacity, Span spin, float stretch, Facing facing, boolean glow, boolean follow) {

    /** What a layer draws. */
    public sealed interface What {
        /** Sprites of the particle atlas, by their IDs ({@code textures/particle/<path>.png}): one, or several shown one after another over a life. */
        record Sprites(List<ResourceLocation> frames) implements What { }

        /** A vanilla particle, its options as JSON: read by the game's own codec when first played.
         *  @param coloured whether the layer names a colour, which a dust then takes */
        record Vanilla(JsonObject options, boolean coloured) implements What { }

        /** A Photon effect, started with the layer and let go at its end.
         *  @param coloured whether the layer names a colour; without one the effect keeps its own */
        record Photon(ResourceLocation fx, boolean coloured) implements What { }
    }

    /** Where in the layer's space a sprite begins. */
    public enum Shape { POINT, BALL, SPHERE, DISC, RING }

    /** Which way a sprite faces: the eye, or flat across the effect's direction. */
    public enum Facing { CAMERA, FLAT }

    /** The most sprites one layer has at a time. */
    public static final int MAX_SPRITES = 512;
    /** How long a layer that lets sprites go steadily does so in a moment that does not last by itself. */
    public static final int USUAL_LENGTH = 10;
    static final int MAX_DEPTH = 4;

    static final Set<String> KEYS = Set.of("from", "sprite", "particle", "photon", "start", "length", "burst", "every", "rate", "life",
            "shape", "radius", "speed", "push", "lift", "drag", "swirl", "size", "vary", "colour", "opacity", "spin", "stretch", "facing", "glow", "follow", "note");
    private static final List<String> WHATS = List.of("sprite", "particle", "photon");
    private static final ResourceLocation USUAL_SPRITE = ResourceLocation.withDefaultNamespace("glow");

    /** For how many ticks it lets sprites go, in a moment that lasts {@code run} ticks (below 1: that does not last by itself). */
    public int ticks(final int run) {
        if (length > 0) return length;
        return run > 0 ? Math.max(1, run - start) : USUAL_LENGTH;
    }

    /** The longest a sprite of it is there, in ticks. */
    public float longest() {
        return life.most();
    }

    /** The most sprites it can have at a time, in a moment that lasts {@code run} ticks; 0 for a Photon effect, which counts its own. */
    public int peak(final int run) {
        if (what instanceof What.Photon) return 0;
        final int lets = ticks(run);
        // what is let go within one life is there at once
        final int span = Math.min(lets, (int) Math.ceil(life.most()));
        final int bursts = every > 0 ? 1 + (span - 1) / every : 1;
        final double n = (double) burst * bursts + Math.ceil(rate.most() / 20.0 * span);
        return (int) Math.min(MAX_SPRITES, n);
    }

    /** How many square blocks of sprite are blended over one another at its peak: what costs the graphics card. */
    public double cover(final int run) {
        return what instanceof What.Sprites ? peak(run) * (double) size.meanSquare() : 0;
    }

    /**
     * A layer as written, on top of the layer it is made {@code from}, if any.
     *
     * @param library the layer files by ID, for {@code from}
     */
    static EffectLayer read(final JsonElement json, final Map<ResourceLocation, JsonElement> library) {
        return build(settled(json, library, new HashSet<>()));
    }

    /** Its keys over those of the layer it is made from, and so on down. */
    private static JsonObject settled(final JsonElement json, final Map<ResourceLocation, JsonElement> library, final Set<ResourceLocation> seen) {
        final JsonObject own = Reading.object(json, "a layer", KEYS);
        if (own.has("note")) Reading.text(own.get("note"), "note");
        if (!own.has("from")) return own;
        final ResourceLocation id = Reading.id(own.get("from"), "from");
        if (!seen.add(id)) throw new Refused("the layer " + id + " is made from itself");
        if (seen.size() > MAX_DEPTH) throw new Refused("a layer is made from a layer at most " + MAX_DEPTH + " deep");
        final JsonElement base = library.get(id);
        if (base == null) throw new Refused("there is no layer " + id + " (assets/" + id.getNamespace() + "/heddle_layers/" + id.getPath() + ".json)");
        final JsonObject out;
        try {
            out = settled(base, library, seen).deepCopy();
        } catch (final Refused e) {
            throw new Refused("in the layer " + id + ": " + e.getMessage());
        }
        // a layer that draws something else than the one it is made from draws only that
        if (WHATS.stream().anyMatch(own::has)) WHATS.forEach(out::remove);
        for (final Map.Entry<String, JsonElement> e : own.entrySet()) out.add(e.getKey(), e.getValue());
        out.remove("from");
        return out;
    }

    private static EffectLayer build(final JsonObject o) {
        final What what = what(o);
        final int burst = Reading.whole(o, "burst", 0, 0, MAX_SPRITES);
        final EffectCurve rate = EffectCurve.read(o, "rate", EffectCurve.level(0), 0, 2000);
        final int every = Reading.whole(o, "every", 0, 0, 1200);
        if (!(what instanceof What.Photon) && burst == 0 && rate.most() <= 0) throw new Refused("a layer lets something go: give it a burst, a rate or both");
        if (every > 0 && burst == 0) throw new Refused("every repeats the burst, and there is none");
        final Span life = Reading.span(o, "life", new Span(10, 10), 1, 400);
        return new EffectLayer(what, Reading.whole(o, "start", 0, 0, 1200), Reading.whole(o, "length", 0, 0, 12_000), burst, every, rate, life,
                Reading.word(o, "shape", Shape.POINT, Shape.values()), Reading.number(o, "radius", 0.25F, 0, 16),
                Reading.span(o, "speed", new Span(0, 0), -40, 40), Reading.number(o, "push", 0, -40, 40), Reading.number(o, "lift", 0, -40, 40),
                Reading.number(o, "drag", 0, 0, 1), Reading.number(o, "swirl", 0, -3600, 3600),
                EffectCurve.read(o, "size", EffectCurve.level(0.2F), 0, 16), Reading.number(o, "vary", 0, 0, 1),
                EffectColours.read(o, "colour", EffectColours.GEM), EffectCurve.read(o, "opacity", EffectCurve.level(1), 0, 1),
                Reading.span(o, "spin", new Span(0, 0), -3600, 3600), Reading.number(o, "stretch", 0, 0, 1),
                Reading.word(o, "facing", Facing.CAMERA, Facing.values()), Reading.flag(o, "glow", true), Reading.flag(o, "follow", false));
    }

    private static What what(final JsonObject o) {
        final List<String> given = WHATS.stream().filter(o::has).toList();
        if (given.size() > 1) throw new Refused("a layer draws one thing: a sprite, a particle or a photon effect, not " + String.join(" and ", given));
        if (given.isEmpty()) return new What.Sprites(List.of(USUAL_SPRITE));
        final JsonElement json = o.get(given.get(0));
        return switch (given.get(0)) {
            case "photon" -> new What.Photon(Reading.id(json, "photon"), o.has("colour"));
            case "particle" -> {
                if (!(json instanceof JsonObject p) || !p.has("type")) throw new Refused("particle is vanilla's own options, with a type: { \"type\": \"minecraft:flame\" }");
                yield new What.Vanilla(p.deepCopy(), o.has("colour"));
            }
            default -> {
                if (!(json instanceof JsonArray a)) yield new What.Sprites(List.of(Reading.id(json, "sprite")));
                if (a.isEmpty() || a.size() > 32) throw new Refused("sprite as a list has 1 to 32 IDs, not " + a.size());
                final List<ResourceLocation> frames = new ArrayList<>();
                for (final JsonElement e : a) frames.add(Reading.id(e, "sprite"));
                yield new What.Sprites(List.copyOf(frames));
            }
        };
    }
}
