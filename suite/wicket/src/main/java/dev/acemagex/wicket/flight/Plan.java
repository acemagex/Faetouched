package dev.acemagex.wicket.flight;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/**
 * What Wicket must know of a castle beside its blocks: how far its land goes, which blocks are the gate, and the two ways in. It
 * lies as {@code castle.json} in the castle's file, for people to change.
 *
 * @param reach how many chunks the land goes from the player to each side
 * @param arrives where the player's feet are when they come. They face the door
 * @param roam  how many blocks from the place of arrival one can go before the mist leads back, or 0 for as far as the land goes
 * @param deep  how deep one can fall before the clouds lead back: a height. Without one it is where the world ends
 * @param moon  what shines beside its own blocks, or null
 * @param sky   the night around it, or null for the game's own
 * @param full  the way in at the game's start, from the eye of the painted picture
 * @param brief the way in after a world
 * @param mods  the IDs of the mods whose blocks stand in it. Without one of them the game would put air in their place
 */
public record Plan(int reach, Vec3 arrives, double roam, double deep, Moon moon, Sky sky, Gate gate, Way full, Way brief, List<String> mods) {

    /** Beyond this the game shows a player no chunk, whatever a server says. */
    private static final int FARTHEST = 23;
    /** Where one came to stand before a castle said it itself. Whoever saved theirs then finds themselves where they always did. */
    private static final Vec3 ONCE = new Vec3(0.5, 101, 4.5);

    /**
     * A box, both corners included, and the names of the blocks in it that move. It looks south, and its leaves open to the north.
     *
     * @param rests what some of these blocks are for as long as the gate stands open, each written with its properties
     */
    public record Gate(int x0, int y0, int z0, int x1, int y1, int z1, Set<String> of, Map<String, String> rests) {

        /** The middle row of a gate with an odd width, of which each leaf has half. */
        public boolean isShared(final int x) {
            return 2 * x == x0 + x1;
        }
    }

    /** A ball of blocks: its middle and its radius, and the light around it. */
    public record Moon(double x, double y, double z, double radius, List<Shine> shines) {
    }

    /** Light on the ball and beside it, that is strongest in the middle and nothing at `half` blocks from it. The colour is RGB. */
    public record Shine(double half, int colour, double strength) {
    }

    /**
     * The night over the castle. Without a shader pack the sky of the painted picture stands all around; with one the pack paints it, out
     * of these numbers.
     *
     * @param clouds the height at which a shader pack's clouds lie. The game's own would hide the towers
     * @param colour the colour of the night, as a shader pack takes it: RGB
     * @param light  how bright it is where no light falls, 0 to 1. A shader pack takes it for what somebody sees who sees by night
     * @param mist   the colour in which all far things and the mist end: RGB
     */
    public record Sky(double clouds, int colour, double light, int mist) {
    }

    /** @throws IllegalArgumentException with what is wrong with it */
    public static Plan read(final String json) {
        try {
            final JsonObject o = JsonParser.parseString(json).getAsJsonObject(), g = o.getAsJsonObject("gate");
            final int reach = o.get("reach").getAsInt();
            if (reach < 1 || reach > FARTHEST) throw new IllegalArgumentException("reach must be 1 to " + FARTHEST);
            final double[] a = numbers(g.get("from")), b = numbers(g.get("to"));
            final Set<String> of = new LinkedHashSet<>();
            for (final JsonElement e : g.getAsJsonArray("of")) of.add(e.getAsString());
            final Gate gate = new Gate((int) Math.min(a[0], b[0]), (int) Math.min(a[1], b[1]), (int) Math.min(a[2], b[2]), (int) Math.max(a[0], b[0]), (int) Math.max(a[1], b[1]), (int) Math.max(a[2], b[2]), of, rests(g, of));
            return new Plan(reach, o.has("arrives") ? place(o.get("arrives")) : ONCE, o.has("roam") ? o.get("roam").getAsDouble() : 0, o.has("deep") ? o.get("deep").getAsDouble() : Double.NEGATIVE_INFINITY, o.has("moon") ? moon(o.getAsJsonObject("moon")) : null, o.has("sky") ? sky(o.getAsJsonObject("sky")) : null, gate, way(o.getAsJsonObject("long"), reach), way(o.getAsJsonObject("short"), reach), mods(o));
        } catch (final IllegalArgumentException e) {
            throw e;
        } catch (final RuntimeException e) {
            // the reader's own errors: a word where a number should be, or something that isn't there
            throw new IllegalArgumentException("castle.json can't be read: " + e.getMessage(), e);
        }
    }

