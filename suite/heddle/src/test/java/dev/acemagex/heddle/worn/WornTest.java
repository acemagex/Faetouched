package dev.acemagex.heddle.worn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.WornSlot;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

/** What an entity wears, without the game (0.11.0, suite/heddle/docs/zone-watches-and-input.md): which slots are worn, the hook file. */
class WornTest {

    @Test
    void armourIsWornAndTheHandsAreNot() {
        for (final EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.BODY}) {
            assertTrue(WornService.worn(s), s.getName());
        }
        assertFalse(WornService.worn(EquipmentSlot.MAINHAND));
        assertFalse(WornService.worn(EquipmentSlot.OFFHAND));
    }

    @Test
    void aSlotKeepsItsIndexAtZeroOrMore() {
        assertEquals("ring", new WornSlot(WornSlot.CURIOS, "ring", 1).id());
        assertThrows(IllegalArgumentException.class, () -> new WornSlot(WornSlot.ARMOR, "head", -1));
    }

    @Test
    void withCuriosAbsentOnlyArmourIsWorn() {
        // (the hooks file's contents are check's to enforce, never a test's: the mutants rewrite it, suite/README.md)
        assertFalse(WornService.load(mod -> false).curios(), "no Curios: no hook loaded");
    }
}
