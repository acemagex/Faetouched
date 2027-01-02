package dev.acemagex.wicket.start;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.FileSystemLoopException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The castle's own folder, {@code wicket/castle} in the game's. Its server is never told the game's folder: it gets its mods as
 * links and the settings as copies, so what its mods write there leaves the player's worlds and settings as they are. Nothing
 * is written or deleted here before {@link #own} has seen that the place is really the castle's and no link to somewhere else.
 */
public final class Folder {

    /** Of copies made at an earlier start, to know which may be taken away again. */
    private static final String LIST = "copied.txt";
    private static FileLock held;

    private Folder() {
    }

    public static Path of(final Path game) {
        return game.resolve("wicket").resolve("castle");
    }

    /** For as long as this game runs: two games opened from one folder would share one castle. False if another game has it. */
    public static synchronized boolean hold(final Path castle) throws IOException {
        if (held != null) return true;
        own(castle, castle);
        Files.createDirectories(castle);
        final FileChannel c = FileChannel.open(castle.resolve("in_use"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        held = c.tryLock();
        if (held == null) c.close();
        return held != null;
    }

    /** The jars named, and no others. A link takes no room; where the disk knows none, a copy does. */
    public static void mods(final Path from, final Path castle, final Collection<String> jars) throws IOException {
        final Path to = castle.resolve("mods");
        own(castle, to);
        Files.createDirectories(to);
        final Set<String> wanted = new HashSet<>(jars);
        try (var files = Files.newDirectoryStream(to)) {
            // a folder in there is nothing the server looks into
            for (final Path f : files) if (!Files.isDirectory(f, LinkOption.NOFOLLOW_LINKS) && !(wanted.contains(f.getFileName().toString()) && same(from.resolve(f.getFileName()), f))) Files.delete(f);
        }
        for (final String j : jars) {
            final Path f = to.resolve(j);
            if (!Files.exists(f)) link(from.resolve(j), f);
        }
    }

    /**
     * A library folder of its own with the four files that are asked for by name, and Minecraft's classes a second time under
     * the server's name: a player's game has them under the client's alone, and Connector asks a server for the other. They are
     * the same classes. Nothing is put among the player's libraries, and nothing leaves the computer.
     */
    public static Path libraries(final Path from, final Path castle, final Launch.Versions v) throws IOException {
        final Path to = castle.resolve("libraries");
        final String game = v.minecraft() + "-" + v.neoForm(), client = "net/minecraft/client/" + game + "/client-" + game, neo = "net/neoforged/neoforge/" + v.neoForge() + "/neoforge-" + v.neoForge();
        for (final String f : new String[] {client + "-srg.jar", client + "-extra.jar", neo + "-client.jar", neo + "-universal.jar"}) library(castle, from.resolve(f), to.resolve(f));
        library(castle, to.resolve(client + "-srg.jar"), to.resolve("net/minecraft/server/" + game + "/server-" + game + "-srg.jar"));
        return to;
    }

    private static void library(final Path castle, final Path from, final Path to) throws IOException {
        own(castle, to.getParent());
        if (same(from, to)) return;
        Files.createDirectories(to.getParent());
        Files.deleteIfExists(to);
        link(from, to);
    }

    private static void link(final Path from, final Path to) throws IOException {
        try {
            Files.createLink(to, from.toRealPath());
        } catch (final IOException | UnsupportedOperationException e) {
            Files.copy(from, to, StandardCopyOption.COPY_ATTRIBUTES);
        }
    }

    /**
     * Copies what the mods read, folder by folder, without what {@code never} names (files or folders, from the game's folder).
     * A name that ends in {@code /*} is a folder's own files without the folders in it.
     */
    public static void copies(final Path game, final Path castle, final Collection<String> folders, final Collection<String> never) throws IOException {
        final Path root = game.toAbsolutePath().normalize(), wicket = root.resolve("wicket");
        final Map<String, Path> now = new LinkedHashMap<>();
        final Set<Path> refused = new HashSet<>();
        for (final String n : never) refused.add(inside(game, n));
        for (final String name : folders) {
            final boolean flat = name.endsWith("/*");
            final Path from = inside(game, flat ? name.substring(0, name.length() - 2) : name);
            // never the castle into itself
            if (!Files.isDirectory(from) || from.startsWith(wicket)) continue;
            // a player may keep a folder elsewhere and have a link to it here
            Files.walkFileTree(from, Set.of(FileVisitOption.FOLLOW_LINKS), flat ? 1 : Integer.MAX_VALUE, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(final Path d, final BasicFileAttributes a) throws IOException {
                    if (refused.contains(d)) return FileVisitResult.SKIP_SUBTREE;
                    own(castle, castle.resolve(root.relativize(d)));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(final Path f, final BasicFileAttributes a) {
                    if (!refused.contains(f) && a.isRegularFile()) now.put(root.relativize(f).toString().replace('\\', '/'), f);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(final Path f, final IOException e) throws IOException {
                    // gone since it was listed, or a link that leads round in a circle
                    if (e instanceof NoSuchFileException || e instanceof FileSystemLoopException) return FileVisitResult.CONTINUE;
                    throw e;
                }
            });
        }
        final Path list = castle.resolve(LIST);
        // what the player no longer has goes first: a folder may have its name now
        if (Files.exists(list)) for (final String was : Files.readAllLines(list)) {
            if (now.containsKey(was)) continue;
            final Path gone = inside(castle, was);
            own(castle, gone.getParent());
            if (!Files.isDirectory(gone, LinkOption.NOFOLLOW_LINKS)) Files.deleteIfExists(gone);
        }
        // written before the copies are: a start that breaks off leaves none that isn't listed
        Files.createDirectories(castle);
        Files.write(list, now.keySet());
        for (final Map.Entry<String, Path> e : now.entrySet()) {
            final Path f = e.getValue(), to = castle.resolve(e.getKey());
            if (same(f, to)) continue;
            Files.createDirectories(to.getParent());
            try {
                Files.copy(f, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            } catch (final NoSuchFileException x) {
                if (Files.exists(f)) throw x;
                continue;
            }
            // a copy that may not be written could not be made anew either
            to.toFile().setWritable(true);
        }
    }

    /** Switches that are off in the castle's copies alone, whatever the player has. */
    public static void switches(final Path castle) throws IOException {
        // a red line in the chat for every mod Immersive Portals doubts, at each visit
        off(castle, "config/immersive_portals.json", "enableWarning");
        // WorldWeaver puts the pack's own land, sea and all, in place of the void that the server's settings ask for
        off(castle, "config/wover/main.json", "force_default_world_preset");
        // Streams Reflowing plans rivers and lakes for a world that is one room, and would ask the player's game to help it
        for (final String key : new String[] {"generateStreams", "generateLakes", "largeRivers", "playersHelpServer"}) off(castle, "config/reflowing.properties", key);
        noMap(castle);
    }

    /** What JourneyMap reads as "nobody may": its server's own switches for what the players' games may draw maps of. */
    private static final String NO_MAP = "{\n  \"surfaceMapping\": \"NONE\",\n  \"topoMapping\": \"NONE\",\n  \"biomeMapping\": \"NONE\",\n  \"caveMapping\": \"NONE\"\n}\n";

    /**
     * The player's JourneyMap draws no map of the castle. It would write one at each step into a world, and the game stands for that.
     * These files are the castle's own and no copies: the maps of the player's worlds ask others. Before its first start there is
     * none yet, and JourneyMap adds to a short one what it lacks.
     */
    private static void noMap(final Path castle) throws IOException {
        final Path mods = castle.resolve("mods"), all = castle.resolve("journeymap/server");
        if (!Files.isDirectory(all)) {
            if (!Files.isDirectory(mods)) return;
            try (Stream<Path> jars = Files.list(mods)) {
                if (jars.noneMatch(j -> j.getFileName().toString().startsWith("journeymap"))) return;
            }
            final Path first = all.resolve("6.0/journeymap.server.global.config");
            own(castle, first);
            Files.createDirectories(first.getParent());
            Files.writeString(first, NO_MAP);
            return;
        }
        own(castle, all);
        final List<Path> files;
        try (Stream<Path> in = Files.find(all, 2, (f, a) -> a.isRegularFile() && f.getFileName().toString().endsWith(".config"))) {
            files = in.toList();
        }
        for (final Path f : files) {
            own(castle, f);
            final String was = Files.readString(f), now = was.replaceAll("(\"(?:surface|topo|biome|cave)Mapping\"\\s*:\\s*\")[A-Z]+\"", "$1NONE\"");
            if (!now.equals(was)) Files.writeString(f, now);
        }
    }

    private static void off(final Path castle, final String file, final String key) throws IOException {
        final Path f = castle.resolve(file);
        if (!Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS)) return;
        own(castle, f);
        final String was = Files.readString(f), now = was.replaceFirst("(?m)((?:^|\")" + key + "\"?\\s*[:=]\\s*)true", "$1false");
        if (!now.equals(was)) Files.writeString(f, now);
    }

    /** A clean castle at every start: its world is taken away, and nothing outside it, whatever links lie in there. */
    public static void clean(final Path castle) throws IOException {
        final Path world = castle.resolve("world");
        own(castle, world);
        if (!Files.exists(world, LinkOption.NOFOLLOW_LINKS)) return;
        Files.walkFileTree(world, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(final Path d, final BasicFileAttributes a) throws IOException {
                // a junction of Windows: a folder to Java, but what lies in it is somebody else's
                if (!a.isOther()) return FileVisitResult.CONTINUE;
                Files.delete(d);
                return FileVisitResult.SKIP_SUBTREE;
            }

            @Override
            public FileVisitResult visitFile(final Path f, final BasicFileAttributes a) throws IOException {
                Files.delete(f);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(final Path d, final IOException e) throws IOException {
                if (e != null) throw e;
                Files.delete(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** The server's settings, new at every start. It listens on this computer alone, and holds an empty world for the room. */
    public static void settings(final Path castle, final int port) throws IOException {
        Files.write(castle.resolve("server.properties"), List.of(
                "server-ip=127.0.0.1", "server-port=" + port, "online-mode=false", "enforce-secure-profile=false", "white-list=false", "max-players=2",
                "enable-status=false", "network-compression-threshold=-1", "max-tick-time=-1", "sync-chunk-writes=false", "log-ips=false",
                "level-name=world", "level-type=minecraft\\:flat",
                "generator-settings={\"biome\"\\:\"minecraft\\:the_void\",\"layers\"\\:[{\"block\"\\:\"minecraft\\:air\",\"height\"\\:1}]}",
                "generate-structures=false", "allow-nether=false", "view-distance=4", "simulation-distance=4",
                "gamemode=adventure", "force-gamemode=true", "difficulty=peaceful", "spawn-monsters=false", "spawn-animals=false", "spawn-npcs=false", "spawn-protection=0"));
    }

    /** Refuses a place that a link, at whatever level, leads out of the castle: what lies there is somebody else's. */
    private static void own(final Path castle, final Path place) throws IOException {
        final Path game = castle.getParent().getParent();
        Path p = place;
        while (!Files.exists(p, LinkOption.NOFOLLOW_LINKS)) p = p.getParent();
        if (!p.toRealPath().equals(game.toRealPath().resolve(game.relativize(p)))) throw new IOException(p + " leads somewhere else: left alone");
    }

    private static Path inside(final Path folder, final String name) throws IOException {
        final Path root = folder.toAbsolutePath().normalize(), p = root.resolve(name).normalize();
        if (p.equals(root) || !p.startsWith(root)) throw new IOException("\"" + name + "\" is not inside " + root);
        return p;
    }

    private static boolean same(final Path a, final Path b) throws IOException {
        // the second is the castle's: a link there is never what was put there
        return Files.exists(a) && Files.isRegularFile(b, LinkOption.NOFOLLOW_LINKS) && Files.size(a) == Files.size(b) && Files.getLastModifiedTime(a).toMillis() == Files.getLastModifiedTime(b).toMillis();
    }
}
