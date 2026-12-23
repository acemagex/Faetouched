package net.faetouched.fixes.fix.immersiveportals;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class FarLandTest {

    private static final int VIEW = 10;

    /** Whatever Unium may send is kept: taking it back would send it again, over and over. */
    @Test
    void nothingInViewIsTakenBack() {
        for (int x = -40; x <= 40; x++) {
            for (int z = -40; z <= 40; z++) {
                if (ChunkTrackingView.isInViewDistance(100, -200, VIEW, 100 + x, -200 + z)) {
                    assertFalse(FarLand.leftBehind(ChunkPos.asLong(100 + x, -200 + z), 100, -200, VIEW), x + " " + z);
                }
            }
        }
    }

    /** A player hovering at a chunk border must not make the edge of the far land come and go. */
    @Test
    void oneStepBackKeepsTheEdge() {
        final long edge = ChunkPos.asLong(VIEW, 0);
        assertFalse(FarLand.leftBehind(edge, 0, 0, VIEW));
        assertFalse(FarLand.leftBehind(edge, -1, 0, VIEW));
    }

    @Test
    void landFarBehindIsTakenBack() {
        final long behind = ChunkPos.asLong(-3, 5);
        assertTrue(FarLand.leftBehind(behind, VIEW + 10, 5, VIEW));
        assertTrue(FarLand.leftBehind(behind, -3, 5 + VIEW + 10, VIEW));
    }

    @Test
    void onlyThePlayersWorldCounts() {
        assertTrue(FarLand.concerns(null, "overworld"), "an ordinary packet is for the player's world");
        assertTrue(FarLand.concerns(new String("overworld"), "overworld"));
        assertFalse(FarLand.concerns("the_nether", "overworld"), "a chunk seen through a portal");
        // ids past Java's cache of small numbers must compare by value
        assertTrue(FarLand.concerns(Integer.valueOf(4000), Integer.valueOf(4000)));
    }
}
