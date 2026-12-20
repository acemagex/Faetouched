package dev.acemagex.stint.pattern;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;

/**
 * Where a pattern's file goes under the folder the config names (docs/api-sketch-patterns.md, 7.2), and writing it there.
 * A {@link ResourceLocation} may hold {@code ..}, so each part of an ID is checked by a stricter rule than the game's: no
 * dot at all, and no name Windows keeps for a device. Nothing is made on disk for an ID that fails. Pure but for the disk.
 */
public final class PatternFolder {

    /** The data folder patterns are in, under a namespace. */
    public static final String KIND = "stint/pattern";
    private static final Pattern PART = Pattern.compile("[a-z0-9_-]{1,64}");
    private static final Pattern DEVICE = Pattern.compile("con|prn|aux|nul|com[0-9]|lpt[0-9]");

    private PatternFolder() {
    }

    /** The file of a pattern. @throws IllegalArgumentException for an ID that is not safe as a file's place */
    public static Path file(final Path folder, final ResourceLocation id) {
        check(id.getNamespace(), id);
        final String[] parts = id.getPath().split("/", -1);
        if (parts.length > 8) throw new IllegalArgumentException(id + " goes more than 8 folders deep");
        for (final String p : parts) check(p, id);
        final Path root = folder.toAbsolutePath().normalize();
        final Path file = root.resolve(id.getNamespace()).resolve(KIND).resolve(id.getPath() + ".json").normalize();
        if (!file.startsWith(root)) throw new IllegalArgumentException(id + " leaves the patterns' folder");
        return file;
    }

    private static void check(final String part, final ResourceLocation id) {
        if (!PART.matcher(part).matches()) throw new IllegalArgumentException("in " + id + ", \"" + part + "\" is not a name of letters, digits, _ and -");
        if (DEVICE.matcher(part).matches()) throw new IllegalArgumentException("in " + id + ", \"" + part + "\" is a name Windows keeps for itself");
    }

    /** Writes a file beside its place, then moves it over: a failure leaves the old one whole. */
    public static void write(final Path file, final String text) throws IOException {
        Files.createDirectories(file.getParent());
        final Path part = file.resolveSibling(file.getFileName() + ".part");
        try {
            Files.writeString(part, text, StandardCharsets.UTF_8);
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(part);
        }
    }
}
