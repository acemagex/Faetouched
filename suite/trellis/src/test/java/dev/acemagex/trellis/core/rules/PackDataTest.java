package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.data.TrellisReaders;
import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.GardenData.PairTable.Pair;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The pack's own garden data beside this suite, in the folder the build file names: every file read, crossbreeds of its
 * own for every tier, and a scripted player's win at each tier. Without that folder (the suite built alone) nothing is
 * asked, and the build says so and where it belongs.
 */
class PackDataTest {

    /** As ScriptedTest: tier 1's wins fall in two heaps (246 to 413 s), and the median of ten boards landed in either. */
    private static final int BOARDS = 20;
    private static TrellisReaders.Loaded pack;
    /** The folders the game reads, and the files that lie anywhere else under the garden's folder. */
    private static final Set<String> KINDS = Set.of("species", "pairs", "pest", "weed", "tier", "settings");
    private static List<String> astray;
    /** By tier: the sets of four seeds that may begin it, and what can be bred in it and in no lower one. */
    private static final Map<Integer, List<List<String>>> FOURS = new HashMap<>();
    private static final Map<Integer, Set<String>> OWN = new HashMap<>();
    /** The most kinds of seeds one garden's hand can come to hold: a species bred there is another kind than the one brought. */
    private static int most;

    @BeforeAll
    static void find() throws Exception {
        final Path root = Path.of(System.getProperty("trellis.pack"));
        assumeTrue(Files.isDirectory(root), "the pack's garden data is missing: there is no folder " + root);
        final TrellisReaders.Files f = TestData.files(root, root.getParent().getFileName() + ":");
        try (Stream<Path> all = Files.walk(root)) {
            astray = all.filter(Files::isRegularFile).map(root::relativize)
                    .filter(p -> p.getNameCount() != 2 || !KINDS.contains(p.getName(0).toString())).map(Path::toString).sorted().toList();
        }
        pack = TrellisReaders.read(f);
        search();
    }

    /** Every four seeds, each at its own tier: whether they may begin it, and what they breed there. */
    private static void search() {
        final GardenData d = pack.data();
        final Map<Integer, Set<String>> bred = new HashMap<>();
        final List<Species> all = d.species().values().stream().sorted(Comparator.comparing(Species::id)).toList();
        final int n = all.size();
        for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) for (int k = j + 1; k < n; k++) for (int l = k + 1; l < n; l++) {
            final List<Species> four = List.of(all.get(i), all.get(j), all.get(k), all.get(l));
            final int tier = four.stream().mapToInt(Species::tier).max().orElseThrow();
            final List<String> ids = four.stream().map(Species::id).toList();
            final int rounds = d.tiers().containsKey(tier) ? d.tiers().get(tier).rounds() : 0;
            if (rounds == 0 || BeginCheck.bestRound(ids, d) < rounds) continue;
            FOURS.computeIfAbsent(tier, t -> new ArrayList<>()).add(ids);
            final Set<String> here = bred(ids, rounds, d);
            most = Math.max(most, ids.size() + here.size());
            bred.computeIfAbsent(tier, t -> new TreeSet<>()).addAll(here);
        }
        final Set<String> lower = new TreeSet<>();
        for (int tier = 1; tier <= 11; tier++) {
            final Set<String> own = new TreeSet<>(bred.getOrDefault(tier, Set.of()));
            own.removeAll(lower);
            lower.addAll(own);
            OWN.put(tier, own);
        }
    }

    /** What four seeds give within a garden's rounds: a plant bred in one round is a parent in the next, whatever its tier. */
    private static Set<String> bred(final List<String> four, final int rounds, final GardenData d) {
        final Set<String> here = new TreeSet<>(four);
        final Set<String> out = new TreeSet<>();
        for (int r = 1; r <= rounds; r++) {
            final List<String> next = d.pairs().all().stream().filter(p -> here.contains(p.a()) && here.contains(p.b())).map(Pair::child).toList();
            here.addAll(next);
            out.addAll(next);
        }
        return out;
    }

    @Test
    void everyFileIsReadWithoutAWord() {
        assertEquals(List.of(), pack.refused());
        assertEquals(List.of(), pack.warnings(), "a tier nobody can begin, a crossbreed below its parent, a tier told twice");
        assertEquals(List.of(), astray, "files in no folder the garden reads");
        assertEquals(11, pack.data().tiers().size());
        // the ones the search in the readers is quick for (TrellisReaders.beginnable)
        assertTrue(pack.data().species().size() < 80, "the load's search grows with the species");
        for (final Species s : pack.data().species().values()) assertFalse(s.model().isEmpty(), s.id() + " names no model");
    }

    @Test
    void noGardenBreedsMoreKindsThanTheRingOfSeedsShows() {
        assertTrue(most > 4 && most <= Rings.MOST, "a garden may hold " + most + " kinds of seeds, and those past " + Rings.MOST + " can't be chosen");
    }

    /** The author: "There should be crossbreeding options that are unique for every tier". */
    @Test
    void everyTierHasCrossbreedsNoLowerTierCanMake() {
        final List<Integer> none = new ArrayList<>();
        for (int tier = 1; tier <= 11; tier++) {
            System.out.println("trellis pack: tier " + tier + " alone breeds " + OWN.get(tier));
            if (OWN.get(tier).isEmpty()) none.add(tier);
        }
        assertEquals(List.of(), none, "tiers with no crossbreed of their own");
    }

    /**
     * Four seeds for a tier: the least difficult of those with which the scripted player breeds a species of the tier's
     * own on its way to the round. A four that wins only by breeding again a species it brought is passed over: the
     * game allows it, but that player never plans it.
     */
    private static List<String> four(final int tier) {
        final GardenData d = pack.data();
        final List<List<String>> all = new ArrayList<>(FOURS.getOrDefault(tier, List.of()));
        all.sort(Comparator.comparingInt((List<String> four) -> four.stream().mapToInt(s -> d.species().get(s).difficulty()).sum()).thenComparing(Object::toString));
        for (final List<String> four : all) {
            final List<ScriptedPlayer.Step> plan = ScriptedPlayer.plan(GardenSession.begin(four, 12, 12, 1, d, new FakeHost()).session());
            if (plan.stream().anyMatch(st -> OWN.get(tier).contains(st.child()))) return four;
        }
        throw new AssertionError("no four seeds win tier " + tier + " with a species of its own");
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
            // no seed in hand and too little mana for one (ScriptedTest says the same of tier 11).
            if (times.size() < BOARDS - 2 || !(median <= 0.6 * timer)) bad.add("tier " + tier + ": won " + times.size() + ", median " + median + " of " + timer);
        }
        assertEquals(List.of(), bad);
    }
}
