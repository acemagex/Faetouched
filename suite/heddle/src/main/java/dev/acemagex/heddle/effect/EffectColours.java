package dev.acemagex.heddle.effect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.acemagex.heddle.effect.Reading.Refused;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A layer's colour over a sprite's life: one colour, or 2 to 8 evenly spaced. Each is {@code "#RRGGBB"}, {@code "gem"} or
 * {@code "wood"} (what the spell is played in), or one of those moved towards another: {@code {"of": "gem", "towards":
 * "#FFFFFF", "by": 0.5}}. Internal.
 */
public final class EffectColours {

    static final int STEPS = 32;
    static final int MAX_STOPS = 8;
    private static final int WHITE = 0xFFFFFF;

    /** Where a colour comes from. */
    enum Of { FIXED, GEM, WOOD }

    record Stop(Of of, int rgb, int towards, float by) {
        int resolve(final int gem, final int wood) {
            // a wood with no colour stands in the gem's, and a call in no colour is white: a layer is never invisible for it
            final int g = gem == 0 ? WHITE : gem & WHITE;
            final int base = switch (of) {
                case FIXED -> rgb;
                case GEM -> g;
                case WOOD -> wood == 0 ? g : wood & WHITE;
            };
            return mix(base, towards, by);
        }
    }

    static final EffectColours GEM = new EffectColours(List.of(new Stop(Of.GEM, 0, 0, 0)));

    private final List<Stop> stops;

    private EffectColours(final List<Stop> stops) {
        this.stops = stops;
    }

    /** The colours, {@code 0xRRGGBB}, at 33 even steps of a life. {@code gem} and {@code wood} are the call's; 0 is none. */
    public int[] table(final int gem, final int wood) {
        final int[] at = new int[stops.size()];
        for (int i = 0; i < at.length; i++) at[i] = stops.get(i).resolve(gem, wood);
        final int[] out = new int[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            final float x = i / (float) STEPS * (at.length - 1);
            final int k = Math.min(at.length - 1, (int) x);
            out[i] = k == at.length - 1 ? at[k] : mix(at[k], at[k + 1], x - k);
        }
        return out;
    }

    static int mix(final int a, final int b, final float by) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            final int x = (a >> shift) & 255;
            final int y = (b >> shift) & 255;
            out |= Math.round(x + (y - x) * by) << shift;
        }
        return out;
    }

    static EffectColours read(final JsonObject o, final String key, final EffectColours usual) {
        if (!o.has(key)) return usual;
        if (!(o.get(key) instanceof JsonArray a)) return new EffectColours(List.of(stop(o.get(key))));
        if (a.size() < 2 || a.size() > MAX_STOPS) throw new Refused(key + " as a list has 2 to " + MAX_STOPS + " colours, not " + a.size());
        final List<Stop> out = new ArrayList<>();
        for (final JsonElement e : a) out.add(stop(e));
        return new EffectColours(List.copyOf(out));
    }

    private static Stop stop(final JsonElement json) {
        if (json instanceof JsonPrimitive) return named(Reading.text(json, "a colour"));
        final JsonObject o = Reading.object(json, "a colour", Set.of("of", "towards", "by"));
        if (!o.has("of") || !o.has("towards")) throw new Refused("a mixed colour names both \"of\" and \"towards\"");
        final Stop of = named(Reading.text(o.get("of"), "of"));
        return new Stop(of.of(), of.rgb(), hex(Reading.text(o.get("towards"), "towards")), Reading.number(o, "by", 0.5F, 0, 1));
    }

    private static Stop named(final String s) {
        return switch (s) {
            case "gem" -> new Stop(Of.GEM, 0, 0, 0);
            case "wood" -> new Stop(Of.WOOD, 0, 0, 0);
            default -> new Stop(Of.FIXED, hex(s), 0, 0);
        };
    }

    private static int hex(final String s) {
        if (!s.matches("#[0-9a-fA-F]{6}")) throw new Refused("a colour is \"gem\", \"wood\" or \"#RRGGBB\", not " + s);
        return Integer.parseInt(s.substring(1), 16);
    }
}
