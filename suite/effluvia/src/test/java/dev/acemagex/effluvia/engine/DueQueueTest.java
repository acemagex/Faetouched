package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The queue by chunk: what no recorded trace does, since in those every chunk ticks. */
class DueQueueTest {

    private static final long A = Pos.of(1, 0, 1);
    private static final long B = Pos.of(2, 0, 1);
    private static final long FAR = Pos.of(100, 0, 1);

    private final DueQueue queue = new DueQueue();

    private List<Long> takeAll(final long now) {
        final List<Long> taken = new ArrayList<>();
        while (queue.hasDue(now)) {
            taken.add(queue.take());
        }
        return taken;
    }

    @Test
    void aChunkSetAsideWaitsAndTheOthersGoOn() {
        queue.add(A, 5);
        queue.add(FAR, 6);
        queue.setAside(Pos.chunk(A));
        queue.add(B, 5);
        assertEquals(List.of(FAR), takeAll(100));
        assertEquals(2, queue.size());
        assertEquals(5, queue.due(A, -1));
        queue.bringBack(Pos.chunk(A), 100);
        assertEquals(Set.of(A, B), new HashSet<>(takeAll(100)));
        assertEquals(0, queue.size());
    }

    /** A cell in the line twice after its chunk came back would be updated twice. */
    @Test
    void aCellBroughtBackIsTakenOnce() {
        queue.add(A, 5);
        queue.setAside(Pos.chunk(A));
        queue.bringBack(Pos.chunk(A), 1);
        assertEquals(List.of(A), takeAll(5));
        assertFalse(queue.hasDue(Long.MAX_VALUE));
    }

    /** Or a chunk long away would go before all else in its world. */
    @Test
    void anOverdueCellBroughtBackGoesBehindWhatIsDueNow() {
        queue.restore(A, 3);
        queue.add(FAR, 50);
        queue.bringBack(Pos.chunk(A), 50);
        assertEquals(50, queue.due(A, -1));
        assertEquals(List.of(FAR, A), takeAll(50));
    }

    /** A world whose clock was set back would else never look at the cell again. */
    @Test
    void aCellDueInAnotherAgeIsBroughtNear() {
        queue.restore(A, 1L << 40);
        queue.restore(B, 700);
        queue.bringBack(Pos.chunk(A), 100);
        assertEquals(100 + DueQueue.MOST_AHEAD, queue.due(A, -1));
        assertEquals(700, queue.due(B, -1));
    }

    @Test
    void aRestoredCellWaitsForItsChunkAndIsNoChange() {
        queue.restore(A, 3);
        assertFalse(queue.hasDue(100));
        assertTrue(queue.changed().isEmpty());
        queue.add(B, 4);
        assertEquals(Set.of(Pos.chunk(A)), queue.changed());
        assertFalse(queue.hasDue(100));
    }

    @Test
    void takingACellChangesItsChunk() {
        queue.add(A, 3);
        queue.changed().clear();
        queue.add(A, 9);
        assertTrue(queue.changed().isEmpty(), "waking a cell that waits changes nothing");
        takeAll(3);
        assertEquals(Set.of(Pos.chunk(A)), queue.changed());
        assertTrue(queue.cells(Pos.chunk(A)).isEmpty());
        assertTrue(queue.chunks().isEmpty());
    }

    @Test
    void aForgottenChunkLeavesNothing() {
        queue.add(A, 3);
        queue.add(B, 4);
        queue.add(FAR, 5);
        queue.setAside(Pos.chunk(A));
        queue.forget(Pos.chunk(A));
        assertEquals(1, queue.size());
        assertEquals(Set.of(Pos.chunk(FAR)), queue.changed());
        assertFalse(queue.isAside(Pos.chunk(A)));
        queue.add(A, 9);
        assertEquals(List.of(FAR, A), takeAll(9));
    }

    /** Anything in any order, against the plainest queue there is. */
    @Test
    void agreesWithAPlainListInAnyOrder() {
        for (int seed = 0; seed < 200; seed++) {
            final Random random = new Random(seed);
            final DueQueue tried = new DueQueue();
            final List<long[]> plain = new ArrayList<>();
            final Set<Long> away = new HashSet<>();
            long now = 0;
            for (int i = 0; i < 400; i++) {
                final long pos = Pos.of(random.nextInt(4) * 16, 0, random.nextInt(3));
                final long chunk = Pos.chunk(pos);
                switch (random.nextInt(5)) {
                    case 0, 1 -> {
                        final long due = now + random.nextInt(6);
                        tried.add(pos, due);
                        if (plain.stream().noneMatch(c -> c[0] == pos)) {
                            plain.add(new long[] {pos, due});
                        }
                    }
                    case 2 -> {
                        if (away.add(chunk)) {
                            tried.setAside(chunk);
                        } else {
                            away.remove(chunk);
                            tried.bringBack(chunk, now);
                            for (final long[] c : plain) {
                                c[1] = Pos.chunk(c[0]) == chunk ? Math.max(c[1], now) : c[1];
                            }
                        }
                    }
                    case 3 -> {
                        if (random.nextInt(4) == 0) {
                            tried.forget(chunk);
                            away.remove(chunk);
                            plain.removeIf(c -> Pos.chunk(c[0]) == chunk);
                        }
                    }
                    default -> now++;
                }
                final long at = now;
                final Set<Long> due = new HashSet<>();
                plain.stream().filter(c -> c[1] <= at && !away.contains(Pos.chunk(c[0]))).forEach(c -> due.add(c[0]));
                if (random.nextInt(3) == 0) {
                    final List<Long> taken = new ArrayList<>();
                    long before = Long.MIN_VALUE;
                    while (tried.hasDue(now)) {
                        final long next = tried.take();
                        final long[] cell = plain.stream().filter(c -> c[0] == next).findFirst().orElseThrow();
                        assertTrue(cell[1] >= before, "taken out of turn, seed " + seed);
                        before = cell[1];
                        taken.add(next);
                    }
                    assertEquals(due, new HashSet<>(taken), "seed " + seed + ", step " + i);
                    assertEquals(due.size(), taken.size(), "a cell taken twice, seed " + seed);
                    plain.removeIf(c -> due.contains(c[0]));
                } else {
                    assertEquals(!due.isEmpty(), tried.hasDue(now), "seed " + seed + ", step " + i);
                }
                assertEquals(plain.size(), tried.size(), "seed " + seed + ", step " + i);
            }
        }
    }
}
