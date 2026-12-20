package dev.acemagex.cantrip.cast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.cast.KeptPresses.Tried;
import dev.acemagex.cantrip.cast.Messages.Answer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Presses that wait their turn (the sketch of 0.4.0, section 4). */
class KeptPressesTest {

    private static final int BUFFER = 10;

    /** A hand with a recovery of 10 ticks and a cooldown for each face, and what it has cast. */
    private static final class Hand {
        long now;
        long recovers;
        final Map<Integer, Long> ready = new HashMap<>();
        final List<String> cast = new ArrayList<>();
        final List<String> told = new ArrayList<>();
        final KeptPresses<Integer> kept = new KeptPresses<>();

        Tried attempt(final int face) {
            if (now < recovers) return new Tried(Answer.RECOVERY, (int) (recovers - now));
            final long r = ready.getOrDefault(face, 0L);
            if (now < r) return new Tried(Answer.COOLDOWN, (int) (r - now));
            recovers = now + 10;
            cast.add(face + "@" + now);
            return new Tried(Answer.CAST, 0);
        }

        void press(final int face) {
            final Tried t = attempt(face);
            if (KeptPresses.keeps(t, BUFFER)) kept.keep(face, face);
        }

        void run(final int ticks) {
            for (int i = 0; i < ticks; i++) {
                now++;
                kept.turn(this::attempt, BUFFER, (p, t) -> told.add(p + " " + t.answer()));
            }
        }
    }

    @Test
    void aRollOverFourKeysCastsAllFourInOrder() {
        final Hand h = new Hand();
        for (int f = 1; f <= 4; f++) {
            h.press(f);
            h.now++;
        }
        h.run(60);
        assertEquals(List.of("1@0", "2@10", "3@20", "4@30"), h.cast);
        assertTrue(h.kept.isEmpty());
    }

    @Test
    void aFacePressedAgainGoesToTheEnd() {
        final Hand h = new Hand();
        h.press(1);
        h.press(2);
        h.press(3);
        assertEquals(Optional.of(2), h.kept.keep(2, 2));
        h.run(40);
        assertEquals(List.of("1@0", "3@10", "2@20"), h.cast);
    }

    @Test
    void aShortCooldownWaitsAndHoldsNobodyUp() {
        final Hand h = new Hand();
        h.ready.put(1, 8L);
        h.press(1);
        h.press(2);
        assertEquals(List.of("2@0"), h.cast);
        h.run(30);
        assertEquals(List.of("2@0", "1@10"), h.cast);
    }

    @Test
    void oneStillCoolingLetsTheNextInTheRowGoFirst() {
        final Hand h = new Hand();
        h.press(3);
        h.ready.put(1, 15L);
        h.press(1);
        h.press(2);
        h.run(40);
        assertEquals(List.of("3@0", "2@10", "1@20"), h.cast);
    }

    @Test
    void aLongCooldownFoundWhenItsTurnComesIsToldAndLetGo() {
        final Hand h = new Hand();
        h.press(1);
        h.ready.put(2, 60L);
        h.press(2);
        assertFalse(h.kept.isEmpty(), "it met the recovery, so it was kept");
        h.run(80);
        assertEquals(List.of("1@0"), h.cast);
        assertEquals(List.of("1 CAST").size(), h.told.size());
        assertEquals(List.of("2 COOLDOWN"), h.told);
    }

    @Test
    void whatIsKeptAndWhatIsNot() {
        assertTrue(KeptPresses.keeps(new Tried(Answer.RECOVERY, 400), BUFFER), "the player's own pace, however long");
        assertTrue(KeptPresses.keeps(new Tried(Answer.COOLDOWN, 10), BUFFER));
        assertFalse(KeptPresses.keeps(new Tried(Answer.COOLDOWN, 11), BUFFER));
        for (final Answer a : List.of(Answer.CAST, Answer.NO_CHARGE, Answer.CLAIMED, Answer.NO_PLACE, Answer.NOT_ALLOWED, Answer.SILENCED)) {
            assertFalse(KeptPresses.keeps(new Tried(a, 0), BUFFER), a.name());
        }
    }

    @Test
    void puttingTheStaffAwayDropsAll() {
        final Hand h = new Hand();
        h.press(1);
        h.press(2);
        h.press(3);
        assertEquals(List.of(2, 3), h.kept.clear());
        h.run(40);
        assertEquals(List.of("1@0"), h.cast);
    }
}
