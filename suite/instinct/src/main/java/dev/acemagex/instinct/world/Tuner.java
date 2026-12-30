package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.tune.Changes;
import dev.acemagex.instinct.core.tune.Desk;
import dev.acemagex.instinct.core.tune.Dial;
import dev.acemagex.instinct.core.tune.Dials;
import dev.acemagex.instinct.tool.Stories;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Turns the numbers of the creatures' files while the game runs (suite/instinct/docs/tuning.md): for operators, held against
 * the checker first, and true for every living creature of the kind from its next tick on. Nothing is kept until it is saved,
 * into the very file it was read from. While nobody turns anything it does nothing.
 */
public final class Tuner {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int MAY = 2;
    /** Ticks for which a number must rest before the game's log says what it came to: one that is dragged along is turned in each. */
    private static final int RESTS = 20;
    /** No number of a creature is of any use beyond this, whatever it is. */
    private static final double MOST = 100_000;
    /** Blocks within which one who named no creature is given the nearest one's numbers. */
    private static final double REACH = 64;
    /** How the names of data packs begin: the game's own for one in the world's folder, and those inside a mod. */
    private static final String FOLDER = "file/";
    private static final String JAR = "mod/";
    private static final String REFUSED = "Only an operator may tune creatures";

    /** A number that was turned, and that the log has not told of yet. */
    private record Turned(double from, double to, String by, int at) {
    }

    private final Minds minds;
    /** Who has which kind of creature's numbers before them. */
    private final Map<UUID, String> open = new LinkedHashMap<>();
    private final Map<Dial.Key, Turned> untold = new LinkedHashMap<>();
    private boolean loaded;

    Tuner(final Minds minds) {
        this.minds = minds;
    }

