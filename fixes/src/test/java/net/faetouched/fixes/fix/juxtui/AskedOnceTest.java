package net.faetouched.fixes.fix.juxtui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AskedOnceTest {

    @Test
    void theFirstAnswerIsKept() {
        final AskedOnce question = new AskedOnce(false);
        assertNull(question.answer(), "asked at least once");
        assertFalse(question.remember(false));
        assertEquals(false, question.answer(), "a no is remembered as well as a yes");
    }

    @Test
    void verifyModeAsksEveryTimeAndNoticesAChange() {
        final long checks = AskedOnce.VERIFIED.checks();
        final long mismatches = AskedOnce.VERIFIED.mismatches();
        final AskedOnce question = new AskedOnce(true);
        assertTrue(question.remember(true));
        assertNull(question.answer(), "so it is asked again");
        assertTrue(question.remember(true));
        assertEquals(checks + 1, AskedOnce.VERIFIED.checks());
        assertEquals(mismatches, AskedOnce.VERIFIED.mismatches());
        assertFalse(question.remember(false), "the question's own answer counts");
        assertEquals(mismatches + 1, AskedOnce.VERIFIED.mismatches());
    }
}
