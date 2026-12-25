package dev.acemagex.effluvia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.acemagex.effluvia.api.GasCell;
import dev.acemagex.effluvia.engine.CellAccess;
import org.junit.jupiter.api.Test;

class GasCellTest {

    @Test
    void roomIsInAirAndInACellOfTheSameGas() {
        assertEquals(8, GasCell.OPEN.roomFor("a:steam"));
        assertEquals(3, GasCell.of("a:steam", 5).roomFor("a:steam"));
        assertEquals(0, GasCell.of("a:steam", 5).roomFor("a:smoke"));
        assertEquals(0, GasCell.THROUGH.roomFor("a:steam"));
        assertEquals(0, GasCell.BLOCKED.roomFor("a:steam"));
        assertEquals(CellAccess.MAX_LAYERS, GasCell.FULL);
    }

    @Test
    void onlyACellOfGasHasGas() {
        assertThrows(IllegalArgumentException.class, () -> GasCell.of("a:steam", 0));
        assertThrows(IllegalArgumentException.class, () -> GasCell.of("a:steam", 9));
        assertThrows(IllegalArgumentException.class, () -> GasCell.of(null, 1));
        assertThrows(IllegalArgumentException.class, () -> new GasCell(GasCell.Kind.OPEN, null, 1));
        assertThrows(IllegalArgumentException.class, () -> new GasCell(GasCell.Kind.THROUGH, "a:steam", 0));
    }
}
