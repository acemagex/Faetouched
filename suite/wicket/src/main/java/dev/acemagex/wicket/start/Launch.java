package dev.acemagex.wicket.start;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The command that starts the castle's server, read off the running game: its launcher has already put the class path, the
 * library folder and the versions together, and every launcher does that in its own way.
 */
public final class Launch {

    /** The system property that tells a server it is the castle's; it holds the castle's folder. */
    public static final String CASTLE = "wicket.castle";
    /** The one that tells it which castle the game's settings ask for: a server loads no settings of the player's side. */
    public static final String NAME = "wicket.castle.name";
    /** What NeoForge's boot loader wants on the module path, by the start of the jar's name (NeoForge 21.1's version.json). */
    private static final List<String> MODULES = List.of("bootstraplauncher-", "securejarhandler-", "asm-commons-", "asm-util-", "asm-analysis-", "asm-tree-", "asm-", "JarJarFileSystems-");

    /** The versions NeoForge asks for at its start. */
    public record Versions(String neoForge, String fml, String minecraft, String neoForm) {
    }

    private Launch() {
    }

    /**
     * The arguments after the name of the Java program. {@code game} are the system properties of the running game,
     * {@code running} is its process as {@link #running} gives it, {@code libraries} the castle's own library folder.
     * The player's own {@code properties} come before Wicket's, so that Java takes Wicket's where both name one.
     */
    public static List<String> arguments(final Properties game, final int java, final Versions v, final Path castle, final Path libraries, final Path bootJar, final int heapMb, final List<String> properties, final String running) {
        final Set<String> all = new LinkedHashSet<>(), classes = new LinkedHashSet<>();
        final String between = System.getProperty("path.separator");
        for (final String key : new String[] {"jdk.module.path", "legacyClassPath", "java.class.path"}) {
            for (final String p : game.getProperty(key, "").split(Pattern.quote(between))) {
                if (p.isBlank()) continue;
                final String full = Path.of(p).toAbsolutePath().toString();
                all.add(full);
                if (!key.equals("jdk.module.path")) classes.add(full);
            }
        }
        final List<String> modules = new ArrayList<>();
        for (final String m : MODULES) modules.add(all.stream().filter(p -> isJar(p, m)).findFirst().orElseThrow(() -> new IllegalStateException("no " + m + "*.jar in the game's class path")));
        classes.add(bootJar.toAbsolutePath().toString());

        final List<String> o = new ArrayList<>();
        // small rather than fast: it stands for a few minutes with one player in it
        o.add("-Xmx" + heapMb + "M");
        o.add("-XX:+UseSerialGC");
        o.add("-XX:TieredStopAtLevel=1");
        // with the quick compiler alone Java keeps 48 MB for compiled code, too little for a big pack: near that limit it stops
        // everything to clean up, again and again. It takes only what it uses
        o.add("-XX:ReservedCodeCacheSize=192M");
        o.add("-XX:MetaspaceSize=256M");
        // the rest is for what stays: a big pack's mods fill most of the heap before anybody has joined
        o.add("-XX:MaxNewSize=" + heapMb / 4 + "M");
        if (java >= 25) o.add("-XX:+UseCompactObjectHeaders");
        for (final String p : properties) if (!p.isBlank()) o.add("-D" + p.strip());
        o.add("-Djava.net.preferIPv6Addresses=system");
        o.add("-DignoreList=" + known(game, "ignoreList"));
        o.add("-DlibraryDirectory=" + libraries.toAbsolutePath());
        o.add("-D" + CASTLE + "=" + castle.toAbsolutePath());
        o.add("-Dwicket.game=" + running);
        o.add("-p");
        o.add(String.join(between, modules));
        o.addAll(List.of("--add-modules", "ALL-MODULE-PATH",
                "--add-opens", "java.base/java.util.jar=cpw.mods.securejarhandler", "--add-opens", "java.base/java.lang.invoke=cpw.mods.securejarhandler",
                "--add-exports", "java.base/sun.security.util=cpw.mods.securejarhandler", "--add-exports", "jdk.naming.dns/com.sun.jndi.dns=java.naming"));
        o.add("-cp");
        o.add(String.join(between, classes));
        o.add("cpw.mods.bootstraplauncher.BootstrapLauncher");
        o.addAll(List.of("--fml.neoForgeVersion", v.neoForge(), "--fml.fmlVersion", v.fml(), "--fml.mcVersion", v.minecraft(), "--fml.neoFormVersion", v.neoForm(),
                "--launchTarget", "wicketcastleserver", "--gameDir", castle.toAbsolutePath().toString(), "nogui"));
        return o;
    }

    /** A property of the game that its launcher must have set. */
    public static String known(final Properties game, final String key) {
        final String is = game.getProperty(key);
        if (is == null) throw new IllegalStateException("the game doesn't know its " + key);
        return is;
    }

    /** This process, for the castle to watch: its number and when it began, since numbers are given out again. */
    public static String running() {
        final ProcessHandle me = ProcessHandle.current();
        return me.pid() + "@" + me.info().startInstant().map(Instant::toEpochMilli).orElse(0L);
    }

    private static boolean isJar(final String path, final String start) {
        final String name = Path.of(path).getFileName().toString();
        return name.startsWith(start) && name.endsWith(".jar") && name.length() > start.length() && Character.isDigit(name.charAt(start.length()));
    }

    /** The arguments go into a file: on Windows a command may have 32767 characters, and a class path alone comes near that. */
    public static void write(final Path file, final List<String> arguments) throws IOException {
        final StringBuilder b = new StringBuilder();
        for (final String a : arguments) b.append('"').append(a.replace("\\", "\\\\").replace("\"", "\\\"")).append('"').append(System.lineSeparator());
        Files.write(file, b.toString().getBytes(Charset.forName(System.getProperty("native.encoding", "UTF-8"))));
    }

    /** The Java the game runs on: without a window of its own on Windows. */
    public static Path java(final Path home) {
        for (final String n : new String[] {"javaw.exe", "java.exe"}) if (Files.isRegularFile(home.resolve("bin").resolve(n))) return home.resolve("bin").resolve(n);
        return home.resolve("bin").resolve("java");
    }
}
