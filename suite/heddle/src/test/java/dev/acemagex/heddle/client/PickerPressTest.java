package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.client.Picker.Press;
import org.junit.jupiter.api.Test;

/** Which of a key's events is a press and which a repeat. The picker sees a key come up only at a client tick, so two quick clicks can fall between two of them. */
class PickerPressTest {

    @Test
    void aSecondClickBetweenTwoTicksIsAPress() {
        assertEquals(Press.NEW, Picker.press(true, true));
    }

    @Test
    void aHeldKeysRepeatsAreTheVolumesAndTheRestTheGames() {
        assertEquals(Press.NEW, Picker.press(true, false));
        assertEquals(Press.REPEAT, Picker.press(false, true));
        assertEquals(Press.OTHER, Picker.press(false, false), "held since before it came over a volume");
    }
}
