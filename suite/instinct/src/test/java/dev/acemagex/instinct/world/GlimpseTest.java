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
    private static final Map<String, Set<String>> MAY = Map.of(
            OWN + "world/Life", Set.of("mind", "level", "someone", "held", "walker"),
            OWN + "core/Mind", Set.of("known", "knownNumber", "readAt", "t", "at", "entered", "left", "rests", "line", "recent", "tree", "watched"),
            OWN + "world/Packs$Member", Set.of("mates", "group"),
            OWN + "world/Crossings$Cross", Set.of("way", "stage"),
            OWN + "world/Senses", Set.of(),
            OWN + "world/Crossings", Set.of(),
            OWN + "world/Stands", Set.of(),
            OWN + "world/Walks", Set.of("journey", "body"),
            OWN + "way/Journey", Set.of("now", "guesses", "legs", "at", "leads", "aim", "land"));
    /** The same of a look for a way: a turn of it is not ours to give. */
    private static final Set<String> MAY_LOOK = Set.of("looked", "ticks", "said", "land");

    @Test
    void whoeverLooksOnAsksNothingThatIsWorkedOut() throws IOException {
        final Set<String> wrong = new TreeSet<>();
        final Set<String> asked = new TreeSet<>();
        for (final String cls : List.of("world/Glimpse", "world/Shows", "world/Shows$Eyed", "world/Notes", "core/show/Reading")) {
            for (final String[] call : calls(OWN + cls)) {
                final Set<String> may = call[0].equals(OWN + "world/Finder$Seek") ? MAY_LOOK : MAY.get(call[0]);
                if (may == null) continue;
                asked.add(call[1]);
                if (!may.contains(call[1])) wrong.add(cls + " calls " + call[0] + "." + call[1]);
            }
        }
        assertEquals(Set.of(), wrong);
        assertTrue(asked.containsAll(Set.of("known", "mates", "someone", "legs", "said")), "the calls were not found: " + asked);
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
