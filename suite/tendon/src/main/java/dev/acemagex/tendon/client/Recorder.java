package dev.acemagex.tendon.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.acemagex.tendon.core.Tally;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** {@code /tendon record}: counts how the fitted creatures' feet stand until it is stopped, then writes it to a file. Client thread. Internal. */
final class Recorder {

    private record Counted(String entity, Tally tally) {}

    private final Map<UUID, Counted> counted = new LinkedHashMap<>();
    private long nanos;
    private int frames;
    private boolean on;

    boolean on() {
        return on;
    }

    void start() {
        counted.clear();
        nanos = 0;
        frames = 0;
        on = true;
    }

    /** A frame has ended, {@code spent} nanoseconds of it Tendon's. */
    void frame(final long spent) {
        if (!on) return;
        nanos += spent;
        frames++;
    }

    void add(final UUID id, final String entity, final Creatures.Shown s) {
        if (on && s.walker.working()) counted.computeIfAbsent(id, k -> new Counted(entity, new Tally())).tally.add(s.walker, s.time, s.position.y);
    }

    /** Stops, and writes what was counted to {@code tendon-records/} in the game's folder. */
    Path stop(final Path game) throws IOException {
        on = false;
        final JsonObject o = new JsonObject();
        o.addProperty("frames", frames);
        o.addProperty("milliseconds_a_frame", Math.round(nanos / 1e6 / Math.max(1, frames) * 1e4) / 1e4);
        final JsonArray all = new JsonArray();
        counted.forEach((id, c) -> {
            final JsonObject one = new JsonObject();
            one.addProperty("entity", c.entity);
            c.tally.report().entrySet().forEach(e -> one.add(e.getKey(), e.getValue()));
            all.add(one);
        });
        o.add("creatures", all);
        counted.clear();
        final Path to = game.resolve("tendon-records").resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss")) + ".json");
        Files.createDirectories(to.getParent());
        Files.writeString(to, new GsonBuilder().setPrettyPrinting().create().toJson(o) + "\n");
        return to;
    }
}
