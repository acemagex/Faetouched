package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;

/**
 * The suite's test switch (B-183, the author's ask of 2026-12-14: a switch flipped in the game, not a Java argument to
 * edit in Prism): on for this launch when the JVM property {@code -Dheddle.test=true} is set (the headless tools'
 * {@code --jvm-prop heddle.test=true}, as before) or when the file {@code local/heddle-test.json} in the game's folder
 * says {@code "on": true}. Read once, at the first question, and the same for the whole launch: registries and handlers
 * are fixed at startup, so flipping it ({@code /heddle test on|off}, which writes the file) takes effect at the next
 * launch. The file sits in {@code minecraft/local/}, which the pack's git ignores, so the pack never ships with it on.
 * Off by default. A suite mod with its own test side may follow it beside its own property. Implemented by Heddle only.
 *
 * <p>Since 0.14.0.
 */
public final class TestSwitch {

    /** The JVM property: set, the switch is on whatever the file says. */
    public static final String PROPERTY = "heddle.test";
    /** The file, relative to the game's folder. */
    public static final String FILE = "local/heddle-test.json";

    private static volatile Boolean on;
    private static volatile boolean fromProperty;

    private TestSwitch() {
    }

    /** Whether the test switch is on for this launch (the property, or the file as it stood at the first question). */
    public static boolean on() {
        Boolean v = on;
        if (v == null) {
            synchronized (TestSwitch.class) {
                if (on == null) {
                    fromProperty = Boolean.getBoolean(PROPERTY);
                    on = fromProperty || fileOn(read(path()));
                }
                v = on;
            }
        }
        return v;
    }

    /** Whether this launch's switch came from the JVM property (which a command cannot turn off). */
    public static boolean byProperty() {
        on();
        return fromProperty;
    }

    /** The file's path in this game's folder. */
    public static Path path() {
        return FMLPaths.GAMEDIR.get().resolve(FILE);
    }

    /** What a file's text says: on only for a JSON object whose {@code "on"} is {@code true}; anything else (none, broken) is off. */
    public static boolean fileOn(final String text) {
        if (text == null || text.isBlank()) return false;
        try {
            final JsonElement e = JsonParser.parseString(text);
            if (!e.isJsonObject()) return false;
            final JsonElement v = e.getAsJsonObject().get("on");
            return v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean() && v.getAsBoolean();
        } catch (final RuntimeException ex) {
            return false;
        }
    }

    /** The file's text for a state: who set it and when are kept for a person reading it. */
    public static String fileText(final boolean value, final String by, final String at) {
        final JsonObject o = new JsonObject();
        o.addProperty("on", value);
        o.addProperty("by", by);
        o.addProperty("at", at);
        o.addProperty("note", "Heddle's test switch, read once at launch; /heddle test on|off sets it. Never ship a pack with it on.");
        return o.toString();
    }

    /** The file as it stands now (null when there is none or it cannot be read). */
    public static String read(final Path file) {
        try {
            return Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : null;
        } catch (final IOException e) {
            return null;
        }
    }

    /** Whether the file says on now (for the next launch). */
    public static boolean nextLaunch() {
        return fileOn(read(path()));
    }

    /** Writes the file for the next launch. */
    public static void write(final boolean value, final String by, final String at) throws IOException {
        final Path file = path();
        Files.createDirectories(file.getParent());
        Files.writeString(file, fileText(value, by, at), StandardCharsets.UTF_8);
    }
}
