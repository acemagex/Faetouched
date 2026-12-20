package dev.acemagex.heddle.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.ActivityAnchor;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The arbiter's distance to an anchor (Heddle 0.9.0, H1): to a block's centre as before, to an area's box (0 inside),
 * to a followed entity wherever it is in the player's level, and NaN when the entity is not there or the dimension
 * differs; the anchor's saved form with its entity and area.
 */
class AnchorDistanceTest {

    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final ResourceKey<Level> NETHER = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("the_nether"));
    private static final UUID LOG = UUID.fromString("00000000-0000-0000-0000-00000000abcd");

    @Test
    void aBlockAnchorAsBefore() {
        final ActivityAnchor a = new ActivityAnchor(OVERWORLD, new BlockPos(0, 0, 0));
        assertEquals(Math.sqrt(0.25 * 3), ActivitiesImpl.distance(Vec3.ZERO, OVERWORLD, a, u -> null), 1e-9);
        assertTrue(Double.isNaN(ActivitiesImpl.distance(Vec3.ZERO, NETHER, a, u -> null)), "another dimension");
    }

    @Test
    void anAreaIsZeroInsideAndMeasuredToItsBox() {
        // a vein 20 blocks long: working its far end keeps the session, unlike its lowest member
        final ActivityAnchor a = ActivityAnchor.around(OVERWORLD, BoundingBox.fromCorners(new BlockPos(0, 10, 0), new BlockPos(19, 12, 2)));
        assertEquals(0.0, ActivitiesImpl.distance(new Vec3(18.5, 11.5, 1.5), OVERWORLD, a, u -> null), "inside the box, at its far end");
        assertEquals(0.0, ActivitiesImpl.distance(new Vec3(20.0, 13.0, 3.0), OVERWORLD, a, u -> null), "on the outer corner of its last block");
        assertEquals(5.0, ActivitiesImpl.distance(new Vec3(25.0, 11.0, 1.0), OVERWORLD, a, u -> null), 1e-9, "5 past its east face");
        assertEquals(new BlockPos(10, 11, 1), a.pos(), "its position is the box's centre (BoundingBox.getCenter)");
        assertTrue(Double.isNaN(ActivitiesImpl.distance(Vec3.ZERO, NETHER, a, u -> null)));
    }

    @Test
    void aFollowedEntityIsMeasuredWhereverItIsInThePlayersLevel() {
        final ActivityAnchor a = new ActivityAnchor(OVERWORLD, BlockPos.ZERO, Optional.of(LOG), Optional.empty());
        assertEquals(3.0, ActivitiesImpl.distance(Vec3.ZERO, NETHER, a, u -> u.equals(LOG) ? new Vec3(0, 0, 3) : null), 1e-9,
                "the entity went to the nether with the player: measured there, not by the dimension it was anchored in");
        assertTrue(Double.isNaN(ActivitiesImpl.distance(Vec3.ZERO, OVERWORLD, a, u -> null)), "not in the player's level: as far as another dimension");
    }

    @Test
    void anAnchorIsAnEntityOrAnAreaNotBoth() {
        assertThrows(IllegalArgumentException.class, () -> new ActivityAnchor(OVERWORLD, BlockPos.ZERO, Optional.of(LOG), Optional.of(new BoundingBox(BlockPos.ZERO))));
    }

    @Test
    void theSavedFormKeepsTheEntityAndTheArea() {
        for (final ActivityAnchor a : new ActivityAnchor[] {
                new ActivityAnchor(OVERWORLD, new BlockPos(1, 2, 3)),
                new ActivityAnchor(NETHER, new BlockPos(4, 5, 6), Optional.of(LOG), Optional.empty()),
                ActivityAnchor.around(OVERWORLD, BoundingBox.fromCorners(new BlockPos(-5, 0, -5), new BlockPos(5, 3, 5))) }) {
            final var json = ActivityEntry.ANCHOR.encodeStart(JsonOps.INSTANCE, a).getOrThrow();
            assertEquals(a, ActivityEntry.ANCHOR.parse(JsonOps.INSTANCE, json).getOrThrow(), json.toString());
        }
    }
}
