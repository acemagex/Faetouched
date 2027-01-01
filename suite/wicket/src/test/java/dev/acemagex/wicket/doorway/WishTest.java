package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Wish.Difficulty;
import dev.acemagex.wicket.doorway.Wish.Mode;
import org.junit.jupiter.api.Test;

class WishTest {

    @Test
    void eachClickGoesOnToTheNextAndComesRoundAgain() {
        final Wish w = new Wish();
        assertEquals(Mode.SURVIVAL, w.mode());
        w.nextMode();
        assertEquals(Mode.CREATIVE, w.mode());
        w.nextMode();
        assertEquals(Mode.HARDCORE, w.mode());
        w.nextMode();
        assertEquals(Mode.SURVIVAL, w.mode());
        assertEquals(Difficulty.NORMAL, w.difficulty());
        for (final Difficulty d : new Difficulty[] {Difficulty.HARD, Difficulty.PEACEFUL, Difficulty.EASY, Difficulty.NORMAL}) {
            assertTrue(w.nextDifficulty());
            assertEquals(d, w.difficulty());
        }
    }

    @Test
    void aHardcoreWorldIsHardAndAllowsNoCommandsAndTheRestComesBackAfterIt() {
        final Wish w = new Wish();
        w.turnCommands();
        assertTrue(w.commands());
        w.nextMode();
        w.nextMode();
        assertEquals(Difficulty.HARD, w.difficulty());
        assertFalse(w.commands());
        assertFalse(w.free());
        assertFalse(w.nextDifficulty());
        assertFalse(w.turnCommands());
        w.nextMode();
        assertEquals(Difficulty.NORMAL, w.difficulty());
        assertTrue(w.commands());
    }

    @Test
    void commandsGoWithTheModeUntilSomebodyPicksThem() {
        final Wish w = new Wish();
        assertFalse(w.commands());
        w.nextMode();
        assertTrue(w.commands());
        assertNull(w.commandsPicked());
        w.turnCommands();
        assertFalse(w.commands());
        assertEquals(false, w.commandsPicked());
    }

    @Test
    void whatIsPickedByHandStaysWhenTheGameSaysWhatItBeginsWith() {
        final Wish picked = new Wish();
        picked.nextMode();
        picked.nextDifficulty();
        picked.usual(Mode.SURVIVAL, Difficulty.EASY, false);
        assertEquals(Mode.CREATIVE, picked.mode());
        assertEquals(Difficulty.HARD, picked.difficulty());
        assertTrue(picked.commands(), "nobody picked these, so they still go with the mode");
        final Wish untouched = new Wish();
        untouched.usual(Mode.SURVIVAL, Difficulty.EASY, true);
        assertEquals(Difficulty.EASY, untouched.difficulty());
        assertTrue(untouched.commands(), "another mod switched them on");
        assertNull(untouched.commandsPicked());
    }
}
