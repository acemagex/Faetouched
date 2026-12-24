package dev.acemagex.handandhearth.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.handandhearth.data.Definitions.Files;
import dev.acemagex.handandhearth.data.Definitions.Loaded;
import dev.acemagex.handandhearth.data.Definitions.Readers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/** Reads files as the server does, with an item being its name and stand-ins for what Heddle and NeoForge read. */
final class Read {

    final List<String> errors = new ArrayList<>();
    final List<String> warnings = new ArrayList<>();
    final Loaded<String, JsonElement, JsonElement, JsonElement> loaded;

    Read(final Files files) {
        this.loaded = Definitions.read(files, new Readers<>(Codec.STRING, json -> rule(json, "a quantity"), json -> rule(json, "an outcome"), Read::look, Read::holds), errors::add, warnings::add);
    }

    Definitions<String> data() {
        return loaded.definitions();
    }

    private static DataResult<JsonElement> rule(final JsonElement json, final String what) {
        return json.isJsonObject() && !json.getAsJsonObject().has("type") ? DataResult.error(() -> what + " has a type") : DataResult.success(json);
    }

    private static DataResult<JsonElement> look(final JsonElement json) {
        return json.isJsonObject() && json.getAsJsonObject().has("item") ? DataResult.success(json) : DataResult.error(() -> "a look names an item");
    }

    /** Stands in for the game's own conditions: "yes", "no", or one it cannot read. */
    private static boolean holds(final JsonObject json) {
        final String c = json.get(Definitions.CONDITIONS).getAsString();
        if (c.equals("odd")) throw new IllegalStateException("no such condition");
        return c.equals("yes");
    }

    /** One station, {@code test:station}, and processes {@code test:p0}, {@code test:p1} and so on. */
    static Read of(final String station, final String... processes) {
        final Map<ResourceLocation, JsonElement> all = new TreeMap<>();
        for (int i = 0; i < processes.length; i++) all.put(ResourceLocation.parse("test:p" + i), JsonParser.parseString(processes[i]));
        return new Read(new Files(Map.of(ResourceLocation.parse("test:station"), JsonParser.parseString(station)), all, List.of()));
    }

    /** The files the jar ships. */
    static Files shipped() {
        return new Files(folder(Definitions.STATIONS), folder(Definitions.PROCESSES), List.of());
    }

    private static Map<ResourceLocation, JsonElement> folder(final String folder) {
        final Path at = Path.of(System.getProperty("handandhearth.data"), "handandhearth", folder);
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        try (Stream<Path> files = java.nio.file.Files.walk(at)) {
            for (final Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                final String path = at.relativize(f).toString().replace('\\', '/').replace(".json", "");
                out.put(ResourceLocation.fromNamespaceAndPath("handandhearth", path), JsonParser.parseString(java.nio.file.Files.readString(f)));
            }
        } catch (final IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out;
    }
}
