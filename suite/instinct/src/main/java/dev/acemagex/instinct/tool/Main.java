package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.Haunt;
import dev.acemagex.instinct.core.Vocabulary;
import dev.acemagex.instinct.core.group.Group;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Instinct's command line (suite/instinct/README.md, "The command line"): an agent checks a creature, plays its stories, runs random fights,
 * replays a log and asks it why, with no game. Run through {@code node tools/instinct.js <command> ...}, which finds Java
 * and the jars. Exit 0 good, 1 refused or wrong, 2 used wrongly.
 */
public final class Main {
    private static final String USE = """
            node tools/instinct.js <command> ...
              check <tree> [--declares <file>]...   everything wrong with a creature's file, each with its place and its cure;
                                                    also a group's, <name>.group.json, and a guardian's, <name>.guardian.json
              picture <tree>                        the tree in plain words
              play <story> [--log <file>]           a story told in facts, with what is expected when
              stories <folder>                      every story in a folder
              wild <tree> [runs] [ticks]            facts at random: states and doors never come to, going to and fro, trouble
              replay <log>                          a log's facts again: does the same come out?
              ask <log> <state> <tick>              why it did or did not go to that state at that tick
              shelf                                 every kind of fact, task and aspect there is
              way [lands] [folder] [--precision <p>]  the long trial of way-finding: figures over so many made-up lands of
                                                    each kind (100), and over the pack's own land in that folder;
                                                    with that precision, 0 to 1, in place of each body's own
              chase [lands]                         what it costs to hunt somebody who runs, for one and for forty, and
                                                    how far behind they are, over so many lands of each kind (10)
            A *.declares.json beside the tree is read with it; --declares names another.""";

    private Main() {
    }

    public static void main(final String[] args) {
        final PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        System.exit(run(args, out));
    }

