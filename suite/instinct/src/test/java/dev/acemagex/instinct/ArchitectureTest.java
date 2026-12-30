package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The mind without a game names nothing but the JDK (docs/engine.md): every class of
 * {@code core}, {@code core.json} and {@code tool} may name only {@code java/} and those three packages, so the command
 * line runs on the bare jar; way-finding, {@code way}, knows nothing of the mind either, only the JDK and itself, so it
 * can be handed a map and run anywhere; and no class anywhere in Instinct names another suite mod ({@code dev/acemagex/<id>}), but
 * that the game side, {@code world}, may name Heddle's {@code api}.
 * Read from the compiled classes' constant pools, so a name written as a string counts too.
 */
class ArchitectureTest {
    static final String OWN = "dev/acemagex/instinct/";
    static final List<String> PLAIN = List.of(OWN + "core/", OWN + "tool/", OWN + "way/");

    static Path classes() throws URISyntaxException {
        Path p = Path.of(dev.acemagex.instinct.core.Mind.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return p;
    }

    /** Every class name and string a class file's constant pool holds, slashed. */
    static Set<String> names(final InputStream in) throws IOException {
        final Set<String> out = new LinkedHashSet<>();
        final DataInputStream d = new DataInputStream(in);
        d.readInt();
        d.readUnsignedShort();
        d.readUnsignedShort();
        final int n = d.readUnsignedShort();
        for (int i = 1; i < n; i++) {
            final int tag = d.readUnsignedByte();
            switch (tag) {
                case 1 -> out.add(d.readUTF());
                case 3, 4 -> d.readInt();
                case 5, 6 -> {
                    d.readLong();
                    i++;
                }
                case 7, 8, 16, 19, 20 -> d.readUnsignedShort();
                case 9, 10, 11, 12, 17, 18 -> d.readInt();
                case 15 -> {
                    d.readUnsignedByte();
                    d.readUnsignedShort();
                }
                default -> throw new IOException("constant pool tag " + tag);
            }
        }
        return out;
    }

    /** The class names a pool's texts mention: Lpkg/Name; in descriptors, and bare pkg/Name or pkg.Name. */
    static List<String> mentioned(final Set<String> texts) {
        final List<String> out = new ArrayList<>();
        final Matcher m = Pattern.compile("([a-z][a-z0-9_]*[/.])+[A-Za-z_$][A-Za-z0-9_$]*").matcher("");
        for (final String t : texts) {
            m.reset(t);
            while (m.find()) {
                final String s = m.group().replace('.', '/');
                if (s.chars().filter(c -> c == '/').count() >= 2) out.add(s);
            }
        }
        return out;
    }

    static List<String> breaches(final Path root) throws IOException {
        final List<String> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (final Path f : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                final String cls = root.relativize(f).toString().replace('\\', '/');
                final Set<String> texts;
                try (InputStream in = Files.newInputStream(f)) {
                    texts = names(in);
                }
                for (final String name : mentioned(texts)) {
                    final Matcher other = Pattern.compile("^dev/acemagex/([a-z]+)/").matcher(name);
                    if (other.find() && !other.group(1).equals("instinct") && !((cls.startsWith(OWN + "world/") || cls.startsWith(OWN + "client/")) && name.startsWith("dev/acemagex/heddle/api/"))) out.add(cls + " names another suite mod: " + name);
                }
                if (PLAIN.stream().noneMatch(cls::startsWith)) continue;
                for (final String name : mentioned(texts)) {
                    if (knowsTheMind(cls, name)) out.add(cls + " names " + name + ": way-finding knows nothing of the mind");
                    if (name.startsWith("java/") || name.startsWith(OWN + "core/") || name.startsWith(OWN + "tool/") || name.startsWith(OWN + "way/")) continue;
                    if (!name.contains("/") || name.startsWith(OWN + "api/")) continue;
                    if (name.startsWith("dev/acemagex/instinct/") && !name.startsWith(OWN + "core") && !name.startsWith(OWN + "tool")) {
                        out.add(cls + " names " + name + ", outside the mind's own packages");
                        continue;
                    }
                    if (looksLikeClass(name)) out.add(cls + " names " + name);
                }
            }
        }
        return out;
    }

    /** Whether a class of way-finding names one of Instinct's other packages. */
    static boolean knowsTheMind(final String cls, final String name) {
        return cls.startsWith(OWN + "way/") && name.startsWith(OWN) && !name.startsWith(OWN + "way/");
    }

    /** A dotted or slashed text that names a package of a library, not a resource path or words of a message. */
    static boolean looksLikeClass(final String name) {
        return Pattern.compile("^(net|com|org|io|it|dev|software|top|javax|jdk|sun)/").matcher(name).find() && !name.startsWith("META-INF");
    }

    @Test
    void theMindNamesNothingButTheJdkAndNoOtherSuiteMod() throws Exception {
        assertEquals(List.of(), breaches(classes()));
    }

    @Test
    void controlWayFindingMayNameItselfAndNothingElseOfInstincts() {
        assertTrue(knowsTheMind(OWN + "way/Search", OWN + "core/Mind"));
        assertTrue(knowsTheMind(OWN + "way/Search", OWN + "tool/Lands"));
        assertTrue(!knowsTheMind(OWN + "way/Search", OWN + "way/Floors"));
        assertTrue(!knowsTheMind(OWN + "tool/WayTrial", OWN + "core/Mind"));
    }

    @Test
    void controlAPlantedNameIsSeen() throws Exception {
        final Set<String> texts = Set.of("Lnet/minecraft/world/entity/Mob;", "dev.acemagex.heddle.api.Rules", "META-INF/heddle/schemas/rule.schema.json");
        final List<String> named = mentioned(texts);
        assertTrue(named.contains("net/minecraft/world/entity/Mob"), named.toString());
        assertTrue(named.contains("dev/acemagex/heddle/api/Rules"), named.toString());
        assertTrue(named.stream().filter(ArchitectureTest::looksLikeClass).noneMatch(n -> n.contains("META-INF")), named.toString());
    }
}
