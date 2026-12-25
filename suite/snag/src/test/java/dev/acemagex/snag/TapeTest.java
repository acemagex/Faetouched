package dev.acemagex.snag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.snag.judge.Split;
import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Pace;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TapeTest {

    private static final long MS = 1_000_000L;

    @TempDir
    Path folder;

    @Test
    void everyFigureStandsUnderItsName() throws IOException {
        final Path file = folder.resolve("snag").resolve("a.tsv");
        try (Tape tape = new Tape(file)) {
            tape.remark("settings: none");
            tape.second(1_000, new Pace.Second(0, 1_000 * MS, 250, 4 * MS, 20 * MS, 1, new int[] {1, 2, 3}, 800 * MS, 2 * MS, 1, new long[] {100 * MS, 200 * MS, 700 * MS}, new Around(false, "the nether", true, 5, 6, 0.5)), 900L << 20, 2_000L << 20);
            tape.late(1_100, new Beat.Late(Beat.Kind.PICTURE, 0, 20 * MS, 4 * MS, 19 * MS, true, 0, 0, 0, Beat.Extra.NONE, Around.NOTHING), 9,
                    new Split(16 * MS, List.of(new Split.Piece(Why.WORKING, true, "create", "x", "A.b", 10 * MS), new Split.Piece(Why.UNKNOWN, false, null, null, null, 6 * MS))));
        }
        final List<String> lines = Files.readAllLines(file);
        assertEquals("# settings: none", lines.get(2));
        final String[] second = lines.get(3).split("\t");
        assertEquals(Tape.SECOND.split("\t").length, second.length);
        assertEquals("250", second[3]);
        assertEquals("2000", second[second.length - 1]);
        assertEquals("900", second[second.length - 2]);
        assertEquals("menu arrived", second[second.length - 3]);
        final String[] late = lines.get(4).split("\t");
        assertEquals(Tape.LATE.split("\t").length, late.length);
        assertEquals("WORKING", late[13]);
        assertEquals("WORKING/create/A.b=10000;UNKNOWN/?/=6000", late[14]);
    }

    @Test
    void itDoesNotGrowForEver() throws IOException {
        final Path file = folder.resolve("b.tsv");
        final String long_ = "x".repeat(1_000_000);
        try (Tape tape = new Tape(file)) {
            for (int i = 0; i < 70; i++) tape.remark(long_);
        }
        assertTrue(Files.size(file) < 62_000_000L, Files.size(file) + " bytes");
        try (var lines = Files.lines(file)) {
            assertEquals(1, lines.filter(l -> l.startsWith("# full")).count());
        }
    }
}
