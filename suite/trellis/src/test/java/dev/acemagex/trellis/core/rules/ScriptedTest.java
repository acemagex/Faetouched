package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Scripted sessions on the starting data under the author's present rules (the contract's 9a tests: "A scripted session
 * per tier"), the numbers check's question asked again of the code itself. Tagged "scripted" so the mutants can leave
 * it out. Each case prints its medians, for the report to compare with the check's.
 */
@Tag("scripted")
class ScriptedTest {

    static final int BOARDS = 20;

    record Run(int won, List<Integer> times, int timer) {
        double median() {
            if (times.isEmpty()) return Double.NaN;
            final List<Integer> t = new ArrayList<>(times);
            Collections.sort(t);
            return t.get(t.size() / 2);
        }
    }

    static Run run(final List<String> four, final ScriptedPlayer.Style style, final int boards) {
        int won = 0;
        final List<Integer> times = new ArrayList<>();
        int timer = 0;
        for (int k = 0; k < boards; k++) {
            final GardenSession s = GardenSession.begin(TestData.ids(four.toArray(String[]::new)), 12, 12, 1000 + k, TestData.data(), new FakeHost()).session();
            timer = (int) s.tierDef.timer();
            final int t = ScriptedPlayer.play(s, style, k, timer);
            if (t > 0) {
                won++;
                times.add(t);
            } else if (style == ScriptedPlayer.Style.PROMPT) {
                System.out.printf("trellis scripted: LOST %s board %d: %s%n", four.get(0), k, ScriptedPlayer.lastTrace);
            }
        }
        return new Run(won, times, timer);
    }

    private static void report(final String what, final Run r) {
        System.out.printf("trellis scripted: %s: won %d of %d in time, median %.0f s of %d s (%.0f%%)%n", what, r.won(), BOARDS,
                r.median(), r.timer(), 100 * r.median() / r.timer());
    }

    @Test
    void aPromptPlayerWinsTiersOneFiveNineAndElevenWellInTime() {
        final Object[][] cases = {
            { "tier 1", List.of("dewcap", "glimmerbean", "thimbleroot", "hushmoss") },
            { "tier 5", List.of("saltreed", "dewcap", "glimmerbean", "thimbleroot") },
            { "tier 9", List.of("ashblossom", "glimmerbean", "brindlewort", "dewcap") },
            { "tier 11", List.of("glimmerbean", "brindlewort", "ashblossom", "starglass") },
        };
        final List<Run> runs = new ArrayList<>();
        for (final Object[] c : cases) {
            @SuppressWarnings("unchecked")
            final Run r = run((List<String>) c[1], ScriptedPlayer.Style.PROMPT, BOARDS);
            report("prompt, " + c[0], r);
            runs.add(r);
        }
        for (int k = 0; k < cases.length; k++) {
            final Run r = runs.get(k);
            // Tier 11: the two boards of 20 this player loses were traced (2026-12-12) to the player, not a rule: its
            // income plants wilt under the weeds until it has no mana and no seed left, or a brought seed waits on an
            // empty slot that weeds keep landing on. The numbers check's walking player won 40 of 40.
            final int least = k == 3 ? BOARDS - 2 : BOARDS;
            assertTrue(r.won() >= least, cases[k][0] + ": a prompt player wins in time (" + r.won() + " of " + BOARDS + ")");
            assertTrue(r.median() <= 0.6 * r.timer(), cases[k][0] + ": well inside the timer (median " + r.median() + " of " + r.timer() + ")");
        }
    }

    @Test
    void aPlayerWhoNeverWatersLosesTierOne() {
        final Run r = run(List.of("dewcap", "glimmerbean", "thimbleroot", "hushmoss"), ScriptedPlayer.Style.NEVER_WATERS, BOARDS);
        report("never waters, tier 1", r);
        assertEquals(0, r.won());
    }

    @Test
    void aPlayerWhoIgnoresPestsLosesFromTierThree() {
        final Run r = run(List.of("emberpod", "dewcap", "glimmerbean", "hushmoss"), ScriptedPlayer.Style.IGNORES_PESTS, BOARDS);
        report("ignores pests, tier 3", r);
        assertEquals(0, r.won());
    }

    @Test
    void aPlayerWhoNeverScythesLosesTierElevenMostly() {
        final Run r = run(List.of("glimmerbean", "brindlewort", "ashblossom", "starglass"), ScriptedPlayer.Style.NEVER_SCYTHES, BOARDS);
        report("never scythes, tier 11", r);
        assertTrue(r.won() <= BOARDS / 2, "won " + r.won() + " of " + BOARDS);
    }
}
