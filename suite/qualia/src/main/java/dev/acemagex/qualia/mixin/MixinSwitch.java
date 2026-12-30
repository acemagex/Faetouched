package dev.acemagex.qualia.mixin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The hard switch for Qualia's mixins (suite/qualia/docs/look-overlays-and-items.md, "The client config"): {@code mixins = false} in
 * {@code config/qualia-client.toml}, read as text when Mixin asks, before NeoForge's config system has loaded. Kept apart
 * from the plugin, with no Mixin class in it, so plain JUnit tests it. Internal.
 */
public final class MixinSwitch {

    /** The client config's file name, under the game's config folder. */
    public static final String FILE = "qualia-client.toml";

    private static final Pattern LINE = Pattern.compile("^\\s*mixins\\s*=\\s*(true|false)\\s*$");

    private MixinSwitch() {
    }

    /** What reading the file decided, and why, for one log line. */
    public record Decision(boolean enabled, String why) {
    }

    /**
     * Whether the mixins apply, from the file's lines (empty: no file). Only a top-level {@code mixins = false} line,
     * before any {@code [section]}, turns them off; a trailing {@code # comment} is allowed; anything else leaves them on.
     */
    public static Decision read(final Optional<List<String>> lines) {
        if (lines.isEmpty()) return new Decision(true, "no " + FILE + " yet");
        for (final String raw : lines.get()) {
            final String line = stripComment(raw).strip();
            if (line.startsWith("[")) break;
            final Matcher m = LINE.matcher(line);
            if (m.matches()) {
                final boolean on = m.group(1).equals("true");
                return new Decision(on, "mixins = " + m.group(1) + " in " + FILE);
            }
        }
        return new Decision(true, "no mixins key in " + FILE);
    }

    /** Reads the file in a config folder; an unreadable file leaves the mixins on, saying so. */
    public static Decision read(final Path configFolder) {
        final Path file = configFolder.resolve(FILE);
        if (!Files.isRegularFile(file)) return read(Optional.empty());
        try {
            return read(Optional.of(Files.readAllLines(file, StandardCharsets.UTF_8)));
        } catch (final IOException | RuntimeException e) {
            return new Decision(true, FILE + " could not be read (" + e + "), so the mixins stay on");
        }
    }

    private static String stripComment(final String line) {
        final int hash = line.indexOf('#');
        return hash < 0 ? line : line.substring(0, hash);
    }
}
