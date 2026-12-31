package dev.acemagex.wicket.start;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The castle's own folder, {@code wicket/castle} in the game's. Its server never sees the game's folder: it gets its mods as
 * links and everything it might write to as copies, so whatever it does, the player's worlds and settings stay as they are.
 */
public final class Folder {

    /** Of copies made at an earlier start, to know which may be taken away again. */
    private static final String LIST = "copied.txt";

    private Folder() {
    }

    public static Path of(final Path game) {
        return game.resolve("wicket").resolve("castle");
    }

    /** The jars named, and no others. A link takes no room; where the disk knows none, a copy does. */
    public static void mods(final Path from, final Path castle, final Collection<String> jars) throws IOException {
        final Path to = castle.resolve("mods");
        Files.createDirectories(to);
        final Set<String> wanted = new HashSet<>(jars);
        try (var files = Files.newDirectoryStream(to)) {
            for (final Path f : files) if (!wanted.contains(f.getFileName().toString()) || !same(from.resolve(f.getFileName()), f)) Files.delete(f);
        }
        for (final String j : jars) {
            final Path f = to.resolve(j);
            if (Files.exists(f)) continue;
            try {
                Files.createLink(f, from.resolve(j).toRealPath());
            } catch (final IOException | UnsupportedOperationException e) {
                Files.copy(from.resolve(j), f, StandardCopyOption.COPY_ATTRIBUTES);
            }
        }
    }

    /** Copies what the mods read, folder by folder, without what {@code never} names (files or folders, from the game's folder). */
    public static void copies(final Path game, final Path castle, final Collection<String> folders, final Collection<String> never) throws IOException {
        final Path root = game.toAbsolutePath().normalize();
        final List<String> now = new ArrayList<>();
        final Set<Path> refused = new HashSet<>();
        for (final String n : never) refused.add(inside(game, n));
        for (final String name : folders) {
            final Path from = inside(game, name);
            if (!Files.isDirectory(from)) continue;
            Files.walkFileTree(from, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(final Path d, final BasicFileAttributes a) {
                    return refused.contains(d) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(final Path f, final BasicFileAttributes a) throws IOException {
                    if (refused.contains(f) || !a.isRegularFile()) return FileVisitResult.CONTINUE;
                    final Path rel = root.relativize(f), to = castle.resolve(rel);
                    now.add(rel.toString().replace('\\', '/'));
                    if (same(f, to)) return FileVisitResult.CONTINUE;
                    Files.createDirectories(to.getParent());
                    Files.copy(f, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                    return FileVisitResult.CONTINUE;
                }
            });
        }
        final Path list = castle.resolve(LIST);
        if (Files.exists(list)) {
            final Set<String> kept = new HashSet<>(now);
            for (final String was : Files.readAllLines(list)) if (!kept.contains(was)) Files.deleteIfExists(inside(castle, was));
        }
        Files.write(list, now);
    }

    /** A clean castle at every start: its world is taken away, and nothing outside it, whatever links lie in there. */
    public static void clean(final Path castle) throws IOException {
        final Path world = castle.resolve("world");
        if (!Files.exists(world, LinkOption.NOFOLLOW_LINKS)) return;
        if (!world.toRealPath().equals(castle.toRealPath().resolve("world"))) throw new IOException(world + " leads somewhere else: left alone");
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

    private static Path inside(final Path folder, final String name) throws IOException {
        final Path root = folder.toAbsolutePath().normalize(), p = root.resolve(name).normalize();
        if (p.equals(root) || !p.startsWith(root)) throw new IOException("\"" + name + "\" is not inside " + root);
        return p;
    }

    private static boolean same(final Path a, final Path b) throws IOException {
        return Files.exists(a) && Files.exists(b) && Files.size(a) == Files.size(b) && Files.getLastModifiedTime(a).toMillis() == Files.getLastModifiedTime(b).toMillis();
    }
}
