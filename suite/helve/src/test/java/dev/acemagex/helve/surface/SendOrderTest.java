package dev.acemagex.helve.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.helve.surface.SendOrder.Spot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Where an arrow points first, and next. */
class SendOrderTest {

    private static Spot<String> spot(final String name, final boolean full, final boolean preferred, final double far) {
        return new Spot<>(name, full, preferred, far, BlockPos.ZERO, "a:b");
    }

    private static List<String> names(final List<Spot<String>> spots) {
        return SendOrder.sorted(spots).stream().map(Spot::value).toList();
    }

    @Test
    void emptyThenPreferredThenNearest() {
        assertEquals(List.of("mine", "near", "far", "full"), names(List.of(spot("full", true, true, 1), spot("far", false, false, 9), spot("near", false, false, 2), spot("mine", false, true, 16))));
    }

    @Test
    void anOwnersOrderIsKept() {
        assertEquals(List.of("north", "east", "south"), names(List.of(spot("north", false, false, 4), spot("east", false, false, 4), spot("south", false, false, 4))));
    }

    @Test
    void surfacesAtOneDistanceAlwaysComeInOneOrder() {
        final List<Spot<String>> two = new ArrayList<>(List.of(new Spot<>("east", false, false, 4, new BlockPos(2, 0, 0), "a:b"), new Spot<>("west", false, false, 4, new BlockPos(-2, 0, 0), "a:b")));
        final List<String> once = names(two);
        Collections.reverse(two);
        assertEquals(once, names(two));
    }

    private static Optional<String> choose(final List<Spot<String>> s, final String chosen, final boolean full, final boolean next) {
        return SendOrder.choose(SendOrder.sorted(s), x -> x.equals(chosen), full, next);
    }

    @Test
    void steppingGoesRound() {
        final List<Spot<String>> s = List.of(spot("a", false, false, 1), spot("b", false, false, 2), spot("c", true, false, 1));
        assertEquals(Optional.of("a"), choose(s, null, false, false));
        assertEquals(Optional.of("b"), choose(s, "a", false, true));
        assertEquals(Optional.of("c"), choose(s, "b", false, true));
        assertEquals(Optional.of("a"), choose(s, "c", true, true));
    }

    @Test
    void aFullPlaceIsOnlyEverSteppedTo() {
        final List<Spot<String>> s = List.of(spot("a", true, false, 1), spot("b", true, false, 2));
        assertEquals(Optional.empty(), choose(s, null, false, false));
        assertEquals(Optional.of("a"), choose(s, null, false, true));
        assertEquals(Optional.of("a"), choose(s, "a", true, false));
    }

    @Test
    void aChosenPlaceStaysChosenWhenAnotherFills() {
        assertEquals(Optional.of("b"), choose(List.of(spot("a", true, false, 1), spot("b", false, false, 2)), "b", false, false));
    }

    @Test
    void aChosenPlaceThatFillsIsLeft() {
        assertEquals(Optional.of("a"), choose(List.of(spot("a", false, false, 1), spot("b", true, false, 2)), "b", false, false));
        assertEquals(Optional.empty(), choose(List.of(spot("a", true, false, 1), spot("b", true, false, 2)), "b", false, false));
    }

    @Test
    void aChosenPlaceThatIsGoneIsForgotten() {
        assertEquals(Optional.of("a"), choose(List.of(spot("a", false, false, 1)), "b", true, false));
        assertEquals(Optional.empty(), choose(List.of(), "b", true, true));
    }
}
