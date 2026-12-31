package dev.acemagex.instinct.core;

import dev.acemagex.instinct.core.json.Json;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.regex.Pattern;

/**
 * A guardian file as read and checked (docs/data-formats.md, "A guardian"): where a kind of creature may be put down to guard its
 * area, and what its land must be like. A file with a fault gives none, as with a tree.
 */
public final class Haunt {
    private static final List<String> TOP = List.of("format", "says", "creature", "appears", "wards", "dimension", "biomes", "biome_share", "square", "tries", "from_spawn", "lived_in", "not_with", "reach", "ground", "perches", "treetops", "holes", "pits");
    private static final Pattern ID = Pattern.compile("^[a-z0-9_.-]+:[a-z0-9_./-]+$");

    /** What a check gives: the haunt, null when there is a fault, and its faults. */
    public record Result(Haunt haunt, List<String> errors) {
    }

    /** The kind of creature, and the world it appears in. */
    public String creature;
    public String dimension;
    /** Whether it appears by itself at all. */
    public boolean appears;
    /** Whether a ward keeps it away, as {@code InstinctApi.keepsAway} says. False where the file says nothing of it. */
    public boolean wards;
    /** Biomes, and tags of them after a #; and which share of its land must lie in one of those. */
    public final List<String> biomes = new ArrayList<>();
    public double biomeShare;
    /** At most one in each square of so many blocks; and how many places in it are thought of. */
    public int square;
    public int tries;
    /** Blocks from where the world begins that its land keeps away, and ticks that anybody may have been near any part of it. */
    public double fromSpawn;
    public int livedIn;
    /** Structures, and tags of them after a #, none of which may reach into its land. */
    public final List<String> notWith = new ArrayList<>();
    /** Blocks from its middle to a player's at which it hurts them. */
    public double reach;
    /** The least share of its ground that it comes to and back from, and how many blocks at the most may be perches out of its reach, the same in trees, holes that it can't get into, or pits. */
    public double ground;
    public int perches;
    public int treetops;
    public int holes;
    public int pits;

    private final List<String> errors = new ArrayList<>();

    private Haunt() {
    }

    /**
     * The places thought of in a square, always the same in a world: x and z of each, one after the other. All lie so far inside that no
     * area of that radius touches one of the square beside.
     */
    public int[] middles(final long seed, final int sx, final int sz, final double radius) {
        final SplittableRandom draw = new SplittableRandom(((seed ^ creature.hashCode()) * 0x9E3779B97F4A7C15L ^ sx) * 0xC2B2AE3D27D4EB4FL ^ sz);
        final int inset = inset(radius);
        final int[] out = new int[tries * 2];
        for (int i = 0; i < tries; i++) {
            out[2 * i] = sx * square + inset + draw.nextInt(square - 2 * inset);
            out[2 * i + 1] = sz * square + inset + draw.nextInt(square - 2 * inset);
        }
        return out;
    }

    /** The home may be moved a little from the place thought of, to where it can stand. */
    private static int inset(final double radius) {
        return (int) Math.ceil(radius) + 9;
    }

    /** Whether areas of that radius have room in its squares. */
    public boolean fits(final double radius) {
        return square > 2 * inset(radius);
    }

    /** Checks a guardian file's text. */
    public static Result check(final String text) {
        final Haunt h = new Haunt();
        final Json.Read read;
        try {
            read = Json.read(text);
        } catch (final Json.Bad ex) {
            return new Result(null, List.of("the file: not JSON: " + ex.getMessage()));
        }
        for (final String[] t : read.twice()) h.errors.add(t[0] + ": \"" + t[1] + "\" is written twice; the second would silently replace the first");
        if (!(read.value() instanceof Json.Obj raw)) return new Result(null, List.of("the file: must be an object: { \"format\": 1, ... }"));
        h.read(raw);
        return new Result(h.errors.isEmpty() ? h : null, List.copyOf(h.errors));
    }

    private void read(final Json.Obj raw) {
        for (final String k : raw.keySet()) if (!TOP.contains(k)) errors.add("the file: there is no \"" + k + "\" here" + Checker.near(k, TOP));
        if (!Double.valueOf(1).equals(raw.get("format"))) errors.add("format: must be 1");
        if (!(raw.get("says") instanceof String s) || s.isEmpty()) errors.add("says: is missing: one line in plain words");
        creature = id(raw, "creature");
        dimension = id(raw, "dimension");
        if (raw.get("appears") instanceof Boolean b) appears = b;
        else errors.add("appears: must be true or false: whether it appears by itself");
        if (raw.get("wards") instanceof Boolean b) wards = b;
        else if (raw.containsKey("wards")) errors.add("wards: must be true or false: whether a ward keeps it away");
        ids(raw, "biomes", biomes, true);
        ids(raw, "not_with", notWith, false);
        biomeShare = number(raw, "biome_share", 0, 1);
        square = whole(raw, "square", 64, 65536);
        tries = whole(raw, "tries", 1, 256);
        fromSpawn = number(raw, "from_spawn", 0, 1e6);
        livedIn = whole(raw, "lived_in", 0, Integer.MAX_VALUE);
        reach = number(raw, "reach", 0.5, 16);
        ground = number(raw, "ground", 0, 1);
        perches = whole(raw, "perches", 0, 1_000_000);
        treetops = whole(raw, "treetops", 0, 1_000_000);
        holes = whole(raw, "holes", 0, 1_000_000);
        pits = whole(raw, "pits", 0, 1_000_000);
    }

    private String id(final Json.Obj raw, final String key) {
        if (raw.get(key) instanceof String s && ID.matcher(s).matches()) return s;
        errors.add(key + ": must be an ID, namespace:name");
        return "";
    }

    private void ids(final Json.Obj raw, final String key, final List<String> out, final boolean one) {
        if (!(raw.get(key) instanceof List<?> l) || one && l.isEmpty()) {
            errors.add(key + ": must be a list of IDs, namespace:name, and of tags, #namespace:name" + (one ? ", one at least" : ""));
            return;
        }
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i) instanceof String s && ID.matcher(s.startsWith("#") ? s.substring(1) : s).matches()) out.add(s);
            else errors.add(key + "[" + i + "]: must be an ID, namespace:name, or a tag, #namespace:name");
        }
    }

    private double number(final Json.Obj raw, final String key, final double least, final double most) {
        if (raw.get(key) instanceof Double d && d >= least && d <= most) return d;
        errors.add(key + ": " + (raw.containsKey(key) ? "must be" : "is missing:") + " a number from " + Json.number(least) + " to " + Json.number(most));
        return 0;
    }

    private int whole(final Json.Obj raw, final String key, final int least, final int most) {
        final int before = errors.size();
        final double d = number(raw, key, least, most);
        if (errors.size() == before && d != Math.rint(d)) errors.add(key + ": must be a whole number");
        return (int) d;
    }
}
