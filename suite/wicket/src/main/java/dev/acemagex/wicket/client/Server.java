package dev.acemagex.wicket.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.room.Numbers;
import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Folder;
import dev.acemagex.wicket.start.Launch;
import dev.acemagex.wicket.start.Mods;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import org.slf4j.Logger;

/** Makes the castle's server out of the running game: its folder, its mods, its numbers and its command. */
final class Server implements Castle.Maker {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String BOOT = "wicket-boot.jar";

    private final Path game;
    private final Path castle;

    Server(final Path game) {
        this.game = game.toAbsolutePath().normalize();
        this.castle = Folder.of(this.game);
    }

    @Override
    public Process start() throws Exception {
        final long began = System.nanoTime();
        if (!FMLLoader.isProduction()) throw new IllegalStateException("the castle needs an installed game: a development run has no jars to hand over");
        if (!Folder.hold(castle)) throw new IllegalStateException("another game opened from this folder has its castle there");
        Folder.clean(castle);
        final Set<String> registered = Numbers.give(castle);
        Room.notReady(castle);
        final List<String> jars = Mods.chosen(jars(), marked(), registered, List.copyOf(WicketConfig.LEAVE_OUT.get()), List.copyOf(WicketConfig.BRING.get()));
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
        Launch.write(arguments, Launch.arguments(System.getProperties(), Runtime.version().feature(), v, castle, libraries, boot, WicketConfig.HEAP_MB.get(), List.copyOf(WicketConfig.JAVA.get()), Launch.running()));
        final Process p = new ProcessBuilder(Launch.java(Path.of(System.getProperty("java.home"))).toString(), "@" + arguments).directory(castle.toFile())
                .redirectErrorStream(true).redirectOutput(castle.resolve("console.txt").toFile()).start();
        LOG.info("Wicket: the castle starts with {} of the game's mods, process {}, after {} ms", jars.size(), p.pid(), (System.nanoTime() - began) / 1_000_000);
        return p;
    }

    @Override
    public OptionalInt ready() throws IOException {
        return Room.ready(castle);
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
