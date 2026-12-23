package dev.acemagex.effluvia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.acemagex.effluvia.api.CloudLook;
import dev.acemagex.effluvia.engine.CellAccess;
import org.junit.jupiter.api.Test;

class CellAccessTest {

    @Test
    void aGasCellIsItsIndexTimesSixteenPlusItsLayers() {
        assertEquals(16 * 16 + 8, CellAccess.gas(16, 8));
        for (int gas = 0; gas < 40; gas++) {
            for (int layers = 1; layers <= 8; layers++) {
                final int cell = CellAccess.gas(gas, layers);
                assertEquals(gas, CellAccess.gasOf(cell));
                assertEquals(layers, CellAccess.layersOf(cell));
            }
        }
        assertEquals(-1, CellAccess.gasOf(CellAccess.PERMEABLE));
        assertEquals(0, CellAccess.layersOf(CellAccess.BLOCKED));
    }

    @Test
    void refusesACellThatCannotBe() {
        assertThrows(IllegalArgumentException.class, () -> CellAccess.gas(0, 0));
        assertThrows(IllegalArgumentException.class, () -> CellAccess.gas(0, 9));
        assertThrows(IllegalArgumentException.class, () -> CellAccess.gas(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> new CloudLook(true, 0, 16));
        assertThrows(IllegalArgumentException.class, () -> new CloudLook(true, 0x1000000, 0));
    }
}
