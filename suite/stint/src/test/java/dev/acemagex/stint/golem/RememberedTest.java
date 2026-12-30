package dev.acemagex.stint.golem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class RememberedTest {

    private static Craft craft(final int n) {
        return new Craft(new UUID(0, n), ResourceLocation.fromNamespaceAndPath("pack", "piece"), "maker", 20, 1, List.of());
    }

    private static Remembered of(final int pieces) {
        Remembered r = Remembered.NONE;
        for (int i = 1; i <= pieces; i++) r = r.with(craft(i));
        return r;
    }

    @Test
    void theLastTenTheNewestFirstAndChosen() {
        final Remembered r = of(12);
        assertEquals(List.of(12, 11, 10, 9, 8, 7, 6, 5, 4, 3), r.pieces().stream().map(p -> (int) p.craft().id().getLeastSignificantBits()).toList());
        assertEquals(Optional.of(craft(12)), r.choice());
    }

    @Test
    void turningGoesRoundBothWays() {
        assertEquals(Optional.of(craft(2)), of(3).turned(1).choice());
        assertEquals(Optional.of(craft(1)), of(3).turned(-1).choice());
        assertEquals(Optional.of(craft(3)), of(3).turned(3).choice());
        assertEquals(Optional.empty(), Remembered.NONE.turned(1).choice());
    }

    /** Only the file of a piece that falls out and that no recording names may go. */
    @Test
    void whatWasRecordedIsNeverLost() {
        assertEquals(Optional.empty(), of(9).lost());
        assertEquals(Optional.of(craft(1)), of(10).lost());
        final Remembered kept = of(10).turned(-1).keeping();
        assertEquals(Optional.of(craft(1)), kept.choice());
        assertEquals(Optional.empty(), kept.lost());
        assertTrue(kept.with(craft(11)).pieces().stream().noneMatch(Remembered.Piece::kept));
        assertEquals(Optional.of(craft(2)), kept.with(craft(11)).lost());
    }
}
