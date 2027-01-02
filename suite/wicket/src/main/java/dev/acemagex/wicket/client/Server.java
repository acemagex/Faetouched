package dev.acemagex.wicket.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.room.Numbers;
import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Folder;
import dev.acemagex.wicket.start.Launch;
import dev.acemagex.wicket.start.Mods;
import dev.acemagex.wicket.start.Progress;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import net.minecraft.Util;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import org.slf4j.Logger;

/** Makes the castle's server out of the running game: its folder, its mods, its numbers and its command. */
final class Server implements Castle.Maker {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String BOOT = "wicket-boot.jar";
    /** The mods that registered something at the last start. */
    private static final String REGISTERED = "registered.txt";
    private static final int LONGEST_LOADING_MIN = 10;
    /**
     * Mods that would only work for nothing in a world of one room, and register nothing a server numbers. Just Enough
     * Structures reads where the loot of every structure lies as soon as a server stands.
     */
    private static final Set<String> IDLE = Set.of("justenoughstructures");

    private final Path game;
    private final Path castle;
    private final CompletableFuture<Numbers.Game> numbers;
    private final Progress progress;

    /** @param numbers the game's own, which it knows only once all its mods have registered what they have */
    Server(final Path game, final CompletableFuture<Numbers.Game> numbers) {
        this.game = game.toAbsolutePath().normalize();
        this.castle = Folder.of(this.game);
        this.numbers = numbers;
        this.progress = new Progress(castle);
    }

    Progress progress() {
        return progress;
    }

    /**
     * May begin while the game is still loading. Which mods the castle needs depends on what they register, and the game doesn't
     * know that yet: it goes by what it knew at the last start, and begins once more in the rare case that this was wrong.
     */
    @Override
    public Process start() throws Exception {
        if (!FMLLoader.isProduction()) throw new IllegalStateException("the castle needs an installed game: a development run has no jars to hand over");
        if (!Folder.hold(castle)) throw new IllegalStateException("another game opened from this folder has its castle there");
        Folder.clean(castle);
        Numbers.notGiven(castle);
        Room.notReady(castle);
        final List<Mods.Jar> all = jars();
        final Set<String> marked = marked();
        final Path last = castle.resolve(REGISTERED);
        final Set<String> guess = !numbers.isDone() && Files.exists(last) ? Set.copyOf(Files.readAllLines(last)) : known().mods();
        List<String> jars = chosen(all, marked, guess);
        Process p = launch(jars);
        try {
            final Numbers.Game now = known();
            Files.write(last, now.mods());
            final List<String> right = chosen(all, marked, now.mods());
            if (!right.equals(jars)) {
                LOG.info("Wicket: other mods register something now, so the castle starts once more");
                p.destroyForcibly();
                if (!p.waitFor(20, TimeUnit.SECONDS)) throw new IllegalStateException("the castle's first server is still there");
                jars = right;
                // with other mods it may choose another castle, and nothing of the first one may be left
                cleanAgain();
                p = launch(jars);
            }
            Numbers.give(castle, now);
            return p;
        } catch (final Throwable e) {
            p.destroyForcibly();
            throw e;
        }
    }

    /** Windows may hold a file for a moment after the program that had it has ended. */
    private void cleanAgain() throws IOException, InterruptedException {
        for (int tries = 1; ; tries++) {
            try {
                Folder.clean(castle);
                return;
            } catch (final FileSystemException e) {
                if (tries == 5) throw e;
                LOG.info("Wicket: the first castle's world can't be taken away yet: {}", e.toString());
                Thread.sleep(300);
            }
        }
    }

    /** A game whose loading fails never gets that far: then the castle must not wait for ever. */
    private Numbers.Game known() throws Exception {
        return numbers.get(LONGEST_LOADING_MIN, TimeUnit.MINUTES);
    }

    private static List<String> chosen(final List<Mods.Jar> all, final Set<String> marked, final Set<String> registered) {
        final List<String> bring = List.copyOf(WicketConfig.BRING.get());
        final Set<String> without = new HashSet<>(IDLE);
        // one that has something to number after all must be there
        without.removeIf(id -> bring.contains(id) || registered.contains(id));
        without.addAll(WicketConfig.LEAVE_OUT.get());
        return Mods.chosen(all, marked, registered, without, bring);
    }

