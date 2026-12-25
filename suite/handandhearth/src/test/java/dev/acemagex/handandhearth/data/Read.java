package dev.acemagex.handandhearth.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.handandhearth.data.Definitions.Files;
import dev.acemagex.handandhearth.data.Definitions.Game;
import dev.acemagex.handandhearth.data.Definitions.Kind;
import dev.acemagex.handandhearth.data.Definitions.Loaded;
import dev.acemagex.handandhearth.data.Definitions.Readers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/** Reads files as the server does, with an item being its name and stand-ins for what Heddle and NeoForge read. */
public final class Read {

    public final List<String> errors = new ArrayList<>();
    final List<String> warnings = new ArrayList<>();
    final Loaded<String, JsonElement, JsonElement, JsonElement> loaded;

    /** @param block what the block of a station is */
    Read(final Files files, final Function<ResourceLocation, Optional<Kind>> block) {
        this.loaded = Definitions.read(files, new Readers<>(Codec.STRING, json -> rule(json, "a quantity"), json -> rule(json, "an outcome"), Read::look, Read::holds, new Game<>() {
            /** A cake or a stew lies alone, an egg with fifteen others. */
            @Override
            public int stack(final String item) {
                return item.endsWith("cake") || item.endsWith("stew") ? 1 : item.equals("egg") ? 16 : 64;
            }

            @Override
            public boolean fluid(final ResourceLocation id) {
                return !id.getPath().equals("dry");
            }

            @Override
            public Optional<Kind> block(final ResourceLocation station) {
                return block.apply(station);
            }
        }), errors::add, warnings::add);
    }

    public Definitions<String> data() {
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
    public static Read of(final String station, final String... processes) {
        return at(null, station, processes);
    }

    /** The same with a block of this kind for the station; null for none that is there. */
    static Read at(@Nullable final Kind kind, final String station, final String... processes) {
        final Map<ResourceLocation, JsonElement> all = new TreeMap<>();
        for (int i = 0; i < processes.length; i++) all.put(ResourceLocation.parse("test:p" + i), JsonParser.parseString(processes[i]));
        return new Read(new Files(Map.of(ResourceLocation.parse("test:station"), JsonParser.parseString(station)), all, List.of()), id -> Optional.ofNullable(kind));
    }

    /** The files the jar ships, with their blocks. */
    public static Read shipped() {
        return new Read(new Files(folder(Definitions.STATIONS), folder(Definitions.PROCESSES), List.of()), id -> Optional.of(switch (id.getPath()) {
            case "trial_vessel" -> Kind.vessel(4000);
            case "trial_wheel" -> Kind.places(true, Set.of("wheel"));
            case "trial_rack", "trial_heap" -> Kind.places(false, Set.of());
            default -> Kind.places(true, Set.of());
        }));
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
