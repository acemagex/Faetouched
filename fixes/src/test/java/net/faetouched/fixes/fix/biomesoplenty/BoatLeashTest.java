package net.faetouched.fixes.fix.biomesoplenty;

import static net.faetouched.fixes.fix.biomesoplenty.ChestBoatContentsTest.ONLY_THE_WOOD;
import static net.faetouched.fixes.fix.biomesoplenty.ChestBoatContentsTest.addedTo;
import static net.faetouched.fixes.fix.biomesoplenty.ChestBoatContentsTest.calls;
import static net.faetouched.fixes.fix.biomesoplenty.ChestBoatContentsTest.method;
import static net.faetouched.fixes.fix.biomesoplenty.ChestBoatContentsTest.read;
import static net.faetouched.fixes.fix.biomesoplenty.ChestBoatContentsTest.targets;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Reads the real boats; the loss itself needs a game: the fault mod's {@code boat_leash} (fixes/docs/item-losses.md). */
class BoatLeashTest {

    private static final String VANILLA = "net/minecraft/world/entity/vehicle/Boat";
    private static final String MIXIN = "net/faetouched/fixes/mixin/biomesoplenty/BoatLeashMixin";

    /** When this fails, look whether Biomes O' Plenty saves the leash itself; then retire the fix. */
    @Test
    void theBoatAloneForgetsItsLeash() throws IOException {
        assertEquals(VANILLA, read("biomesoplenty/entity/BoatBOP").superName);
        for (Map.Entry<String, List<String>> only : ONLY_THE_WOOD.entrySet()) {
            assertEquals(only.getValue(), calls(method(read("biomesoplenty/entity/BoatBOP"), only.getKey())), only.getKey());
        }
    }

    @Test
    void theGamesOwnBoatMakesTheCallsTheFixAdds() throws IOException {
        assertTrue(calls(method(read(VANILLA), "addAdditionalSaveData")).contains("writeLeashData"));
        assertTrue(calls(method(read(VANILLA), "readAdditionalSaveData")).contains("readLeashData"));
        assertEquals("getLeashData,writeLeashData", addedTo(MIXIN, "addAdditionalSaveData"));
        assertEquals("readLeashData,setLeashData", addedTo(MIXIN, "readAdditionalSaveData"));
    }

    /** The boat with a chest extends the game's own, not the other boat, so each needs the calls. */
    @Test
    void theMixinIsForBothBoats() throws IOException {
        assertEquals(List.of("biomesoplenty.entity.BoatBOP", "biomesoplenty.entity.ChestBoatBOP"), targets(MIXIN));
    }
}