    /** The command line, for the tests as for the shell: its exit code. */
    public static int run(final String[] argv, final PrintStream out) {
        final List<String> args = new ArrayList<>();
        final List<Path> declares = new ArrayList<>();
        Path logTo = null;
        double precision = Double.NaN;
        for (int i = 0; i < argv.length; i++) {
            if (argv[i].equals("--declares") && i + 1 < argv.length) declares.add(Path.of(argv[++i]));
            else if (argv[i].equals("--log") && i + 1 < argv.length) logTo = Path.of(argv[++i]);
            else if (argv[i].equals("--precision") && i + 1 < argv.length) precision = Double.parseDouble(argv[++i]);
            else args.add(argv[i]);
        }
        if (args.isEmpty()) {
            out.println(USE);
            return 2;
        }
        final String cmd = args.get(0);
        final int wants = switch (cmd) {
            case "check", "picture", "play", "stories", "wild", "replay" -> 1;
            case "ask" -> 3;
            case "shelf", "way", "chase" -> 0;
            default -> -1;
        };
        if (wants < 0) {
            out.println("there is no command \"" + cmd + "\"\n" + USE);
            return 2;
        }
        if (args.size() - 1 < wants) {
            out.println(cmd + " wants " + (wants == 1 ? "a file" : "a log, a state and a tick") + "\n" + USE);
            return 2;
        }
        try {
            switch (cmd) {
                case "check": {
                    if (args.get(1).endsWith(".group.json")) {
                        final Group.Result g = Load.group(Path.of(args.get(1)));
                        g.errors().forEach(x -> out.println("wrong  " + x));
                        out.println(g.errors().isEmpty() ? "good: " + g.group().kinds().size() + " kinds of member" : "refused: " + g.errors().size() + " wrong");
                        return g.errors().isEmpty() ? 0 : 1;
                    }
                    if (args.get(1).endsWith(".guardian.json")) {
                        final Haunt.Result h = Load.guardian(Path.of(args.get(1)));
                        h.errors().forEach(x -> out.println("wrong  " + x));
                        out.println(h.errors().isEmpty() ? "good: " + h.haunt().creature + (h.haunt().appears ? " appears by itself" : " appears by command only") : "refused: " + h.errors().size() + " wrong");
                        return h.errors().isEmpty() ? 0 : 1;
                    }
                    final Checker.Result r = Load.check(Path.of(args.get(1)), declares);
                    r.errors().forEach(x -> out.println("wrong  " + x));
                    r.warnings().forEach(x -> out.println("look   " + x));
                    out.println(r.errors().isEmpty() ? "good: " + r.tree().states.size() + " states, " + r.tree().facts.size() + " facts" : "refused: " + r.errors().size() + " wrong");
                    return r.errors().isEmpty() ? 0 : 1;
                }
                case "picture":
                    out.println(Picture.of(Load.tree(Path.of(args.get(1)), declares)));
                    return 0;
                case "play": {
                    final Stories.Played r = Stories.play(Path.of(args.get(1)), logTo, declares);
                    r.lines().stream().filter(l -> !l.matches("^t=\\d+ (facts|world) .*")).forEach(out::println);
                    r.wrong().forEach(w -> out.println("WRONG " + w));
                    out.println(r.wrong().isEmpty() ? "as told" : "failed");
                    return r.wrong().isEmpty() ? 0 : 1;
                }
                case "stories": {
                    final List<Path> files = new ArrayList<>();
                    try (DirectoryStream<Path> d = Files.newDirectoryStream(Path.of(args.get(1)), "*.json")) {
                        for (final Path p : d) files.add(p);
                    } catch (final IOException ex) {
                        throw new UncheckedIOException(ex);
                    }
                    files.sort(null);
                    int bad = 0;
                    for (final Path p : files) {
                        final String name = p.getFileName().toString().replaceFirst("\\.json$", "");
                        try {
                            final Stories.Played r = Stories.play(p, null, declares);
                            if (r.wrong().isEmpty()) out.println("as told  " + name);
                            else {
                                bad++;
                                out.println("WRONG    " + name + ": " + String.join("; ", r.wrong()));
                            }
                        } catch (final Load.Refused ex) {
                            bad++;
                            out.println("WRONG    " + name + ": " + ex.getMessage().replace("\n", " "));
                        }
                    }
                    out.println((files.size() - bad) + " of " + files.size() + " as told");
                    return bad == 0 ? 0 : 1;
                }
                case "wild": {
                    final int runs = args.size() > 2 ? Integer.parseInt(args.get(2)) : 200;
                    final int ticks = args.size() > 3 ? Integer.parseInt(args.get(3)) : 3000;
                    out.print(Wild.run(Load.tree(Path.of(args.get(1)), declares), runs, ticks).text());
                    return 0;
                }
                case "replay": {
                    final Stories.Again r = Stories.again(Path.of(args.get(1)), Integer.MAX_VALUE, declares);
                    if (r.same()) {
                        out.println("the same " + r.told().size() + " lines came out");
                        return 0;
                    }
                    out.println("DIFFERENT:");
                    int shown = 0;
                    for (int i = 0; i < Math.max(r.told().size(), r.got().size()) && shown < 5; i++) {
                        final String a = i < r.told().size() ? r.told().get(i) : "(nothing)";
                        final String b = i < r.got().size() ? r.got().get(i) : "(nothing)";
                        if (!a.equals(b)) {
                            out.println("  log: " + a + "\n  now: " + b);
                            shown++;
                        }
                    }
                    return 1;
                }
                case "ask":
                    out.println(Stories.why(Path.of(args.get(1)), args.get(2), Integer.parseInt(args.get(3)), declares));
                    return 0;
                case "chase":
                    Chase.run(args.size() > 1 ? Integer.parseInt(args.get(1)) : 10, out);
                    return 0;
                case "way":
                    try {
                        return WayTrial.run(args.size() > 1 ? Integer.parseInt(args.get(1)) : 100, args.size() > 2 ? Path.of(args.get(2)) : null, precision, out);
                    } catch (final IOException ex) {
                        throw new UncheckedIOException(ex);
                    }
                default: // shelf
                    out.print(Load.vocabulary(null, declares, new ArrayList<>()).print());
                    return 0;
            }
        } catch (final Load.Refused ex) {
            out.println(ex.getMessage());
            return 1;
        } catch (final Vocabulary.Refused ex) {
            out.println(ex.getMessage());
            return 1;
        } catch (final NumberFormatException ex) {
            out.println("not a number: " + ex.getMessage() + "\n" + USE);
            return 2;
        } catch (final UncheckedIOException | IllegalArgumentException ex) {
            out.println(ex.getMessage());
            return 1;
        }
    }
}
