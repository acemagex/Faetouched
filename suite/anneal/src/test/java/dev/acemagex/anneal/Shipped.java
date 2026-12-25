package dev.acemagex.anneal;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.Definitions.Files;
import dev.acemagex.anneal.data.Definitions.Loaded;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;

/** The files the mod ships, read as the game reads them, with item names in place of items. */
public final class Shipped {

    private static final Path DATA = Path.of(System.getProperty("anneal.data"), "anneal");

    private Shipped() {
    }

    public static Files files() {
        return new Files(folder("anneal/metal"), folder("anneal/work"), folder("anneal/fire"), folder("anneal/bath"),
                folder("anneal/bloomery"), folder("anneal/charge"), folder("anneal/fuel"), List.of());
    }

    public static Definitions<String> definitions() {
        final List<String> log = new ArrayList<>();
        final Loaded<String, JsonElement> loaded = Definitions.read(files(), Codec.STRING, item -> 64, DataResult::success, json -> true, log::add);
        if (!log.isEmpty()) throw new AssertionError("a shipped file was refused: " + log);
        return loaded.definitions();
    }

    /** The same as a client has it: written as the game writes it to the wire, and read again. */
    public static Definitions<String> sent(final Definitions<String> server) {
        final Codec<Definitions<String>> codec = Definitions.codec(Codec.STRING);
        return codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, server).getOrThrow()).getOrThrow();
    }

    private static Map<ResourceLocation, JsonElement> folder(final String name) {
        final Path root = DATA.resolve(name);
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        try (Stream<Path> found = java.nio.file.Files.walk(root)) {
            for (final Path f : found.filter(p -> p.toString().endsWith(".json")).toList()) {
                final String path = root.relativize(f).toString().replace('\\', '/');
                out.put(ResourceLocation.fromNamespaceAndPath("anneal", path.substring(0, path.length() - ".json".length())), JsonParser.parseString(java.nio.file.Files.readString(f)));
            }
        } catch (final IOException ex) {
            throw new AssertionError("no shipped files under " + root.toAbsolutePath(), ex);
        }
        if (out.isEmpty()) throw new AssertionError("no shipped files under " + root.toAbsolutePath());
        return out;
    }
}