    public void register(final IEventBus mod, final IEventBus game) {
        mod.addListener(RegisterPayloadHandlersEvent.class, e -> TuneNet.register(e, this::open, this::act));
        game.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        game.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> open.remove(e.getEntity().getUUID()));
        game.addListener(ServerStoppedEvent.class, e -> {
            untold.forEach(Tuner::tell);
            untold.clear();
            open.clear();
        });
    }

    /** The files were loaded again: whoever has some before them is shown them anew. */
    void loaded() {
        loaded = true;
    }

    private void tick(final MinecraftServer server) {
        if (loaded) {
            loaded = false;
            for (final UUID id : List.copyOf(open.keySet())) {
                final ServerPlayer who = server.getPlayerList().getPlayer(id);
                if (who == null) continue;
                try {
                    show(who);
                } catch (final RuntimeException ex) { // a tick of the server must not end by what one looks at
                    LOG.error("Instinct: the numbers of {} can't be shown", open.remove(id), ex);
                }
            }
        }
        if (untold.isEmpty()) return;
        untold.entrySet().removeIf(e -> {
            if (server.getTickCount() - e.getValue().at < RESTS) return false;
            tell(e.getKey(), e.getValue());
            return true;
        });
    }

    private static void tell(final Dial.Key k, final Turned t) {
        if (t.from != t.to) LOG.info("Instinct: {} turned {} from {} to {}", t.by, k, Json.number(t.from), Json.number(t.to));
    }

    // ---- what one who tunes asks for ----

    void open(final ServerPlayer who, final TuneNet.Open asked) {
        if (!may(who)) return;
        if (asked.creature().isEmpty()) {
            open.remove(who.getUUID());
            return;
        }
        open.put(who.getUUID(), asked.creature());
        show(who);
    }

    private boolean may(final ServerPlayer who) {
        if (who.hasPermissions(MAY)) return true;
        open.remove(who.getUUID());
        send(who, TuneNet.Now.of(Desk.write(Changes.NONE, Map.of()), REFUSED, false));
        return false;
    }

    private void show(final ServerPlayer who) {
        desk(who);
        send(who, TuneNet.Now.of(is(), "", true));
    }

    private void desk(final ServerPlayer who) {
        final List<Trees.Grown> all = new ArrayList<>(minds.trees.all());
        all.sort((a, b) -> a.creature().compareTo(b.creature()));
        final String wanted = open.get(who.getUUID());
        final Trees.Grown of = all.stream().filter(g -> g.creature().toString().equals(wanted)).findFirst().orElseGet(() -> near(who, all));
        final Desk desk = of == null ? Desk.NONE : desk(of);
        send(who, new TuneNet.Desk(all.stream().map(g -> g.creature().toString()).toList(), desk.write()));
    }

    /** Those of whoever has a mind and is nearest, for one who named nobody; else the first. */
    @Nullable
    private Trees.Grown near(final ServerPlayer who, final List<Trees.Grown> all) {
        return who.serverLevel().getEntitiesOfClass(Mob.class, who.getBoundingBox().inflate(REACH), m -> minds.of(m) != null).stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(who)))
                .map(m -> minds.trees.of(m.getType())).orElse(all.isEmpty() ? null : all.get(0));
    }

    /** Every number of a creature's own files, of its group's and of its guardian's, as they were read. */
    Desk desk(final Trees.Grown of) {
        final Trees.Grown plain = minds.trees.plain(of);
        final List<Dial> dials = new ArrayList<>(Dials.tree(plain.file().toString(), plain.tree(), plain.text()));
        for (final Map.Entry<String, String> e : plain.beside().entrySet()) {
            if (!e.getKey().endsWith(".declares.json")) dials.addAll(Dials.file(Trees.beside(plain.file(), e.getKey()).toString(), "body", e.getValue()));
        }
        final Trees.Grouped group = minds.trees.groups().get(of.creature().toString());
        if (group != null) dials.addAll(Dials.file(group.file().toString(), "group", minds.trees.says(group)));
        for (final Trees.Haunted h : minds.trees.haunts()) {
            if (h.haunt().creature.equals(of.creature().toString())) dials.addAll(Dials.file(h.file().toString(), "guardian", minds.trees.base(h.file())));
        }
        return Desk.of(of.creature().toString(), plain.tree(), dials);
    }

    void act(final ServerPlayer who, final TuneNet.Act act) {
        if (!may(who)) return;
        if (minds.loading()) {
            send(who, TuneNet.Now.of(is(), "The creatures' files are being loaded: try again in a moment", false));
            return;
        }
        final String by = who.getGameProfile().getName();
        final Dial.Key key = new Dial.Key(act.file(), act.place());
        final Changes now = minds.trees.changes();
        List<String> faults = List.of();
        String done = "";
        switch (act.what()) {
            case TuneNet.Act.TURN -> faults = turn(who.server, key, act.value(), by);
            case TuneNet.Act.BACK -> faults = change(who.server, now.without(List.of(key)), by);
            case TuneNet.Act.ALL_BACK -> {
                faults = change(who.server, Changes.NONE, by);
                for (final Trees.Grown g : minds.trees.all()) if (!g.tree().off.isEmpty()) switched(who.server, g, Set.of(), by);
            }
            case TuneNet.Act.SWITCH, TuneNet.Act.DO -> {
                final Trees.Grown g = minds.trees.all().stream().filter(x -> x.creature().toString().equals(act.file())).findFirst().orElse(null);
                final String name = act.place().isEmpty() ? "" : act.place().get(0);
                if (g == null || !g.tree().switches().contains(name)) faults = List.of("There is no " + name + " in " + act.file());
                else if (act.what().equals(TuneNet.Act.DO)) faults = send(who, g, name, (int) act.value(), by);
                else {
                    final Set<String> off = new HashSet<>(g.tree().off);
                    if (act.value() == 0) off.add(name);
                    else off.remove(name);
                    switched(who.server, g, off, by);
                }
            }
            case TuneNet.Act.SAVE -> {
                final List<String> said = new ArrayList<>();
                faults = save(who.server, by, said);
                done = String.join("\n", said);
                // the files say something else now, so whoever has their numbers before them is given those
                if (!said.isEmpty()) for (final UUID id : List.copyOf(open.keySet())) if (who.server.getPlayerList().getPlayer(id) instanceof ServerPlayer p) desk(p);
            }
            default -> {
                return;
            }
        }
        final byte[] changes = is();
        for (final UUID id : open.keySet()) {
            final ServerPlayer p = who.server.getPlayerList().getPlayer(id);
            if (p != null && p != who) send(p, TuneNet.Now.of(changes, "", true));
        }
        send(who, TuneNet.Now.of(changes, faults.isEmpty() ? done : String.join("\n", faults), faults.isEmpty()));
    }

    private static void send(final ServerPlayer who, final CustomPacketPayload what) {
        if (who.connection != null && who.connection.hasChannel(what)) PacketDistributor.sendToPlayer(who, what);
    }

    // ---- turning ----

    /** Gives a number of a file another value for every creature that goes by it; else why not, and nothing is changed. */
    List<String> turn(final MinecraftServer server, final Dial.Key key, final double to, final String by) {
        final ResourceLocation file = ResourceLocation.tryParse(key.file());
        final String stuck = file == null ? null : minds.trees.stuck(file);
        if (stuck != null) return List.of(stuck);
        final Double says = file == null ? null : minds.trees.number(file, key.place());
        if (says == null) return List.of("There is no number " + key);
        if (!Double.isFinite(to)) return List.of("That is no number");
        if (Math.abs(to) > MOST && Math.abs(to) > Math.abs(says)) return List.of(key + " cannot be beyond " + Json.number(MOST)); // nor on that: a range of a million blocks holds the server up
        if (to < 0 && says >= 0) return List.of(key + " cannot be below 0"); // the checker has no word on most of them
        return change(server, minds.trees.changes().with(key, says, to, by), by);
    }

    private List<String> change(final MinecraftServer server, final Changes next, final String by) {
        final Changes was = minds.trees.changes();
        final List<String> faults = minds.trees.tune(next);
        if (!faults.isEmpty()) return faults;
        final Map<Dial.Key, Turned> turned = new LinkedHashMap<>();
        for (final Changes c : List.of(was, next)) {
            for (final Map.Entry<Dial.Key, Changes.Change> e : c.all().entrySet()) {
                final Dial.Key k = e.getKey();
                final double from = was.all().containsKey(k) ? was.all().get(k).to() : e.getValue().from();
                final double to = next.all().containsKey(k) ? next.all().get(k).to() : e.getValue().from();
                if (from != to) turned.put(k, new Turned(from, to, by, server.getTickCount()));
            }
        }
        if (turned.isEmpty()) return faults;
        turned.forEach((k, t) -> untold.merge(k, t, (a, b) -> new Turned(a.from, b.to, b.by, b.at)));
        minds.packs.tune(minds.trees.groups());
        for (final ServerLevel level : server.getAllLevels()) for (final Entity e : level.getAllEntities()) tune(minds.of(e), turned);
        return faults;
    }

    /** It goes by the new numbers from its next tick on; its log tells of those of its own files and of its group's. */
    private void tune(final Life life, final Map<Dial.Key, Turned> turned) {
        final Trees.Grown next = life == null ? null : minds.trees.of(life.mob.getType());
        if (next == null) return;
        final Trees.Grouped group = minds.trees.groups().get(next.creature().toString());
        final List<String> its = new ArrayList<>();
        turned.forEach((k, t) -> {
            final ResourceLocation file = ResourceLocation.parse(k.file());
            String name = file.equals(next.file()) ? next.name() : group != null && file.equals(group.file()) ? k.file() : null;
            for (final String b : next.beside().keySet()) if (file.equals(Trees.beside(next.file(), b))) name = b;
            if (name != null) its.add(Stories.tuned(name, k.place(), t.from, t.to, t.by));
        });
        if (!its.isEmpty()) life.tune(next, its);
    }

    // ---- trying: never kept ----

    /** What is changed and switched off. */
    private byte[] is() {
        final Map<String, Set<String>> off = new TreeMap<>();
        for (final Trees.Grown g : minds.trees.all()) if (!g.tree().off.isEmpty()) off.put(g.creature().toString(), new TreeSet<>(g.tree().off));
        return Desk.write(minds.trees.changes(), off);
    }

    /** From its next tick on no creature of the kind enters what is switched off; one that is in it finishes it. */
    private void switched(final MinecraftServer server, final Trees.Grown g, final Set<String> off, final String by) {
        final Set<String> was = g.tree().off;
        minds.trees.switched(g, off);
        final Trees.Grown next = minds.trees.of(BuiltInRegistries.ENTITY_TYPE.get(g.creature()));
        final List<String> its = List.of(Stories.switched(off, by));
        for (final ServerLevel level : server.getAllLevels()) {
            for (final Entity e : level.getAllEntities()) {
                final Life life = minds.of(e);
                if (life != null && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).equals(g.creature())) life.tune(next, its);
            }
        }
        for (final String n : off) if (!was.contains(n)) LOG.info("Instinct: {} switched off {} of {}", by, n, g.creature());
        for (final String n : was) if (!off.contains(n)) LOG.info("Instinct: {} switched {} of {} on again", by, n, g.creature());
    }

    private List<String> send(final ServerPlayer who, final Trees.Grown g, final String state, final int creature, final String by) {
        final Life life = minds.of(who.serverLevel().getEntity(creature));
        if (life == null || !BuiltInRegistries.ENTITY_TYPE.getKey(life.mob.getType()).equals(g.creature())) return List.of("There is none near that could do it");
        if (!g.tree().states.containsKey(state)) return List.of(state + " is a door, and no state");
        if (life.still != null) return List.of("It stands still: " + life.still);
        life.send(state, by);
        LOG.info("Instinct: {} has {} ({}) do {}", by, g.creature(), life.mob.getStringUUID(), state);
        return List.of();
    }

    // ---- saving ----

    /**
     * Has each file say what is turned of it: only those numbers are written, and all else in it stays letter for letter. One
     * that is another on the disk than it was read, or that lies in no folder, stays as it is and is told of.
     */
    List<String> save(final MinecraftServer server, final String by, final List<String> said) {
        final Map<String, List<Dial.Key>> files = minds.trees.changes().all().keySet().stream().collect(Collectors.groupingBy(Dial.Key::file, LinkedHashMap::new, Collectors.toList()));
        final List<String> faults = new ArrayList<>();
        for (final Map.Entry<String, List<Dial.Key>> e : files.entrySet()) {
            final ResourceLocation file = ResourceLocation.parse(e.getKey());
            try {
                final List<Path> all = places(server, file, minds.trees.pack(file));
                Path at = null;
                String is = null;
                for (final Path p : all) {
                    final String there = Files.readString(p, StandardCharsets.UTF_8);
                    if (!asRead(there).equals(minds.trees.base(file))) continue;
                    at = p;
                    is = there;
                }
                if (at == null) {
                    faults.add(all.isEmpty() ? file + " lies in no folder of the game that can be written to, so its numbers are not saved" : file + " is another on the disk than when it was read: load it again with /reload, and what you turned stays turned. It is not saved");
                    continue;
                }
                final String text = minds.trees.changes().over(e.getKey(), is);
                final Path next = at.resolveSibling(at.getFileName() + ".new");
                try {
                    Files.writeString(next, text, StandardCharsets.UTF_8);
                    Files.move(next, at, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } finally {
                    Files.deleteIfExists(next); // there is one only if it could not take the file's place
                }
                minds.trees.saved(file, asRead(text), e.getValue());
                said.add(at.getFileName() + ": " + (e.getValue().size() == 1 ? "1 number" : e.getValue().size() + " numbers") + " saved");
                LOG.info("Instinct: {} saved into {}: {}", by, at, e.getValue().stream().map(Dial.Key::toString).collect(Collectors.joining(", ")));
            } catch (final IOException ex) {
                LOG.error("Instinct: {} could not be saved", file, ex);
                faults.add(file + " could not be saved: " + ex);
            }
        }
        return faults;
    }

    /** As {@link Trees} reads a file. */
    private static String asRead(final String text) {
        return text.lines().collect(Collectors.joining("\n", "", "\n"));
    }

    /**
     * Where a file of the data may lie as a file: in the pack's own data, or in a data pack that is a folder.
     *
     * @param from the data pack that the game read it from, or null: an equal copy in another one, perhaps switched off, is not it
     */
    private static List<Path> places(final MinecraftServer server, final ResourceLocation file, @Nullable final String from) throws IOException {
        final Path in = Path.of("data", file.getNamespace()).resolve(file.getPath());
        final List<Path> out = new ArrayList<>();
        if (from != null && from.startsWith(JAR)) return out;
        if (from == null || !from.startsWith(FOLDER)) out.add(FMLPaths.GAMEDIR.get().resolve("kubejs").resolve(in));
        for (final Path packs : List.of(server.getWorldPath(LevelResource.DATAPACK_DIR), FMLPaths.GAMEDIR.get().resolve("datapacks"))) {
            if (!Files.isDirectory(packs)) continue;
            try (DirectoryStream<Path> d = Files.newDirectoryStream(packs)) {
                for (final Path p : d) if (from == null || from.endsWith("/" + p.getFileName())) out.add(p.resolve(in));
            }
        }
        out.removeIf(p -> !Files.isRegularFile(p));
        return out;
    }
}