    private static List<String> mods(final JsonObject o) {
        final List<String> mods = new ArrayList<>();
        if (o.has("mods")) for (final JsonElement e : o.getAsJsonArray("mods")) mods.add(e.getAsString());
        return List.copyOf(mods);
    }

    /** Each must be told back from what it has become: the game draws the gate shut again. */
    private static Map<String, String> rests(final JsonObject gate, final Set<String> of) {
        final Map<String, String> rests = new LinkedHashMap<>();
        if (!gate.has("rests")) return rests;
        for (final var e : gate.getAsJsonObject("rests").entrySet()) {
            final String to = e.getValue().getAsString();
            if (!of.contains(kind(e.getKey()))) throw new IllegalArgumentException(e.getKey() + " rests, but is no part of the gate");
            if (of.contains(kind(to)) || rests.containsValue(to)) throw new IllegalArgumentException("something else in the gate is " + to + " already");
            rests.put(e.getKey(), to);
        }
        return rests;
    }

    private static String kind(final String block) {
        return block.replaceFirst("\\[.*", "");
    }

    /** How far from the place of arrival, in blocks. */
    public double away(final double x, final double z) {
        return Math.hypot(x - arrives.x, z - arrives.z);
    }

    /** The distance a server must send for all of the land to reach the player. */
    public int distance() {
        return distance(reach);
    }

    /** The same for so many chunks to each side: a server counts in a circle, and this is a square. */
    public static int distance(final int chunks) {
        return (int) Math.floor(Math.sqrt(2) * (chunks - 1)) + 1;
    }

    private static Moon moon(final JsonObject o) {
        final double[] at = numbers(o.get("at"));
        final List<Shine> shines = new ArrayList<>();
        for (final JsonElement e : o.getAsJsonArray("shines")) {
            final JsonArray s = e.getAsJsonArray();
            shines.add(new Shine(s.get(0).getAsDouble(), Integer.parseInt(s.get(1).getAsString(), 16), s.get(2).getAsDouble()));
        }
        return new Moon(at[0], at[1], at[2], o.get("radius").getAsDouble(), shines);
    }

    private static Sky sky(final JsonObject o) {
        final double light = o.get("light").getAsDouble();
        if (!(light >= 0 && light <= 1)) throw new IllegalArgumentException("the sky's light must be 0 to 1");
        return new Sky(o.get("clouds").getAsDouble(), Integer.parseInt(o.get("colour").getAsString(), 16), light, Integer.parseInt(o.get("mist").getAsString(), 16));
    }

    private static Vec3 place(final JsonElement e) {
        final double[] n = numbers(e);
        return new Vec3(n[0], n[1], n[2]);
    }

    private static Way way(final JsonObject o, final int reach) {
        final List<double[]> keys = new ArrayList<>();
        for (final JsonElement k : o.getAsJsonArray("keys")) keys.add(numbers(k));
        return new Way(keys, o.get("melts").getAsDouble(), span(o.get("opens")), o.has("needs") ? Math.min(reach, o.get("needs").getAsInt()) : reach);
    }

    private static Way.Span span(final JsonElement e) {
        final double[] n = numbers(e);
        return new Way.Span(n[0], n[1]);
    }

    private static double[] numbers(final JsonElement e) {
        final JsonArray a = e.getAsJsonArray();
        final double[] out = new double[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsDouble();
        return out;
    }
}
