package lobbydoor;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.RegistryManager;
import net.neoforged.neoforge.registries.RegistrySnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The lobby takes the game's numbers, never the other way round. Joining a server gives the whole game that server's numbering of
 * blocks and items, so a save opened beside the lobby would run with the lobby's. Some mods number their blocks anew at every
 * start, so only the running game knows: it writes its list, and the lobby waits for it before it loads its world.
 */
final class Numbers {
    private static final Logger LOG = LoggerFactory.getLogger("LOBBYROOM");

    private Numbers() {}

    /** In the game, at the title: one line "registry name number" for everything a server would number. */
    static int give() throws IOException {
        List<String> o = new ArrayList<>();
        for (Registry<?> r : BuiltInRegistries.REGISTRY) if (r.doesSync()) lines(r, o);
        Path p = LobbyDoor.shared("numbers.part");
        Files.write(p, o);
        Files.move(p, LobbyDoor.shared("numbers.txt"), StandardCopyOption.REPLACE_EXISTING);
        return o.size();
    }
    private static <T> void lines(Registry<T> r, List<String> o) { for (T t : r) o.add(r.key().location() + " " + r.getKey(t) + " " + r.getId(t)); }

    /** On the lobby's server, before its worlds load. A lobby without the game's numbers must not stand. */
    @SuppressWarnings("unchecked")
    static void take() throws Exception {
        Path f = LobbyDoor.shared("numbers.txt");
        Files.writeString(LobbyDoor.shared("pid.txt"), String.valueOf(ProcessHandle.current().pid()));
        Files.writeString(LobbyDoor.shared("waits.txt"), "");
        LOG.info("NUMBERS WAITING for the game's");
        for (int i = 0; !Files.exists(f); i++) {
            if (i > 6000 || Files.exists(LobbyDoor.shared("stop.txt"))) throw new IllegalStateException("the game gave no numbers");
            Thread.sleep(100);
        }
        Map<String, Map<Integer, ResourceLocation>> game = new HashMap<>();
        for (String l : Files.readAllLines(f)) {
            String[] p = l.split(" ");
            game.computeIfAbsent(p[0], k -> new TreeMap<>()).put(Integer.parseInt(p[2]), ResourceLocation.parse(p[1]));
        }
        Field ids = RegistrySnapshot.class.getDeclaredField("ids");
        ids.setAccessible(true);
        Map<ResourceLocation, RegistrySnapshot> all = new HashMap<>();
        List<String> lacking = new ArrayList<>(), extra = new ArrayList<>();
        int moved = 0, names = 0;
        for (Registry<?> r : BuiltInRegistries.REGISTRY) {
            if (!r.doesSync()) continue;
            Map<Integer, ResourceLocation> want = game.getOrDefault(r.key().location().toString(), Map.of());
            Set<ResourceLocation> known = new HashSet<>(want.values());
            for (ResourceLocation n : r.keySet()) if (!known.contains(n)) extra.add(r.key().location() + " " + n);
            RegistrySnapshot s = new RegistrySnapshot(r, false);
            Map<Integer, ResourceLocation> own = (Map<Integer, ResourceLocation>) ids.get(s);
            for (var e : want.entrySet()) {
                names++;
                if (!r.containsKey(e.getValue())) lacking.add(r.key().location() + " " + e.getValue());
                else if (!e.getValue().equals(own.get(e.getKey()))) moved++;
            }
            own.clear();
            own.putAll(want);
            all.put(r.key().location(), s);
        }
        // NeoForge stops numbering a registry at the first name it lacks
        if (!lacking.isEmpty() || !extra.isEmpty()) throw new IllegalStateException("this server lacks " + lacking.size() + " " + lacking.stream().limit(20).toList() + " and has " + extra.size() + " the game does not " + extra.stream().limit(20).toList());
        int missing = RegistryManager.applySnapshot(all, true).size();
        LOG.info("NUMBERS TAKEN from the game: {} names in {} registries, {} moved, {} missing", names, all.size(), moved, missing);
    }
}