    private Process launch(final List<String> jars) throws Exception {
        progress.begin(Util.getMillis());
        final long began = System.nanoTime();
        Folder.mods(game.resolve("mods"), castle, jars);
        Folder.copies(game, castle, List.copyOf(WicketConfig.FOLDERS.get()), List.copyOf(WicketConfig.NEVER.get()));
        Folder.switches(castle);
        Folder.settings(castle, freePort());
        final Path boot = castle.resolve(BOOT);
        try (InputStream in = Server.class.getResourceAsStream("/META-INF/wicket/" + BOOT)) {
            if (in == null) throw new IOException("Wicket's jar holds no " + BOOT);
            Files.copy(in, boot, StandardCopyOption.REPLACE_EXISTING);
        }
        final var info = FMLLoader.versionInfo();
        final Launch.Versions v = new Launch.Versions(info.neoForgeVersion(), info.fmlVersion(), info.mcVersion(), info.neoFormVersion());
        final Path libraries = Folder.libraries(Path.of(Launch.known(System.getProperties(), "libraryDirectory")), castle, v);
        final Path arguments = castle.resolve("start.args");
        Launch.write(arguments, Launch.arguments(System.getProperties(), Runtime.version().feature(), v, castle, libraries, boot, WicketConfig.HEAP_MB.get(), WicketConfig.properties(), Launch.running()));
        final Process p = new ProcessBuilder(Launch.java(Path.of(System.getProperty("java.home"))).toString(), "@" + arguments).directory(castle.toFile())
                .redirectErrorStream(true).redirectOutput(castle.resolve("console.txt").toFile()).start();
        LOG.info("Wicket: the castle starts with {} of the game's mods, process {}, after {} ms", jars.size(), p.pid(), (System.nanoTime() - began) / 1_000_000);
        return p;
    }

    @Override
    public OptionalInt ready() throws IOException {
        final OptionalInt port = Room.ready(castle);
        if (port.isPresent()) progress.stands(Util.getMillis());
        else progress.look(Util.getMillis());
        return port;
    }

    @Override
    public void failed(final Castle.Why why, final Throwable cause) {
        LOG.warn("Wicket: no castle ({}). What its server said last is in {}", why, castle.resolve("console.txt"), cause);
    }

    private static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            return s.getLocalPort();
        }
    }

    /** Every jar in the mods folder. What the game doesn't list as a mod may be a library, and comes along. */
    private List<Mods.Jar> jars() throws IOException {
        final Path mods = game.resolve("mods");
        final Map<String, Mods.Jar> out = new TreeMap<>();
        try (var files = Files.newDirectoryStream(mods, "*.jar")) {
            for (final Path f : files) out.put(f.getFileName().toString(), new Mods.Jar(f.getFileName().toString(), Set.of(), Set.of(), false));
        }
        for (final IModFileInfo info : ModList.get().getModFiles()) {
            final Path f = info.getFile().getFilePath();
            // a mod inside another's jar comes with that one
            if (f.getFileName() == null || !out.containsKey(f.getFileName().toString()) || !mods.equals(f.toAbsolutePath().normalize().getParent())) continue;
            final Set<String> ids = info.getMods().stream().map(IModInfo::getModId).collect(Collectors.toSet()), needs = new HashSet<>();
            boolean base = false, both = false;
            for (final IModInfo m : info.getMods()) {
                for (final IModInfo.ModVersion d : m.getDependencies()) {
                    final boolean client = d.getSide() == IModInfo.DependencySide.CLIENT;
                    if (d.getModId().equals("minecraft") || d.getModId().equals("neoforge")) {
                        base = true;
                        both |= !client;
                    } else if (!client && d.getType() == IModInfo.DependencyType.REQUIRED) {
                        needs.add(d.getModId());
                    }
                }
            }
            out.put(f.getFileName().toString(), new Mods.Jar(f.getFileName().toString(), ids, needs, base && !both));
        }
        return List.copyOf(out.values());
    }

    /** What the launcher's records call a mod for the player's side alone. A launcher without such records has no folder of them. */
    private Set<String> marked() throws IOException {
        final Path index = game.resolve("mods").resolve(".index");
        final Set<String> out = new HashSet<>();
        if (!Files.isDirectory(index)) return out;
        try (var files = Files.newDirectoryStream(index, "*.pw.toml")) {
            for (final Path f : files) {
                final String file = Mods.clientFile(Files.readString(f));
                if (file != null) out.add(file);
            }
        }
        return out;
    }
}
