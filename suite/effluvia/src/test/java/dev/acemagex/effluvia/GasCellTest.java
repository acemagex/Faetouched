package dev.acemagex.effluvia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.acemagex.effluvia.api.GasCell;
import dev.acemagex.effluvia.engine.CellAccess;
import org.junit.jupiter.api.Test;

class GasCellTest {

    @Test
    void aFullCellIsTheEngines() {
        assertEquals(CellAccess.MAX_LAYERS, GasCell.FULL);
        assertEquals(GasCell.FULL, GasCell.of("a:steam", 8).layers());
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
