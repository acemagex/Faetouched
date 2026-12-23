package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Replays what the live script engine did (prototypes/gases/traces, whose README gives the format) and expects the same
 * cells, the same number of updates and the same number of random numbers after every tick. Only the traces recorded
 * without reactions: this engine has none yet.
 */
class TraceReplayTest {

    private static final Path DATA = Path.of(System.getProperty("effluvia.traces"));
    private static final int START_TIME = 100;
    private static final String AIR_NAME = "minecraft:air";

    private static final List<Gas> GASES = new ArrayList<>();
    private static final Map<String, Integer> INDEX = new HashMap<>();
    private static final List<String> SETTLED = new ArrayList<>();

    @TestFactory
    Collection<DynamicTest> movesAsTheScriptDid() throws IOException {
        assertTrue(Files.isDirectory(DATA), "the recorded gas traces are missing: there is no folder " + DATA
                + ". They are in the repository at prototypes/gases/traces/data, and a copy of suite/ needs them beside it");
        if (GASES.isEmpty()) {
            readGases();
        }
        final List<DynamicTest> tests = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(DATA, "*.json")) {
            for (final Path file : files) {
                final JsonElement all = json(file);
                if (all.isJsonArray()) {
                    for (final JsonElement trace : all.getAsJsonArray()) {
                        final JsonObject t = trace.getAsJsonObject();
                        if (!t.get("reactions").getAsBoolean()) {
                            tests.add(DynamicTest.dynamicTest(t.get("id").getAsString(), () -> replay(t)));
                        }
                    }
                }
            }
        }
        assertTrue(tests.size() >= 100, "only " + tests.size() + " movement traces were found in " + DATA);
        return tests;
    }

    private static JsonElement json(final Path file) throws IOException {
        try (Reader r = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(r);
        }
    }

    private static void readGases() throws IOException {
        for (final JsonElement e : json(DATA.resolve("tables.json")).getAsJsonObject().getAsJsonArray("gases")) {
            final JsonObject g = e.getAsJsonObject();
            final boolean rising = g.get("dir").getAsInt() > 0;
            final Map<String, Integer> ceilings = new HashMap<>();
            if (g.has("ceilings")) {
                g.getAsJsonObject("ceilings").entrySet().forEach(c -> ceilings.put(c.getKey(), c.getValue().getAsInt()));
            }
            final JsonObject settles = g.getAsJsonObject("settles");
            final String key = g.get("key").getAsString();
            INDEX.put(key, GASES.size());
            GASES.add(new Gas(key, rising, g.get("density").getAsInt(), g.get("interval").getAsInt(),
                    g.has("drift") ? g.get("drift").getAsDouble() : rising ? Gas.DRIFT_RISING : Gas.DRIFT_SINKING,
                    !g.has("ceiling") ? Gas.NO_CEILING : "top".equals(g.get("ceiling").getAsString()) ? Gas.WORLD_TOP : g.get("ceiling").getAsInt(),
                    ceilings, settles == null ? 0 : settles.get("after").getAsInt()));
            SETTLED.add(settles == null ? null : settles.getAsJsonObject("into").get("fluid").getAsString());
        }
    }

    private static void replay(final JsonObject trace) {
        final JsonObject palette = trace.getAsJsonObject("palette");
        final List<World> worlds = new ArrayList<>();
        for (final JsonElement e : trace.getAsJsonArray("levels")) {
            worlds.add(new World(e.getAsJsonObject(), palette));
        }
        final Map<Integer, List<String[]>> actions = new TreeMap<>();
        trace.getAsJsonArray("actions").forEach(a -> {
            final String[] p = a.getAsString().split(" ");
            actions.computeIfAbsent(Integer.parseInt(p[0]), n -> new ArrayList<>()).add(p);
        });
        final Map<Integer, JsonObject> recorded = new HashMap<>();
        trace.getAsJsonArray("record").forEach(r -> recorded.put(r.getAsJsonObject().get("n").getAsInt(), r.getAsJsonObject()));
        final Numbers random = new Numbers(trace.get("seed").getAsInt());
        final GasEngine engine = new GasEngine(random::next);
        final JsonObject end = trace.getAsJsonObject("end");
        final List<String> refused = new ArrayList<>();

        final int ticks = end.get("ticks").getAsInt();
        for (int n = 1; n <= ticks; n++) {
            final List<Map<Long, String>> before = worlds.stream().map(w -> (Map<Long, String>) new HashMap<>(w.blocks)).toList();
            final int drawn = random.drawn;
            worlds.forEach(w -> w.events.clear());
            final List<Runnable> randomTicks = new ArrayList<>();
            final long now = START_TIME + n;
            for (final String[] a : actions.getOrDefault(n, List.of())) {
                act(worlds.get(Integer.parseInt(a[1])), a, now - 1, refused, randomTicks);
            }
            randomTicks.forEach(Runnable::run);
            final int updates = engine.tick(worlds.stream().map(w -> w.level).toList(), now);

            final JsonObject r = recorded.getOrDefault(n, new JsonObject());
            final String at = "tick " + n + ": ";
            assertEquals(strings(r, "set"), changes(before, worlds), at + "cells");
            assertEquals(r.has("updates") ? r.get("updates").getAsInt() : 0, updates, at + "updates");
            assertEquals(r.has("draws") ? r.get("draws").getAsInt() : 0, random.drawn - drawn, at + "random numbers");
            assertEquals(strings(r, "events"), events(worlds), at + "events");
            final boolean over = n >= ((TreeMap<Integer, ?>) actions).lastKey() && worlds.stream().allMatch(w -> w.level.queued() == 0);
            assertEquals(n == ticks && end.get("queued").getAsInt() == 0, over, at + "the queue is empty");
        }
        assertEquals(end.get("queued").getAsInt(), worlds.stream().mapToInt(w -> w.level.queued()).sum(), "cells still queued");
        assertEquals(strings(end, "refused"), refused, "refused");
        for (final String pipe : strings(end, "pipes")) {
            final String[] p = pipe.split(" ");
            assertEquals(Integer.parseInt(p[4]), worlds.get(0).level.pouredAt(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), INDEX.get(p[3])), pipe);
        }
    }

    private static void act(final World w, final String[] a, final long now, final List<String> refused, final List<Runnable> randomTicks) {
        final int x = Integer.parseInt(a[3]);
        final int y = Integer.parseInt(a[4]);
        final int z = Integer.parseInt(a[5]);
        switch (a[2]) {
            case "add" -> {
                final int left = w.level.add(x, y, z, INDEX.get(a[6]), Integer.parseInt(a[7]), now);
                if (left > 0) {
                    refused.add(String.join(" ", a) + " -> " + left);
                }
            }
            case "take" -> w.level.take(x, y, z, Integer.parseInt(a[6]), now);
            case "wake" -> w.level.wake(x, y, z, now);
            case "break" -> {
                w.level.blockChanged(x, y, z, now);
                w.set(x, y, z, AIR_NAME);
            }
            case "place" -> {
                w.set(x, y, z, a[6]);
                w.level.blockChanged(x, y, z, now);
            }
            case "set" -> w.set(x, y, z, a[6]);
            case "random" -> randomTicks.add(() -> w.level.wake(x, y, z, now + 1));
            case "hold" -> w.level.hold(x, y, z, Long.parseLong(a[6]));
            case "pipe" -> w.level.pour(x, y, z, INDEX.get(a[6]), Integer.parseInt(a[7]));
            default -> throw new IllegalArgumentException("unknown action " + String.join(" ", a));
        }
    }

    private static List<String> strings(final JsonObject o, final String key) {
        final JsonArray a = o.getAsJsonArray(key);
        return a == null ? List.of() : a.asList().stream().map(JsonElement::getAsString).toList();
    }

    /** The cells that differ from the tick before, by world, then y, z, x. */
    private static List<String> changes(final List<Map<Long, String>> before, final List<World> worlds) {
        final List<String> out = new ArrayList<>();
        for (int i = 0; i < worlds.size(); i++) {
            final Map<Long, String> was = before.get(i);
            final Map<Long, String> is = worlds.get(i).blocks;
            final String prefix = i == 0 ? "" : "#" + i + " ";
            final Map<Long, String> all = new HashMap<>(was);
            all.putAll(is);
            all.keySet().stream().filter(p -> !is.getOrDefault(p, AIR_NAME).equals(was.getOrDefault(p, AIR_NAME)))
                    .sorted(Comparator.<Long>comparingInt(Pos::y).thenComparingInt(Pos::z).thenComparingInt(Pos::x))
                    .forEach(p -> out.add(prefix + Pos.x(p) + " " + Pos.y(p) + " " + Pos.z(p) + " " + is.getOrDefault(p, AIR_NAME)));
        }
        return out;
    }

    private static List<String> events(final List<World> worlds) {
        final List<String> out = new ArrayList<>();
        for (int i = 0; i < worlds.size(); i++) {
            final String prefix = i == 0 ? "" : "#" + i + " ";
            out.addAll(worlds.get(i).events.stream().map(e -> prefix + e).collect(Collectors.toList()));
        }
        return out;
    }

    /** A box of named blocks. Beside it everything is blocked. */
    private static final class World implements CellAccess {
        final Map<Long, String> blocks = new HashMap<>();
        final List<String> events = new ArrayList<>();
        final GasLevel level;
        private final int[] size = new int[3];
        private final JsonObject palette;

        World(final JsonObject def, final JsonObject palette) {
            this.palette = palette;
            for (int i = 0; i < 3; i++) {
                size[i] = def.getAsJsonArray("size").get(i).getAsInt();
            }
            for (final String line : strings(def, "blocks")) {
                final String[] p = line.split(" ");
                for (int x = Integer.parseInt(p[0]); x <= Integer.parseInt(p[3]); x++) {
                    for (int y = Integer.parseInt(p[1]); y <= Integer.parseInt(p[4]); y++) {
                        for (int z = Integer.parseInt(p[2]); z <= Integer.parseInt(p[5]); z++) {
                            set(x, y, z, p[6]);
                        }
                    }
                }
            }
            for (final String line : strings(def, "gas")) {
                final String[] p = line.split(" ");
                set(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), p[3]);
            }
            level = new GasLevel(this, GASES, def.get("dimension").getAsString(), 0, size[1] - 1, def.get("ultraWarm").getAsBoolean());
        }

        boolean set(final int x, final int y, final int z, final String name) {
            if (y < 0 || y >= size[1]) {
                return false;
            }
            final long pos = Pos.of(x, y, z);
            final String was = AIR_NAME.equals(name) ? blocks.remove(pos) : blocks.put(pos, name);
            return !name.equals(was == null ? AIR_NAME : was);
        }

        @Override
        public int read(final int x, final int y, final int z) {
            if (x < 0 || x >= size[0] || y < 0 || y >= size[1] || z < 0 || z >= size[2]) {
                return BLOCKED;
            }
            final String name = blocks.get(Pos.of(x, y, z));
            if (name == null) {
                return AIR;
            }
            final int colon = name.indexOf(':');
            final Integer gas = INDEX.get(name.substring(0, colon));
            if (gas != null) {
                return CellAccess.gas(gas, Integer.parseInt(name.substring(colon + 1)));
            }
            return strings(palette.getAsJsonObject(name), "tags").stream().anyMatch(t -> t.endsWith(":gas_permeable")) ? PERMEABLE : BLOCKED;
        }

        @Override
        public boolean write(final int x, final int y, final int z, final int cell, final int had) {
            assertEquals(read(x, y, z), had, "what the engine says it last read at " + x + " " + y + " " + z);
            return set(x, y, z, cell == AIR ? AIR_NAME : GASES.get(CellAccess.gasOf(cell)).key() + ":" + CellAccess.layersOf(cell));
        }

        @Override
        public boolean settle(final int x, final int y, final int z, final int gas) {
            events.add(x + " " + y + " " + z + " minecraft:fluid_place");
            return set(x, y, z, SETTLED.get(gas));
        }
    }

    /** The recorder's random numbers: mulberry32. */
    private static final class Numbers {
        private int state;
        int drawn;

        Numbers(final int seed) {
            state = seed;
        }

        double next() {
            drawn++;
            state += 0x6D2B79F5;
            int t = (state ^ state >>> 15) * (1 | state);
            t = t + (t ^ t >>> 7) * (61 | t) ^ t;
            return ((t ^ t >>> 14) & 0xFFFFFFFFL) / 4294967296.0;
        }
    }
}
