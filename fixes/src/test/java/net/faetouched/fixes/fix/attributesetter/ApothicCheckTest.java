package net.faetouched.fixes.fix.attributesetter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ApothicCheckTest {

    @Test
    void falseWhenOriginalIsFalseAndApothicIsAbsent() {
        assertFalse(ApothicCheck.apothicPresent(false, id -> false));
    }

    @Test
    void trueWhenOriginalIsFalseAndApothicIsPresent() {
        assertTrue(ApothicCheck.apothicPresent(false, "apothic_attributes"::equals));
    }

    @Test
    void trueWhenOriginalIsTrueAndApothicIsAbsent() {
        assertTrue(ApothicCheck.apothicPresent(true, id -> false));
    }

    @Test
    void trueWhenOriginalIsTrueAndApothicIsPresent() {
        assertTrue(ApothicCheck.apothicPresent(true, "apothic_attributes"::equals));
    }

    @Test
    void asksForExactlyApothicAttributes() {
        List<String> asked = new ArrayList<>();
        assertTrue(ApothicCheck.apothicPresent(false, id -> {
            asked.add(id);
            return "apothic_attributes".equals(id);
        }));
        assertEquals(List.of("apothic_attributes"), asked);
    }

    @Test
    void doesNotQueryWhenOriginalIsAlreadyTrue() {
        List<String> asked = new ArrayList<>();
        assertTrue(ApothicCheck.apothicPresent(true, id -> {
            asked.add(id);
            return false;
        }));
        assertEquals(List.of(), asked);
    }
}
