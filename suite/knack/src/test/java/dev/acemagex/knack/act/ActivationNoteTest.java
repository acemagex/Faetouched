package dev.acemagex.knack.act;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The note Knack's client attaches to Heddle's unused right-click. Since Knack 0.3.0 (on Heddle 0.9.0) a note is one
 * long: the slot's hash in the high half and the knack's in the low half. Before 0.2.1 it was two strings in a tag,
 * over Heddle's old size limit and left out of every report (B-129); with a long there is no size to hold it to, so
 * what is held here is that the server's check is exact and that both halves count.
 */
class ActivationNoteTest {

    /** The longest slot ID a tool type file may give (ToolTypeReader: 1 to 32 of a-z, 0-9 and _). */
    private static final String LONGEST_SLOT = "s".repeat(32);
    /** A knack ID as long as the game's strings on the wire allow (FriendlyByteBuf's default limit, 32767). */
    private static final ResourceLocation LONGEST_KNACK = ResourceLocation.fromNamespaceAndPath("n".repeat(100), "p".repeat(32767 - 101));

    @Test
    void theNoteIsTheTwoHashesInItsTwoHalves() {
        final ResourceLocation surge = ResourceLocation.parse("faetouched:surge");
        final long note = Activation.noteFor("active", surge);
        assertEquals("active".hashCode(), (int) (note >>> 32), "the slot's hash in the high half");
        assertEquals("faetouched:surge".hashCode(), (int) note, "the knack's hash in the low half");
    }

    @Test
    void aNegativeKnackHashLeavesTheSlotsHalfAlone() {
        // find a knack id whose hash is negative, so the low half's sign bit is set
        ResourceLocation knack = null;
        for (int i = 0; i < 1000 && knack == null; i++) {
            final ResourceLocation r = ResourceLocation.fromNamespaceAndPath("test", "k" + i);
            if (r.toString().hashCode() < 0) knack = r;
        }
        assertTrue(knack != null, "a knack id with a negative hash exists among test:k0 to test:k999");
        final long note = Activation.noteFor("active", knack);
        assertEquals("active".hashCode(), (int) (note >>> 32), "the slot's half is not changed by the knack's sign bit");
        assertEquals(knack.toString().hashCode(), (int) note);
    }

    @Test
    void theServerChecksTheClientAgreed() {
        final ResourceLocation surge = ResourceLocation.parse("faetouched:surge");
        final long note = Activation.noteFor("active", surge);
        assertTrue(Activation.agrees(note, "active", surge), "the same slot and knack");
        assertTrue(Activation.agrees(Activation.noteFor(LONGEST_SLOT, LONGEST_KNACK), LONGEST_SLOT, LONGEST_KNACK), "the longest IDs");
        assertFalse(Activation.agrees(note, "active", ResourceLocation.parse("faetouched:a_mode")), "another knack (the stack changed, a reload)");
        assertFalse(Activation.agrees(note, "other", surge), "another slot");
        assertFalse(Activation.agrees(0L, "active", surge), "a note of nothing");
        assertFalse(Activation.agrees(note ^ 1L, "active", surge), "one bit off in the knack's half");
        assertFalse(Activation.agrees(note ^ (1L << 40), "active", surge), "one bit off in the slot's half");
    }

    @Test
    void thePacksKnacksGiveDifferentNotes() {
        final long momentum = Activation.noteFor("active", ResourceLocation.parse("faetouched:momentum"));
        final long surge = Activation.noteFor("active", ResourceLocation.parse("faetouched:surge"));
        final long aMode = Activation.noteFor("active", ResourceLocation.parse("faetouched:a_mode"));
        assertNotEquals(momentum, surge);
        assertNotEquals(surge, aMode);
        assertNotEquals(momentum, aMode);
    }
}
