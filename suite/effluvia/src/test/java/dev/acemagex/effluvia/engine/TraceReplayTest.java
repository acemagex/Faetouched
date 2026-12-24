package dev.acemagex.effluvia.engine;

import static dev.acemagex.effluvia.engine.TraceWorld.strings;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.effluvia.data.PackFiles;
import java.io.IOException;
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
import java.util.function.Function;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Replays what the live script engine did (prototypes/gases/traces, whose README gives the format) and expects the same
 * cells, crops, vibrations, explosions and particles, the same number of updates and the same number of random numbers
 * after every tick. The gases and the reactions come from the pack's own data files.
 */
class TraceReplayTest {

    private static final int START_TIME = 100;

    private static PackFiles pack;

    @BeforeAll
    static void read() throws IOException {
        pack = PackFiles.read();
        assertEquals(Map.of(), pack.loaded().refused());
    }

    @TestFactory
    Collection<DynamicTest> doesAsTheScriptDid() throws IOException {
        final Rules all = Rules.of(pack.loaded().definitions());
        final Rules none = Rules.none(all.gases);
        final List<DynamicTest> tests = new ArrayList<>();
        int reacting = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(pack.traces(), "*.json")) {
            for (final Path file : files) {
                final JsonElement traces = PackFiles.json(file);
                if (!traces.isJsonArray()) {
                    continue;
                }
                for (final JsonElement trace : traces.getAsJsonArray()) {
                    final JsonObject t = trace.getAsJsonObject();
                    final boolean reactions = t.get("reactions").getAsBoolean();
                    reacting += reactions ? 1 : 0;
                    tests.add(DynamicTest.dynamicTest(t.get("id").getAsString(), () -> replay(t, reactions ? all : none)));
                }
            }
        }
        assertTrue(reacting >= 330 && tests.size() - reacting >= 100, "only " + tests.size() + " traces, " + reacting + " with reactions, were found in " + pack.traces());
        return tests;
    }

    private static void replay(final JsonObject trace, final Rules rules) {
        final JsonObject palette = trace.getAsJsonObject("palette");
        final List<TraceWorld> worlds = new ArrayList<>();
        for (final JsonElement e : trace.getAsJsonArray("levels")) {
            worlds.add(new TraceWorld(pack, rules, e.getAsJsonObject(), palette));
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
            final List<Map<Long, Integer>> crops = worlds.stream().map(w -> (Map<Long, Integer>) new HashMap<>(w.crops)).toList();
            worlds.forEach(w -> List.of(w.events, w.explosions, w.particles).forEach(List::clear));
            final List<Runnable> randomTicks = new ArrayList<>();
            final long now = START_TIME + n;
            worlds.forEach(w -> w.now = now - 1);
            for (final String[] a : actions.getOrDefault(n, List.of())) {
                act(worlds.get(Integer.parseInt(a[1])), a, now - 1, refused, randomTicks);
            }
            randomTicks.forEach(Runnable::run);
            worlds.forEach(w -> w.now = now);
            final int updates = engine.tick(worlds.stream().map(w -> w.level).toList(), now);

            final JsonObject r = recorded.getOrDefault(n, new JsonObject());
            final String at = "tick " + n + ": ";
            assertEquals(strings(r, "set"), changes(before, worlds), at + "cells");
            assertEquals(r.has("updates") ? r.get("updates").getAsInt() : 0, updates, at + "updates");
            assertEquals(r.has("draws") ? r.get("draws").getAsInt() : 0, random.drawn - drawn, at + "random numbers");
            assertEquals(strings(r, "events"), said(worlds, w -> w.events), at + "events");
            assertEquals(strings(r, "explosions"), said(worlds, w -> w.explosions), at + "explosions");
            assertEquals(strings(r, "particles"), said(worlds, w -> w.particles), at + "particles");
            assertEquals(strings(r, "crops"), crops(crops, worlds), at + "crops");
            final boolean over = n >= ((TreeMap<Integer, ?>) actions).lastKey() && worlds.stream().allMatch(w -> w.level.queued() == 0);
            assertEquals(n == ticks && end.get("queued").getAsInt() == 0, over, at + "the queue is empty");
        }
        assertEquals(end.get("queued").getAsInt(), worlds.stream().mapToInt(w -> w.level.queued()).sum(), "cells still queued");
        assertEquals(strings(end, "refused"), refused, "refused");
        for (final String pipe : strings(end, "pipes")) {
            final String[] p = pipe.split(" ");
            assertEquals(Integer.parseInt(p[4]), worlds.get(0).level.pouredAt(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), gas(p[3])), pipe);
        }
    }

    private static void act(final TraceWorld w, final String[] a, final long now, final List<String> refused, final List<Runnable> randomTicks) {
        final int x = Integer.parseInt(a[3]);
        final int y = Integer.parseInt(a[4]);
        final int z = Integer.parseInt(a[5]);
        switch (a[2]) {
            case "add" -> {
                final int left = w.level.add(x, y, z, gas(a[6]), Integer.parseInt(a[7]), now);
                if (left > 0) {
                    refused.add(String.join(" ", a) + " -> " + left);
                }
            }
            case "take" -> w.level.take(x, y, z, Integer.parseInt(a[6]), now);
            case "wake" -> w.level.wake(x, y, z, now);
            case "break" -> {
                w.level.blockChanged(x, y, z, now);
                w.set(x, y, z, TraceWorld.AIR_NAME);
            }
            case "place" -> {
                w.set(x, y, z, a[6]);
                w.level.blockChanged(x, y, z, now);
            }
            case "set" -> w.set(x, y, z, a[6]);
            case "random" -> randomTicks.add(() -> w.level.wake(x, y, z, now + 1));
            case "hold" -> w.level.hold(x, y, z, Long.parseLong(a[6]));
            case "pipe" -> w.level.pour(x, y, z, gas(a[6]), Integer.parseInt(a[7]));
            case "explode" -> w.explode(x, y, z, Double.parseDouble(a[6]), Boolean.parseBoolean(a[7]), a[8].equals("tnt"));
            default -> throw new IllegalArgumentException("unknown action " + String.join(" ", a));
        }
    }

    private static int gas(final String key) {
        final int gas = pack.loaded().definitions().gasIndex(pack.prefix() + key);
        assertTrue(gas >= 0, "there is no gas " + key);
        return gas;
    }

    /** The cells that differ from the tick before, by world, then y, z, x. */
    private static List<String> changes(final List<Map<Long, String>> before, final List<TraceWorld> worlds) {
        final List<String> out = new ArrayList<>();
        for (int i = 0; i < worlds.size(); i++) {
            final Map<Long, String> was = before.get(i);
            final Map<Long, String> is = worlds.get(i).blocks;
            final String prefix = i == 0 ? "" : "#" + i + " ";
            final Map<Long, String> all = new HashMap<>(was);
            all.putAll(is);
            all.keySet().stream().filter(p -> !is.getOrDefault(p, TraceWorld.AIR_NAME).equals(was.getOrDefault(p, TraceWorld.AIR_NAME)))
                    .sorted(Comparator.<Long>comparingInt(Pos::y).thenComparingInt(Pos::z).thenComparingInt(Pos::x))
                    .forEach(p -> out.add(prefix + Pos.x(p) + " " + Pos.y(p) + " " + Pos.z(p) + " " + is.getOrDefault(p, TraceWorld.AIR_NAME)));
        }
        return out;
    }

    private static List<String> said(final List<TraceWorld> worlds, final Function<TraceWorld, List<String>> what) {
        final List<String> out = new ArrayList<>();
        for (int i = 0; i < worlds.size(); i++) {
            final String prefix = i == 0 ? "" : "#" + i + " ";
            what.apply(worlds.get(i)).forEach(e -> out.add(prefix + e));
        }
        return out;
    }

    /** All crops of the last world in which one grew. */
    private static List<String> crops(final List<Map<Long, Integer>> before, final List<TraceWorld> worlds) {
        List<String> out = List.of();
        for (int i = 0; i < worlds.size(); i++) {
            if (!worlds.get(i).crops.equals(before.get(i))) {
                out = worlds.get(i).crops.entrySet().stream()
                        .map(c -> Pos.x(c.getKey()) + " " + Pos.y(c.getKey()) + " " + Pos.z(c.getKey()) + " " + c.getValue()).toList();
            }
        }
        return out;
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
