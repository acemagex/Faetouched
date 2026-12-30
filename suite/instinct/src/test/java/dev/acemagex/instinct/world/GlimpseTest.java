package dev.acemagex.instinct.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** What the looking classes may ask of a creature. Not beside ShowTest: tools/instinct-mutants.js runs that without the classes of the game's side. */
class GlimpseTest {
    private static final String OWN = "dev/acemagex/instinct/";
    /** All that they may call of a creature and its mind: each of these gives what is written down. Whoever adds one must see that it does no more. */
    private static final Map<String, Set<String>> MAY = Map.ofEntries(
            Map.entry("world/Minds", Set.of("of")),
            Map.entry("world/Life", Set.of("mind", "level", "someone", "held", "walker")),
            Map.entry("world/Trees$Grown", Set.of("tree")),
            Map.entry("core/Mind", Set.of("known", "knownNumber", "readAt", "t", "at", "entered", "left", "rests", "line", "recent", "tree", "watched")),
            Map.entry("core/json/Json$Obj", Set.of("get")),
            Map.entry("world/Packs$Member", Set.of("mates", "group")),
            Map.entry("world/Crossings$Cross", Set.of("way", "stage")),
            Map.entry("world/Crossings$Offer", Set.of("way")),
            Map.entry("world/Walks", Set.of("journey", "body")),
            Map.entry("way/Journey", Set.of("now", "guesses", "legs", "at", "leads", "aim", "land")),
            // a look for a way: a turn of it is not ours to give
            Map.entry("world/Finder$Seek", Set.of("looked", "ticks", "said", "land", "forgets")),
            Map.entry("way/Search$Ask", Set.of("x0", "y0", "z0", "x1", "y1", "z1", "area")),
            Map.entry("way/Leg", Set.of("along", "points", "way", "x0", "z0")),
            Map.entry("way/Body", Set.of("cells")),
            Map.entry("way/Area", Set.of("holds")),
            // where it can stand is asked of a map with a sweep of our own; neither gives the map a cube
            Map.entry("way/Floors", Set.of("cubeY")),
            Map.entry("way/Going", Set.of("<init>")),
            Map.entry("way/Sweep", Set.of("<init>", "under", "stands")));
    /** The view's own, which hold nothing of a creature. */
    private static final List<String> OURS = List.of("core/show/", "world/Glimpse", "world/Show", "world/Notes", "way/Trace", "way/Standing");

    @Test
    void whoeverLooksOnAsksNothingThatIsWorkedOut() throws IOException {
        final Set<String> wrong = new TreeSet<>();
        final Set<String> asked = new TreeSet<>();
        for (final String cls : List.of("world/Glimpse", "world/Shows", "world/Shows$Eyed", "world/Notes", "core/show/Reading", "way/Standing", "way/Trace")) {
            for (final String[] call : calls(OWN + cls)) {
                if (!call[0].startsWith(OWN)) continue;
                final String of = call[0].substring(OWN.length());
                if (OURS.stream().anyMatch(of::startsWith)) continue;
                asked.add(call[1]);
                if (!MAY.getOrDefault(of, Set.of()).contains(call[1])) wrong.add(cls + " calls " + of + "." + call[1]);
            }
        }
        assertEquals(Set.of(), wrong);
        assertTrue(asked.containsAll(Set.of("known", "mates", "someone", "legs", "said", "under")), "the calls were not found: " + asked);
    }

    /** The methods that a class calls: of whom, and which. */
    private static List<String[]> calls(final String cls) throws IOException {
        final Map<Integer, Object> pool = new HashMap<>();
        final List<int[]> methods = new ArrayList<>();
        try (InputStream file = GlimpseTest.class.getResourceAsStream("/" + cls + ".class")) {
            final DataInputStream in = new DataInputStream(file);
            in.readLong();
            final int n = in.readUnsignedShort();
            for (int i = 1; i < n; i++) {
                final int tag = in.readUnsignedByte();
                switch (tag) {
                    case 1 -> pool.put(i, in.readUTF());
                    case 3, 4 -> in.readInt();
                    case 5, 6 -> {
                        in.readLong();
                        i++;
                    }
                    case 7, 8, 16, 19, 20 -> pool.put(i, in.readUnsignedShort());
                    case 10, 11 -> methods.add(new int[] {in.readUnsignedShort(), in.readUnsignedShort()});
                    case 12 -> {
                        pool.put(i, in.readUnsignedShort());
                        in.readUnsignedShort();
                    }
                    case 9, 17, 18 -> in.readInt();
                    case 15 -> {
                        in.readUnsignedByte();
                        in.readUnsignedShort();
                    }
                    default -> throw new IOException("constant pool tag " + tag);
                }
            }
        }
        final List<String[]> out = new ArrayList<>();
        for (final int[] m : methods) out.add(new String[] {(String) pool.get((Integer) pool.get(m[0])), (String) pool.get((Integer) pool.get(m[1]))});
        return out;
    }
}
