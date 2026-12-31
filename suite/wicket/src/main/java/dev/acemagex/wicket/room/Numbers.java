package dev.acemagex.wicket.room;

import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.RegistryManager;
import net.neoforged.neoforge.registries.RegistrySnapshot;

/**
 * The castle takes the game's numbers for blocks, items and all else, never the other way round. A player who joins a server
 * gets that server's numbers for the whole game, and some mods number their blocks anew at every start. So the running game
 * writes down its own, and the castle takes them before it loads its world.
 */
public final class Numbers {

    private static final String FILE = "numbers.txt";

    private Numbers() {
    }

    /** In the game, before the castle starts: a line "registry name number" each. Gives the mods whose names are among them. */
    public static Set<String> give(final Path castle) throws IOException {
        final List<String> lines = new ArrayList<>();
        final Set<String> mods = new HashSet<>();
        for (final Registry<?> r : BuiltInRegistries.REGISTRY) if (r.doesSync()) add(r, lines, mods);
        Files.createDirectories(castle);
        Files.write(castle.resolve(FILE), lines);
        return mods;
    }

    private static <T> void add(final Registry<T> r, final List<String> lines, final Set<String> mods) {
        for (final ResourceLocation name : r.keySet()) {
            lines.add(r.key().location() + " " + name + " " + r.getId(r.get(name)));
            mods.add(name.getNamespace());
        }
    }

    /** The game's list: registry, number, name. */
    static Map<ResourceLocation, Map<Integer, ResourceLocation>> read(final Path castle) throws IOException {
        final Map<ResourceLocation, Map<Integer, ResourceLocation>> out = new LinkedHashMap<>();
        for (final String line : Files.readAllLines(castle.resolve(FILE))) {
            final String[] p = line.split(" ");
            out.computeIfAbsent(ResourceLocation.parse(p[0]), k -> new TreeMap<>()).put(Integer.parseInt(p[2]), ResourceLocation.parse(p[1]));
        }
        return out;
    }

    /**
     * On the castle's server, before its world loads. Gives how many names it took; a castle that lacks one must not stand.
     * A whole list of names that the castle doesn't know does no harm: it says nothing about it, and the game keeps its own.
     */
    static int take(final Path castle) throws IOException {
        final Map<ResourceLocation, Map<Integer, ResourceLocation>> game = read(castle);
        final Map<ResourceLocation, RegistrySnapshot> all = new HashMap<>();
        final List<String> lacking = new ArrayList<>(), extra = new ArrayList<>();
        int names = 0;
        for (final Registry<?> r : BuiltInRegistries.REGISTRY) {
            if (!r.doesSync()) continue;
            final ResourceLocation id = r.key().location();
            final Map<Integer, ResourceLocation> want = game.getOrDefault(id, Map.of());
            final Set<ResourceLocation> known = new HashSet<>(want.values());
            for (final ResourceLocation n : r.keySet()) if (!known.contains(n)) extra.add(id + " " + n);
            for (final ResourceLocation n : known) if (!r.containsKey(n)) lacking.add(id + " " + n);
            names += want.size();
            all.put(id, snapshot(want, new RegistrySnapshot(r, false).getAliases()));
        }
        // NeoForge stops numbering a registry at the first name it lacks
        if (!lacking.isEmpty() || !extra.isEmpty()) {
            throw new IllegalStateException("the castle lacks " + lacking.size() + " names of the game " + some(lacking) + " and has " + extra.size() + " that the game lacks " + some(extra));
        }
        RegistryManager.applySnapshot(all, true);
        return names;
    }

    private static List<String> some(final List<String> names) {
        return names.stream().limit(20).toList();
    }

    /** A snapshot can only be filled the way it comes over the network. */
    private static RegistrySnapshot snapshot(final Map<Integer, ResourceLocation> ids, final Map<ResourceLocation, ResourceLocation> aliases) {
        final FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        try {
            b.writeMap(ids, FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeResourceLocation);
            b.writeMap(aliases, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeResourceLocation);
            return RegistrySnapshot.STREAM_CODEC.decode(b);
        } finally {
            b.release();
        }
    }
}
