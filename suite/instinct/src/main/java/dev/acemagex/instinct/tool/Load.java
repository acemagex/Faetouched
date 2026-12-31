package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.Haunt;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.Vocabulary;
import dev.acemagex.instinct.core.group.Group;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads tree files from a folder as the command line and the tests do: the jar's shelf, Heddle's rule names where its jar
 * is on the class path, every {@code *.declares.json} beside the tree, and any declarations named.
 */
public final class Load {
    private Load() {
    }

    /** A tree that has faults: the message lists them, one to a line. */
    public static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1L;
        public final List<String> errors;

        Refused(final String message, final List<String> errors) {
            super(message);
            this.errors = errors;
        }
    }

    public static String text(final Path p) {
        try {
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (final IOException ex) {
            throw new UncheckedIOException("cannot read " + p, ex);
        }
    }

    /** A tree with other numbers than its files say: their texts by their names, for those that are others. */
    static Tree tree(final Tree of, final Path file, final Map<String, String> texts) {
        final Path abs = file.toAbsolutePath().normalize();
        final String name = abs.getFileName().toString();
        final Checker.Result r = Checker.check(name, texts.getOrDefault(name, ""), of.vocabulary, n -> {
            final Path p = abs.getParent().resolve(n);
            return texts.containsKey(n) ? texts.get(n) : Files.isRegularFile(p) ? text(p) : null;
        });
        if (!r.errors().isEmpty()) throw new Refused(name + " is refused as it was tuned:\n  " + String.join("\n  ", r.errors()), r.errors());
        return r.tree();
    }

    /** The vocabulary for a tree in this folder, and the faults of its declarations files (each with its file). */
    public static Vocabulary vocabulary(final Path folder, final List<Path> declares, final List<String> faults) {
        Vocabulary v = Vocabulary.shelf().withHeddleRules(Load.class.getClassLoader());
        final List<Path> files = new ArrayList<>();
        if (folder != null && Files.isDirectory(folder)) {
            try (DirectoryStream<Path> d = Files.newDirectoryStream(folder, "*.declares.json")) {
                for (final Path p : d) files.add(p);
            } catch (final IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
        files.sort(null);
        for (final Path p : declares) if (!files.contains(p.toAbsolutePath().normalize())) files.add(p.toAbsolutePath().normalize());
        for (final Path p : files) {
            try {
                v = v.with(p.getFileName().toString(), text(p));
            } catch (final Vocabulary.Refused ex) {
                faults.addAll(ex.faults);
            }
        }
        return v;
    }

    public static Checker.Result check(final Path file, final List<Path> declares) {
        final Path abs = file.toAbsolutePath().normalize();
        final List<String> faults = new ArrayList<>();
        final Vocabulary v = vocabulary(abs.getParent(), declares, faults);
        final Checker.Result r = Checker.check(abs.getFileName().toString(), text(abs), v, name -> {
            final Path p = abs.getParent().resolve(name);
            return Files.isRegularFile(p) ? text(p) : null;
        });
        if (faults.isEmpty()) return r;
        final List<String> errors = new ArrayList<>(faults);
        errors.addAll(r.errors());
        return new Checker.Result(r.tree(), errors, r.warnings());
    }

    public static Haunt.Result guardian(final Path file) {
        return Haunt.check(text(file));
    }

    /** A group file, checked with the bodies beside it. */
    public static Group.Result group(final Path file) {
        final Path abs = file.toAbsolutePath().normalize();
        return Group.check(text(abs), name -> {
            final Path p = abs.getParent().resolve(name);
            return Files.isRegularFile(p) ? text(p) : null;
        });
    }

    /** A tree with no fault, or {@link Refused}. */
    public static Tree tree(final Path file, final List<Path> declares) {
        final Checker.Result r = check(file, declares);
        if (!r.errors().isEmpty()) {
            throw new Refused(file.getFileName() + " is refused:\n" + String.join("\n", r.errors().stream().map(x -> "  " + x).toList()), r.errors());
        }
        return r.tree();
    }
}
