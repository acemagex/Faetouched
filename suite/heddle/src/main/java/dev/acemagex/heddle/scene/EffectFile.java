package dev.acemagex.heddle.scene;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * An effect file (H7; suite/heddle/docs/scenes-picking-and-effects.md): {@code assets/<ns>/heddle_effects/<path>.json} names effect
 * {@code <ns>:<path>}: an optional Photon effect file's ID, and 1 to 8 particle bursts, each a vanilla particle's options
 * (kept as JSON here and read by vanilla's {@code ParticleTypes.CODEC} on the client when first played, since they reach
 * the game's registries), a count (1 to 64), a spread (0 to 4 blocks), a speed (0 to 4), and whether a dust takes the
 * call's colour. Read here with no game, so a plain test checks it. Internal.
 */
public record EffectFile(Optional<ResourceLocation> photon, List<Burst> particles, Line line, int repeat, float beamWidth) {

    public static final int FORMAT = 1;
    public static final int MAX_BURSTS = 8;
    /** The most points a line of particles has in one play (0.11.0): the step grows past it. */
    public static final int MAX_LINE_POINTS = 128;

    public record Burst(JsonElement particle, int count, float spread, float speed, boolean tint) { }

    /** How a two-point effect is drawn with vanilla particles (0.11.0): a point every {@code step} blocks, {@code count} of each burst there. */
    public record Line(float step, int count) {
        public static final Line DEFAULT = new Line(0.5F, 1);
    }

    /** 0.10.0's two fields, the 0.11.0 keys at their defaults. */
    public EffectFile(final Optional<ResourceLocation> photon, final List<Burst> particles) {
        this(photon, particles, Line.DEFAULT, 5, 0.1F);
    }

    /**
     * The points of a line from {@code a} to {@code b}: every {@code step} blocks, both ends included, at most
     * {@link #MAX_LINE_POINTS} (the step grows to keep to it). Pure.
     */
    public static List<net.minecraft.world.phys.Vec3> linePoints(final net.minecraft.world.phys.Vec3 a, final net.minecraft.world.phys.Vec3 b, final float step) {
        final double length = a.distanceTo(b);
        if (length < 1e-9) return List.of(a);
        int n = Math.max(2, (int) Math.floor(length / step) + 1);
        if (n > MAX_LINE_POINTS) n = MAX_LINE_POINTS;
        final List<net.minecraft.world.phys.Vec3> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(a.lerp(b, i / (double) (n - 1)));
        return out;
    }

    private static final Set<String> KEYS = Set.of("format", "photon", "particles", "line", "repeat", "beam_width");
    private static final Set<String> BURST_KEYS = Set.of("particle", "count", "spread", "speed", "tint");

    /** The file read, or why not; never a throw (a value of the wrong type, text where a number goes, is refused too). */
    public static DataResult<EffectFile> read(final JsonElement json) {
        try {
            return readOrThrow(json);
        } catch (final RuntimeException e) {   // Gson's getAs... on a value of the wrong type
            return DataResult.error(() -> "an effect file holds a value of the wrong type: " + e.getMessage());
        }
    }

    private static DataResult<EffectFile> readOrThrow(final JsonElement json) {
        if (!(json instanceof JsonObject o)) return DataResult.error(() -> "an effect file is an object");
        for (final String k : o.keySet()) if (!KEYS.contains(k)) return DataResult.error(() -> "an effect file has no key " + k);
        final int format = o.has("format") ? o.get("format").getAsInt() : FORMAT;
        if (format != FORMAT) return DataResult.error(() -> "an effect file in format " + format + " (this Heddle reads " + FORMAT + ")");
        Optional<ResourceLocation> photon = Optional.empty();
        if (o.has("format") && !(o.get("format").isJsonPrimitive() && o.get("format").getAsJsonPrimitive().isNumber())) return DataResult.error(() -> "format is a number");
        if (o.has("photon") && !(o.get("photon").isJsonPrimitive() && o.get("photon").getAsJsonPrimitive().isString())) return DataResult.error(() -> "photon is an ID");
        if (o.has("photon")) {
            final ResourceLocation id = ResourceLocation.tryParse(o.get("photon").getAsString());
            if (id == null) return DataResult.error(() -> "photon is not an ID: " + o.get("photon"));
            photon = Optional.of(id);
        }
        if (!o.has("particles") || !o.get("particles").isJsonArray()) return DataResult.error(() -> "an effect file names its particles (1 to " + MAX_BURSTS + ")");
        final List<Burst> bursts = new ArrayList<>();
        for (final JsonElement e : o.getAsJsonArray("particles")) {
            if (!(e instanceof JsonObject b)) return DataResult.error(() -> "a burst is an object");
            for (final String k : b.keySet()) if (!BURST_KEYS.contains(k)) return DataResult.error(() -> "a burst has no key " + k);
            // numbers and the tint must be plain values: Gson would read a one-element list as its element
            for (final String k : new String[] {"count", "spread", "speed"}) {
                if (b.has(k) && !(b.get(k).isJsonPrimitive() && b.get(k).getAsJsonPrimitive().isNumber())) return DataResult.error(() -> "a burst's " + k + " is a number");
            }
            if (b.has("tint") && !(b.get("tint").isJsonPrimitive() && b.get("tint").getAsJsonPrimitive().isBoolean())) return DataResult.error(() -> "a burst's tint is true or false");
            if (!b.has("particle") || !b.get("particle").isJsonObject() || !b.getAsJsonObject("particle").has("type")) {
                return DataResult.error(() -> "a burst names its particle as vanilla's options, with a type");
            }
            final int count = b.has("count") ? b.get("count").getAsInt() : 8;
            final float spread = b.has("spread") ? b.get("spread").getAsFloat() : 0.2F;
            final float speed = b.has("speed") ? b.get("speed").getAsFloat() : 0.05F;
            if (count < 1 || count > 64) return DataResult.error(() -> "a burst's count is 1 to 64, not " + count);
            if (!(spread >= 0 && spread <= 4)) return DataResult.error(() -> "a burst's spread is 0 to 4, not " + spread);
            if (!(speed >= 0 && speed <= 4)) return DataResult.error(() -> "a burst's speed is 0 to 4, not " + speed);
            bursts.add(new Burst(b.get("particle").deepCopy(), count, spread, speed, b.has("tint") && b.get("tint").getAsBoolean()));
        }
        if (bursts.isEmpty() || bursts.size() > MAX_BURSTS) return DataResult.error(() -> "an effect file has 1 to " + MAX_BURSTS + " bursts, not " + bursts.size());
        // 0.11.0's keys: the line, the repeat and the beam's width
        Line line = Line.DEFAULT;
        if (o.has("line")) {
            if (!(o.get("line") instanceof JsonObject l)) return DataResult.error(() -> "line is an object with step and count");
            for (final String k : l.keySet()) if (!k.equals("step") && !k.equals("count")) return DataResult.error(() -> "line has no key " + k);
            for (final String k : new String[] {"step", "count"}) {
                if (l.has(k) && !(l.get(k).isJsonPrimitive() && l.get(k).getAsJsonPrimitive().isNumber())) return DataResult.error(() -> "line's " + k + " is a number");
            }
            final float step = l.has("step") ? l.get("step").getAsFloat() : Line.DEFAULT.step();
            final int count = l.has("count") ? l.get("count").getAsInt() : Line.DEFAULT.count();
            if (!(step >= 0.1F && step <= 4F)) return DataResult.error(() -> "line's step is 0.1 to 4, not " + step);
            if (count < 1 || count > 16) return DataResult.error(() -> "line's count is 1 to 16, not " + count);
            line = new Line(step, count);
        }
        if (o.has("repeat") && !(o.get("repeat").isJsonPrimitive() && o.get("repeat").getAsJsonPrimitive().isNumber())) return DataResult.error(() -> "repeat is a number");
        final int repeat = o.has("repeat") ? o.get("repeat").getAsInt() : 5;
        if (repeat < 1 || repeat > 100) return DataResult.error(() -> "repeat is 1 to 100 ticks, not " + repeat);
        if (o.has("beam_width") && !(o.get("beam_width").isJsonPrimitive() && o.get("beam_width").getAsJsonPrimitive().isNumber())) return DataResult.error(() -> "beam_width is a number");
        final float beam = o.has("beam_width") ? o.get("beam_width").getAsFloat() : 0.1F;
        if (!(beam >= 0.02F && beam <= 2F)) return DataResult.error(() -> "beam_width is 0.02 to 2, not " + beam);
        return DataResult.success(new EffectFile(photon, List.copyOf(bursts), line, repeat, beam));
    }
}
