package dev.acemagex.instinct;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.Vocabulary;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.tool.Load;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The test creatures: the trial's Leshy and wisp, their stories, and the trial's logs (tools/instinct-compare.js). */
public final class Creatures {
    private Creatures() {
    }

    public static Path dir() {
        try {
            return Path.of(Creatures.class.getResource("/creatures").toURI());
        } catch (final URISyntaxException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static Path file(final String name) {
        return dir().resolve(name);
    }

    public static String text(final String name) {
        return Load.text(file(name));
    }

    /** The Leshy's or the wisp's file as JSON, to spoil. */
    public static Json.Obj raw(final String name) {
        return (Json.Obj) Json.parse(text(name));
    }

    /** The vocabulary the creatures are checked with: the shelf, Heddle's rules, the folder's declarations. */
    public static Vocabulary vocabulary() {
        final List<String> faults = new ArrayList<>();
        final Vocabulary v = Load.vocabulary(dir(), List.of(), faults);
        if (!faults.isEmpty()) throw new IllegalStateException(String.join("\n", faults));
        if (!v.rulesKnown()) throw new IllegalStateException("Heddle's rule schema is not on the test class path (" + Vocabulary.HEDDLE_RULES + ")");
        return v;
    }

    /** A tree's text checked as if it were the named file in the creatures' folder. */
    public static Checker.Result check(final String name, final String text) {
        return Checker.check(name, text, vocabulary(), n -> Files.isRegularFile(dir().resolve(n)) ? Load.text(dir().resolve(n)) : null);
    }

    public static Checker.Result check(final String name, final Json.Obj tree) {
        return check(name, Json.write(tree));
    }

    public static Tree tree(final String name) {
        return Load.tree(file(name), List.of());
    }

    /** The two facts of the trial's small trees: n (0 to 10) and yes. */
    public static final String FACTS = "'n': {'type': 'rule', 'quantity': {'type': 'health'}, 'range': [0, 10]}, 'yes': {'type': 'rule', 'condition': {'type': 'chance'}}";

    /**
     * A small tree, as the trial's tests write them: JSON with ' for ", so no condition here may hold a quoted word. When
     * it has no "format", it is wrapped: format 1, start a, the two facts, and the text as the rest of the file.
     */
    public static Tree small(final String json) {
        final String body = json.replace('\'', '"');
        final String text = body.contains("\"format\"") ? body : "{\"format\": 1, \"start\": \"a\", \"facts\": {" + FACTS.replace('\'', '"') + "}, " + body + "}";
        final Checker.Result r = Checker.check("x", text, vocabulary(), n -> null);
        if (!r.errors().isEmpty()) throw new AssertionError("the small tree is refused:\n" + String.join("\n", r.errors()));
        return r.tree();
    }

    /** The trial's stories and 0.1.0's own (more-stories/, which have no trial log to agree with). */
    public static List<Path> allStories() {
        final List<Path> out = new ArrayList<>();
        for (final String n : stories()) out.add(dir().resolve("stories").resolve(n + ".json"));
        try (DirectoryStream<Path> d = Files.newDirectoryStream(dir().resolve("more-stories"), "*.json")) {
            for (final Path p : d) out.add(p);
        } catch (final IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out;
    }

    /** The creatures' own files copied to an empty folder, and the place in it for a story of a test's own: runs side by side share {@link #dir()}. */
    public static Path ownStory(final Path tmp, final String text) throws IOException {
        try (DirectoryStream<Path> d = Files.newDirectoryStream(dir(), "*.json")) {
            for (final Path p : d) Files.copy(p, tmp.resolve(p.getFileName().toString()));
        }
        final Path story = Files.createDirectory(tmp.resolve("stories")).resolve("own.json");
        return Files.writeString(story, text);
    }

    public static List<String> stories() {
        final List<String> out = new ArrayList<>();
        try (DirectoryStream<Path> d = Files.newDirectoryStream(dir().resolve("stories"), "*.json")) {
            for (final Path p : d) out.add(p.getFileName().toString().replaceFirst("\\.json$", ""));
        } catch (final IOException ex) {
            throw new UncheckedIOException(ex);
        }
        out.sort(null);
        return out;
    }
}
