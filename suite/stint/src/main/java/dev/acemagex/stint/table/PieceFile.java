package dev.acemagex.stint.table;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.BodyLook;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * A piece file ({@code data/<namespace>/stint/piece/<path>.json}, docs/tracing-table.md): which items it is for, and what one of them
 * looks like on a tracing table. Pure.
 *
 * @param pattern the pattern whose cells it has; empty for a plain box
 * @param box     the box's cells each way, 16 to a block; empty for a pattern
 */
public record PieceFile(Set<ResourceLocation> items, Set<TagKey<Item>> tags, Optional<ResourceLocation> pattern, Optional<List<Integer>> box,
                        BodyLook look, PieceShape.Region around, Optional<PieceShape.Region> ends) {

    public static final int FORMAT = 1;
    public static final int RESOLUTION = 16;
    private static final Set<String> KEYS = Set.of("format", "items", "pattern", "box", "look", "around", "ends");
    private static final int MAX_ITEMS = 64;
    private static final int[] MOST = {16, 32, 16};
    private static final double MIN_SIDE = 0.1;
    private static final double MAX_SIDE = 2;

    /** Whether it is for an item, by its ID and whether it is in a tag. */
    public boolean takes(final ResourceLocation item, final Predicate<TagKey<Item>> in) {
        return items.contains(item) || tags.stream().anyMatch(in);
    }

    /** Reads a file. @throws IllegalArgumentException saying what is wrong, for a person */
    public static PieceFile read(final JsonElement json, final Predicate<ResourceLocation> known) {
        if (json == null || !json.isJsonObject()) throw new IllegalArgumentException("a piece file is an object");
        final JsonObject o = json.getAsJsonObject();
        for (final String k : o.keySet()) if (!KEYS.contains(k)) throw new IllegalArgumentException("a piece file has no key \"" + k + "\"");
        if (number(o.get("format"), "\"format\"") != FORMAT) throw new IllegalArgumentException("format " + o.get("format") + " is not one this Stint reads (" + FORMAT + ")");
        final Set<ResourceLocation> items = new HashSet<>();
        final Set<TagKey<Item>> tags = new HashSet<>();
        final JsonElement named = o.get("items");
        final List<JsonElement> all = named == null ? List.of() : named.isJsonArray() ? named.getAsJsonArray().asList() : List.of(named);
        if (all.isEmpty() || all.size() > MAX_ITEMS) throw new IllegalArgumentException("\"items\" is an item, a #tag, or a list of 1 to " + MAX_ITEMS);
        for (final JsonElement e : all) {
            final String s = text(e, "\"items\"");
            final ResourceLocation id = id(s.startsWith("#") ? s.substring(1) : s, "\"items\"");
            if (s.startsWith("#")) tags.add(TagKey.create(Registries.ITEM, id));
            else if (known.test(id)) items.add(id);
            else throw new IllegalArgumentException("there is no item " + id);
        }
        if (o.has("pattern") == o.has("box")) throw new IllegalArgumentException("a piece has the shape of a \"pattern\" or of a \"box\": one of them");
        final Optional<ResourceLocation> pattern = o.has("pattern") ? Optional.of(id(text(o.get("pattern"), "\"pattern\""), "\"pattern\"")) : Optional.empty();
        final Optional<List<Integer>> box = o.has("box") ? Optional.of(box(o.get("box"))) : Optional.empty();
        BodyLook look = BodyLook.STRIPPED_OAK;
        if (o.has("look")) {
            final JsonObject l = object(o.get("look"), "\"look\"", Set.of("side", "end"));
            look = new BodyLook(id(text(l.get("side"), "\"look\".\"side\""), "\"look\".\"side\""), id(text(l.get("end"), "\"look\".\"end\""), "\"look\".\"end\""), BodyLook.TRIAL_GOLD);
        }
        if (o.has("ends") && box.isPresent() && box.get().get(1) > Resting.ENDS_UP_TO) {
            throw new IllegalArgumentException("\"ends\" are traced on a piece at most " + Resting.ENDS_UP_TO + " cells long: on a longer one, tipped up, nobody sees them");
        }
        if (!o.has("around")) throw new IllegalArgumentException("\"around\" is required: the part of each side round the piece that is traced on");
        return new PieceFile(Set.copyOf(items), Set.copyOf(tags), pattern, box, look, region(o.get("around"), "\"around\""),
                o.has("ends") ? Optional.of(region(o.get("ends"), "\"ends\"")) : Optional.empty());
    }

    /**
     * The shape it gives; empty while its pattern is not there. Cut down to the cells there are, so that it lies on the table and turns about its own
     * middle. One too long to be worked on an end has none.
     */
    public Optional<PieceShape> shape(final Function<ResourceLocation, Optional<CellMask>> patterns) {
        final Optional<CellMask> cells = pattern.isPresent() ? patterns.apply(pattern.get()).map(PieceFile::cut)
                : box.map(b -> CellGrid.full(RESOLUTION, b.get(0), b.get(1), b.get(2)).mask());
        return cells.map(c -> new PieceShape(c, look, around, ends.filter(e -> c.ny() <= Resting.ENDS_UP_TO * c.resolution() / RESOLUTION)));
    }

    static CellMask cut(final CellMask m) {
        final int[] lo = {m.nx(), m.ny(), m.nz()};
        final int[] hi = {-1, -1, -1};
        for (int y = 0; y < m.ny(); y++) for (int z = 0; z < m.nz(); z++) for (int x = 0; x < m.nx(); x++) {
            if (!m.has(x, y, z)) continue;
            final int[] c = {x, y, z};
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], c[a]);
                hi[a] = Math.max(hi[a], c[a]);
            }
        }
        if (hi[0] < 0) return m;
        final CellGrid out = CellGrid.empty(m.resolution(), hi[0] - lo[0] + 1, hi[1] - lo[1] + 1, hi[2] - lo[2] + 1);
        final IntArrayList on = new IntArrayList();
        for (int y = lo[1]; y <= hi[1]; y++) for (int z = lo[2]; z <= hi[2]; z++) for (int x = lo[0]; x <= hi[0]; x++) {
            if (m.has(x, y, z)) on.add(out.index(x - lo[0], y - lo[1], z - lo[2]));
        }
        out.add(on);
        return out.mask();
    }

    private static List<Integer> box(final JsonElement e) {
        final String what = "\"box\" is its cells each way, [x, y, z], at most [16, 32, 16]";
        if (!e.isJsonArray() || e.getAsJsonArray().size() != 3) throw new IllegalArgumentException(what);
        final JsonArray a = e.getAsJsonArray();
        final Integer[] out = new Integer[3];
        for (int i = 0; i < 3; i++) {
            final double d = number(a.get(i), what);
            if (d != Math.rint(d) || d < 1 || d > MOST[i]) throw new IllegalArgumentException(what + ", not " + e);
            out[i] = (int) d;
        }
        return List.of(out);
    }

    private static PieceShape.Region region(final JsonElement e, final String what) {
        final JsonObject r = object(e, what, Set.of("width", "height", "up"));
        final double w = number(r.get("width"), what + ".\"width\"");
        final double h = number(r.get("height"), what + ".\"height\"");
        final double up = r.has("up") ? number(r.get("up"), what + ".\"up\"") : 0;
        if (!(w >= MIN_SIDE && w <= MAX_SIDE && h >= MIN_SIDE && h <= MAX_SIDE)) {
            throw new IllegalArgumentException(what + " measures " + MIN_SIDE + " to " + MAX_SIDE + " blocks each way, not " + w + " by " + h);
        }
        if (!(Math.abs(up) <= 1)) throw new IllegalArgumentException(what + ".\"up\" is at most a block, not " + up);
        return new PieceShape.Region(w, h, up);
    }

    private static JsonObject object(final JsonElement e, final String what, final Set<String> keys) {
        if (!e.isJsonObject()) throw new IllegalArgumentException(what + " is an object with " + keys);
        for (final String k : e.getAsJsonObject().keySet()) if (!keys.contains(k)) throw new IllegalArgumentException(what + " has no key \"" + k + "\"");
        return e.getAsJsonObject();
    }

    private static double number(final JsonElement e, final String what) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(what + ": a number is wanted, not " + e);
        return e.getAsDouble();
    }

    private static String text(final JsonElement e, final String what) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw new IllegalArgumentException(what + ": a name is wanted, not " + e);
        return e.getAsString();
    }

    private static ResourceLocation id(final String s, final String what) {
        final ResourceLocation id = s.indexOf(':') > 0 ? ResourceLocation.tryParse(s) : null;
        if (id == null) throw new IllegalArgumentException(what + ": \"" + s + "\" is no ID");
        return id;
    }
}
