package dev.acemagex.stint.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import dev.acemagex.stint.work.Workpiece.Next;
import org.junit.jupiter.api.Test;

/** What a right-click would do on a workpiece with no stint on it (0.22.0), as clients are told. */
class NextTest {

    @Test
    void aPieceIsStartedWholeAndGoneOnWithChipped() {
        assertEquals(Next.START, Next.of(true, false, true, () -> true));
        assertEquals(Next.GO_ON, Next.of(true, false, false, () -> true));
        assertEquals(Next.START, Next.of(false, false, true, () -> true), "one placed by code");
    }

    @Test
    void aSpentOneStartsNothing() {
        assertEquals(Next.NOTHING, Next.of(true, true, false, () -> fail("no file need be asked")));
        assertEquals(Next.NOTHING, Next.of(true, true, true, () -> true), "traced, say, and no cell gone");
        assertEquals(Next.NOTHING, Next.of(false, false, false, () -> true), "placed by code, nobody knows whether it was ruined");
    }

    @Test
    void norDoesOneThatNoFileTakes() {
        assertEquals(Next.NOTHING, Next.of(true, false, true, () -> false));
        assertEquals(Next.NOTHING, Next.of(true, false, false, () -> false));
    }

    @Test
    void anUnknownNumberIsNothing() {
        for (final Next n : Next.values()) assertEquals(n, Next.read(n.ordinal()));
        assertEquals(Next.NOTHING, Next.read(-1));
        assertEquals(Next.NOTHING, Next.read(3));
        assertEquals(Next.NOTHING, Next.read(0), "a server that says nothing of it");
    }
}
