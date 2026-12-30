package dev.acemagex.stint.pattern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.Vec3i;

/**
 * A pattern as its file holds it (docs/data-formats-carving-and-patterns.md): the cells to keep, and every key of another mod's
 * ({@code "cantrip:stave"}), kept word for word and never read. Pure.
 */
public record PatternFile(CellMask cells, Map<String, JsonElement> others) {

    public static final int FORMAT = 1;
    private static final char KEPT = '#';
    private static final char EMPTY = '.';
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();

    public PatternFile {
        Objects.requireNonNull(cells, "cells");
        others = Map.copyOf(others);
    }

    /** Reads a file's JSON. @throws IllegalArgumentException saying what is wrong, for a person */
    public static PatternFile read(final JsonElement json) {
        if (json == null || !json.isJsonObject()) throw new IllegalArgumentException("a pattern file is an object");
        final JsonObject o = json.getAsJsonObject();
        final int format = whole(o.get("format"), "\"format\"");
        if (format != FORMAT) throw new IllegalArgumentException("format " + format + " is not one this Stint reads (" + FORMAT + ")");
        final int resolution = whole(o.get("resolution"), "\"resolution\"");
        if (resolution != Size.RESOLUTION) throw new IllegalArgumentException("\"resolution\" is " + Size.RESOLUTION + ", not " + resolution);
        final int[] n = wholes(o.get("size"), 3, "\"size\"");
        // the author's log, two blocks tall (his answer 132); the key is there so another size needs no new format
        final Size size = Size.LOG;
        if (n[0] != size.nx() || n[1] != size.ny() || n[2] != size.nz()) throw new IllegalArgumentException("\"size\" is [16, 32, 16], not " + o.get("size"));
        final Map<String, JsonElement> others = new java.util.TreeMap<>();
        for (final Map.Entry<String, JsonElement> e : o.entrySet()) {
            switch (e.getKey()) {
                case "format", "resolution", "size", "layers" -> { }
                default -> {
                    // another mod's key has its namespace; anything else is a mistake
                    if (!e.getKey().matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException("a pattern has no key \"" + e.getKey() + "\" (another mod's key names its namespace)");
                    others.put(e.getKey(), e.getValue().deepCopy());
                }
            }
        }
        final IntArrayList cells = layers(o.get("layers"), size);
        if (cells.isEmpty()) throw new IllegalArgumentException("the pattern has no cell");
        return new PatternFile(size.mask(cells), others);
    }

    private static IntArrayList layers(final JsonElement e, final Size size) {
        if (e == null || !e.isJsonArray()) throw new IllegalArgumentException("\"layers\" is a list");
        final IntArrayList out = new IntArrayList();
        int above = 0;
        for (final JsonElement l : e.getAsJsonArray()) {
            if (!l.isJsonObject()) throw new IllegalArgumentException("a layer is { \"y\": [from, to], \"rows\": [...] }");
            for (final String k : l.getAsJsonObject().keySet()) if (!k.equals("y") && !k.equals("rows")) throw new IllegalArgumentException("a layer has no key \"" + k + "\"");
            final int[] y = wholes(l.getAsJsonObject().get("y"), 2, "a layer's \"y\"");
            if (y[0] < above || y[1] <= y[0] || y[1] > size.ny()) throw new IllegalArgumentException("a layer's \"y\" runs upward from " + above + " to at most " + size.ny() + ", its end not counted: " + y[0] + ", " + y[1]);
            above = y[1];
            final JsonElement rows = l.getAsJsonObject().get("rows");
            if (rows == null || !rows.isJsonArray() || rows.getAsJsonArray().size() != size.nz()) throw new IllegalArgumentException("the layer at y " + y[0] + " has " + size.nz() + " rows");
            for (int z = 0; z < size.nz(); z++) {
                final JsonElement r = rows.getAsJsonArray().get(z);
                final String row = r.isJsonPrimitive() && r.getAsJsonPrimitive().isString() ? r.getAsString() : "";
                if (row.length() != size.nx()) throw new IllegalArgumentException("row " + z + " of the layer at y " + y[0] + " is a text of " + size.nx() + " cells");
                for (int x = 0; x < size.nx(); x++) {
                    if (row.charAt(x) != KEPT && row.charAt(x) != EMPTY) throw new IllegalArgumentException("row " + z + " of the layer at y " + y[0] + " holds only '" + KEPT + "' and '" + EMPTY + "'");
                    if (row.charAt(x) == KEPT) for (int yy = y[0]; yy < y[1]; yy++) out.add(size.index(x, yy, z));
                }
            }
        }
        return out;
    }

    private static int whole(final JsonElement e, final String what) {
        if (e == null) throw new IllegalArgumentException(what + " is required");
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber() || e.getAsDouble() != e.getAsInt()) throw new IllegalArgumentException(what + " is a whole number, not " + e);
        return e.getAsInt();
    }

    private static int[] wholes(final JsonElement e, final int n, final String what) {
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() != n) throw new IllegalArgumentException(what + " is a list of " + n + " whole numbers");
        final int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = whole(e.getAsJsonArray().get(i), what);
        return out;
    }

    /** The file's JSON: layers lowest first, equal neighbours joined, empty ones left out; then the other mods' keys. */
    public JsonObject write() {
        final Size size = Size.of(cells);
        final JsonObject o = new JsonObject();
        o.addProperty("format", FORMAT);
        o.addProperty("resolution", cells.resolution());
        o.add("size", list(size.nx(), size.ny(), size.nz()));
        final JsonArray layers = new JsonArray();
        int from = 0;
        List<String> rows = rows(size, 0);
        for (int y = 1; y <= size.ny(); y++) {
            final List<String> next = y == size.ny() ? List.of() : rows(size, y);
            if (next.equals(rows)) continue;
            if (rows.stream().anyMatch(r -> r.indexOf(KEPT) >= 0)) {
                final JsonObject l = new JsonObject();
                l.add("y", list(from, y));
                final JsonArray a = new JsonArray();
                rows.forEach(a::add);
                l.add("rows", a);
                layers.add(l);
            }
            from = y;
            rows = next;
        }
        o.add("layers", layers);
        new java.util.TreeMap<>(others).forEach((k, v) -> o.add(k, v.deepCopy()));
        return o;
    }

    /** The file's text. */
    public String text() {
        return GSON.toJson(write()) + "\n";
    }

    private List<String> rows(final Size size, final int y) {
        final List<String> out = new ArrayList<>(size.nz());
        for (int z = 0; z < size.nz(); z++) {
            final StringBuilder s = new StringBuilder(size.nx());
            for (int x = 0; x < size.nx(); x++) s.append(cells.has(x, y, z) ? KEPT : EMPTY);
            out.add(s.toString());
        }
        return out;
    }

    private static JsonArray list(final int... n) {
        final JsonArray a = new JsonArray();
        for (final int i : n) a.add(i);
        return a;
    }

    /** How many pieces the cells are in: two cells are one piece when they share a face. */
    public static int pieces(final CellMask cells) {
        final Size size = Size.of(cells);
        final java.util.BitSet seen = new java.util.BitSet();
        int n = 0;
        for (int i = 0; i < cells.size(); i++) {
            if (!cells.has(i) || seen.get(i)) continue;
            n++;
            final IntArrayList next = new IntArrayList();
            next.add(i);
            seen.set(i);
            while (!next.isEmpty()) {
                final Vec3i c = size.at(next.popInt());
                for (final net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                    final int j = size.index(c.relative(d));
                    if (j < 0 || !cells.has(j) || seen.get(j)) continue;
                    seen.set(j);
                    next.add(j);
                }
            }
        }
        return n;
    }
}
