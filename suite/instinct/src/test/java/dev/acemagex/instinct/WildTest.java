package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Stories;
import dev.acemagex.instinct.tool.Wild;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Random fights end with nothing stuck (the trial's test.js, "at random"): every state come to, every door taken there or
 * in a story, nothing left running, nothing past its time, and going to and fro under once in ten thousand ticks.
 */
class WildTest {
    static final boolean QUICK = Boolean.getBoolean("instinct.quick");

    @TestFactory
    List<DynamicTest> atRandom() {
        final Set<String> told = new HashSet<>();
        final Pattern door = Pattern.compile(" \\[(.+\\])\\]$|\\[([^\\]]+)\\]$");
        for (final java.nio.file.Path s : Creatures.allStories()) {
            for (final String l : Stories.play(s, null, List.of()).lines()) {
                final Matcher m = Pattern.compile(" -> .* \\[(.*)\\]$").matcher(l);
                if (m.find()) told.add(m.group(1));
            }
        }
        return List.of("leshy", "wisp").stream().map(c -> DynamicTest.dynamicTest(c, () -> {
            // quick (the mutants): fewer runs, but enough that the Leshy strolls 300 ticks at least once (60 were not)
            final int runs = c.equals("leshy") ? (QUICK ? 200 : 400) : (QUICK ? 60 : 100);
            final Wild.Found w = Wild.run(Creatures.tree(c + ".tree.json"), runs, 4000);
            assertEquals(List.of(), w.unseen(), c + ": states never come to");
            assertEquals(List.of(), w.untaken().stream().filter(d -> !told.contains(d)).toList(), c + ": doors taken neither at random nor in a story");
            assertEquals(Map.of(), w.trouble(), c + ": trouble");
            assertTrue((long) w.flickers() * 10000 <= (long) w.runs() * w.ticks(), c + ": to and fro " + w.flickers() + " times: " + w.sample());
            assertTrue(door != null);
        })).toList();
    }
}
