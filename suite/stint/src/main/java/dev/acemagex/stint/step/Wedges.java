package dev.acemagex.stint.step;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import dev.acemagex.stint.api.StepSettings;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code stint:hammer}'s {@code wedge} (0.15.0): each prop is a wedge the rock grips differently, so counting blows does not
 * tell how tight it is and its ring does. A blow is good on a wedge about as slack as the slackest; on a tighter one the
 * rock strains. Pure rules; the step keeps what they work on. A client is sent no grip or tightness as such, but how far in a wedge
 * stands is its tightness, for the careful eye.
 */
public final class Wedges {

    private Wedges() {
    }

    /** A player's taps on wedges are answered at most this often. */
    static final int TAP_TICKS = 4;

    private static final Set<String> KEYS = Set.of("grip", "home", "even", "pitch", "ring_sound", "strain_sound");

    /** {@code even}: how much tighter than the slackest a wedge may be and still take a good blow. */
    public record Settings(double gripMin, double gripMax, double home, double even, float slackPitch, float homePitch, ResourceLocation ring, ResourceLocation strain) { }

    public static final Settings DEFAULT = new Settings(0.7, 1.5, 4, 0.5, 0.7F, 1.6F, VeinSounds.WEDGE, VeinSounds.STRAIN);

    static Optional<Settings> of(final StepSettings in) {
        if (!in.json().has("wedge")) return Optional.empty();
        final JsonElement e = in.json().get("wedge");
        if (!e.isJsonObject()) throw new IllegalArgumentException("stint:hammer: \"wedge\" is an object ({} for its defaults)");
        final Json j = new Json("stint:hammer wedge", e.getAsJsonObject(), in.rules());
        j.only(KEYS);
        final double[] grip = pair(e, "grip", DEFAULT.gripMin(), DEFAULT.gripMax(), 0.05, 16);
        final double[] pitch = pair(e, "pitch", DEFAULT.slackPitch(), DEFAULT.homePitch(), 0.5, 2);
        return Optional.of(new Settings(grip[0], grip[1], j.number("home", DEFAULT.home(), 0.1, 64), j.number("even", DEFAULT.even(), 0, 64), (float) pitch[0], (float) pitch[1],
                j.id("ring_sound").orElse(DEFAULT.ring()), j.id("strain_sound").orElse(DEFAULT.strain())));
    }

    /** Two numbers, the second no lower than the first. */
    private static double[] pair(final JsonElement e, final String key, final double a, final double b, final double min, final double max) {
        if (!e.getAsJsonObject().has(key)) return new double[] {a, b};
        final String says = "stint:hammer wedge: \"" + key + "\" is two numbers from " + min + " to " + max + ", the lower first";
        if (!e.getAsJsonObject().get(key).isJsonArray()) throw new IllegalArgumentException(says);
        final JsonArray l = e.getAsJsonObject().getAsJsonArray(key);
        if (l.size() != 2) throw new IllegalArgumentException(says);
        final double[] out = new double[2];
        for (int i = 0; i < 2; i++) {
            if (!l.get(i).isJsonPrimitive() || !l.get(i).getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(says);
            out[i] = l.get(i).getAsDouble();
            if (!(out[i] >= min && out[i] <= max)) throw new IllegalArgumentException(says);
        }
        if (out[1] < out[0]) throw new IllegalArgumentException(says);
        return out;
    }

    /** A wedge's grip, from a random number 0 to 1. */
    static double grip(final Settings s, final double random) {
        return s.gripMin() + (s.gripMax() - s.gripMin()) * random;
    }

    static boolean home(final Settings s, final double tight) {
        return tight >= s.home() - 1e-9;
    }

    /** How a wedge rings: from the slack pitch up to the home one, by its tightness. */
    static float pitch(final Settings s, final double tight) {
        return (float) (s.slackPitch() + (s.homePitch() - s.slackPitch()) * share(s, tight));
    }

    /** How far in a wedge is, 0 to 1. */
    static double share(final Settings s, final double tight) {
        return Math.max(0, Math.min(1, tight / s.home()));
    }

    /** Whether a blow on a wedge as tight as {@code struck} is good, {@code all} being every wedge's tightness before it. */
    static boolean good(final Settings s, final double struck, final Collection<Double> all) {
        double slackest = struck;
        for (final double t : all) slackest = Math.min(slackest, t);
        return struck - slackest <= s.even() + 1e-9;
    }

    /** The step's score: the share of its blows that were good; 1 with none struck. */
    static double score(final int good, final int struck) {
        return struck <= 0 ? 1 : Math.max(0, Math.min(1, good / (double) struck));
    }
}
