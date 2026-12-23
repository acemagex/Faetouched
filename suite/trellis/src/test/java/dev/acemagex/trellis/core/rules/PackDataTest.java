package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.data.TrellisReaders;
import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.GardenData.PairTable.Pair;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The pack's own garden data beside this suite, whichever namespace it is in: every file read, crossbreeds of its own for
 * every tier, and a scripted player's win at each tier. Without a pack there (the suite built alone) nothing is asked,
 * and the build says so.
 */
class PackDataTest {

    /** As ScriptedTest: tier 1's wins fall in two heaps (246 to 413 s), and the median of ten boards landed in either. */
    private static final int BOARDS = 20;
    private static TrellisReaders.Loaded pack;

    @BeforeAll
    static void find() throws Exception {
        final Path data = Path.of(System.getProperty("trellis.pack", "."));
        final List<Path> roots = new ArrayList<>();
        if (Files.isDirectory(data)) {
            try (Stream<Path> namespaces = Files.list(data)) {
                namespaces.filter(n -> Files.isDirectory(n.resolve("trellis"))).forEach(roots::add);
            }
        }
        org.junit.jupiter.api.Assumptions.assumeFalse(roots.isEmpty(), "no pack garden data under " + data.toAbsolutePath());
        assertEquals(1, roots.size(), "one namespace holds the garden's data: " + roots);
        pack = TrellisReaders.read(TestData.files(roots.get(0).resolve("trellis"), roots.get(0).getFileName() + ":"));
    }

    private static int higher(final Pair p) {
        return Math.max(pack.data().species().get(p.a()).tier(), pack.data().species().get(p.b()).tier());
    }

    @Test
    void everyFileIsReadWithoutAWord() {
        assertEquals(List.of(), pack.refused());
        assertEquals(List.of(), pack.warnings(), "a tier nobody can begin, a crossbreed below its parent, a tier told twice");
        assertEquals(11, pack.data().tiers().size());
        // the ones the search in the readers is quick for (TrellisReaders.beginnable)
        assertTrue(pack.data().species().size() < 80, "the load's search grows with the species");
        for (final Species s : pack.data().species().values()) assertFalse(s.model().isEmpty(), s.id() + " names no model");
    }

    /** The author: "There should be crossbreeding options that are unique for every tier". */
    @Test
    void everyTierHasCrossbreedsNoLowerTierCanMake() {
        for (int tier = 1; tier <= 11; tier++) {
            final int t = tier;
            final Set<String> here = pack.data().pairs().all().stream().filter(p -> higher(p) == t).map(Pair::child).collect(Collectors.toCollection(TreeSet::new));
            final Set<String> lower = pack.data().pairs().all().stream().filter(p -> higher(p) < t).map(Pair::child).collect(Collectors.toSet());
            here.removeAll(lower);
            assertFalse(here.isEmpty(), "tier " + t + " has no crossbreed of its own");
        }
    }

    /**
     * Four seeds for a tier: the least difficult of those with which the scripted player breeds a pair of the tier's own
     * on its way to the round. A four that wins only by breeding again a species it brought is passed over: the game
     * allows it, but that player never plans it.
     */
    private static List<String> four(final int tier) {
        final GardenData d = pack.data();
        final int rounds = d.tiers().get(tier).rounds();
        final List<String> pool = d.species().values().stream().filter(s -> s.tier() <= tier).map(Species::id).sorted().toList();
        final List<List<String>> all = new ArrayList<>();
        for (final String own : pool) {
            if (d.species().get(own).tier() != tier) continue;
            for (int a = 0; a < pool.size(); a++) for (int b = a + 1; b < pool.size(); b++) for (int c = b + 1; c < pool.size(); c++) {
                final List<String> four = List.of(own, pool.get(a), pool.get(b), pool.get(c));
                if (four.lastIndexOf(own) != 0 || BeginCheck.bestRound(four, d) < rounds) continue;
                all.add(four);
            }
        }
        all.sort(java.util.Comparator.comparingInt((List<String> four) -> four.stream().mapToInt(s -> d.species().get(s).difficulty()).sum()).thenComparing(Object::toString));
        for (final List<String> four : all) {
            final List<ScriptedPlayer.Step> plan = ScriptedPlayer.plan(GardenSession.begin(four, 12, 12, 1, d, new FakeHost()).session());
            if (plan.stream().anyMatch(st -> higher(new Pair(st.a(), st.b(), st.child())) == tier)) return four;
        }
        throw new AssertionError("no four seeds with a pair of its own win tier " + tier);
    }

    @Tag("scripted")
    @Test
    void aPromptPlayerWinsEveryTierWellInTime() {
        final List<String> bad = new ArrayList<>();
        for (int tier = 1; tier <= 11; tier++) {
            final List<String> four = four(tier);
            final List<Integer> times = new ArrayList<>();
            int timer = 0;
            for (int k = 0; k < BOARDS; k++) {
                final GardenSession s = GardenSession.begin(four, 12, 12, 1000 + k, pack.data(), new FakeHost()).session();
                timer = (int) s.tierDef.timer();
                final int t = ScriptedPlayer.play(s, ScriptedPlayer.Style.PROMPT, k, timer);
                if (t > 0) times.add(t);
                else System.out.printf("trellis pack: LOST tier %d board %d: %s%n", tier, k, ScriptedPlayer.lastTrace);
            }
            Collections.sort(times);
            final double median = times.isEmpty() ? Double.NaN : times.get(times.size() / 2);
            System.out.printf("trellis pack: tier %d with %s: won %d of %d, median %.0f s of %d s (%.0f%%)%n", tier, four, times.size(), BOARDS, median, timer, 100 * median / timer);
            // Two boards may be lost, each loss traced (2026-12-23) to the player and not to a rule or the data. At tiers
            // 3 and 6 it plants a spare beside its own parent, and a harvest takes all joined plants of a species, the
            // parent with them, so its two parents are never ripe together. At 10 and 11 its plants wilt until it has
            // neither mana nor seed (ScriptedTest says the same of tier 11).
            if (times.size() < BOARDS - 2 || !(median <= 0.6 * timer)) bad.add("tier " + tier + ": won " + times.size() + ", median " + median + " of " + timer);
        }
        assertEquals(List.of(), bad);
    }
}
