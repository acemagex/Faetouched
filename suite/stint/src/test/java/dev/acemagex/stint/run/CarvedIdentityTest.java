package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.record.Rec;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/**
 * 0.7.0 (the reviews of d6b3cd41 and 07c7ea15): a blob whose identity block its carve step took away keeps the place as
 * its first member (Heddle's rule) and nothing counts it: its live members leave it out, and the input claim covers only
 * them; a record whose identity was never carved is untouched.
 */
class CarvedIdentityTest {

    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));

    private static Rec rec(final BlockPos a, final BlockPos b) {
        final Target t = new Target(TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), OVERWORLD, new TargetId.AtBlock(a)), List.of(a, b));
        return new Rec(t, ResourceLocation.parse("mypack:blob"), 0L);
    }

    @Test
    void aCarvedIdentityIsNoLiveMemberAndIsNeverClaimed() {
        final BlockPos a = new BlockPos(0, 64, 0);
        final BlockPos b = new BlockPos(1, 64, 0);
        final Rec r = rec(a, b);
        assertEquals(List.of(a, b), r.liveMembers(), "nothing carved: every member is live");
        assertEquals(Optional.of(new ClaimPlace.Blocks(Set.of(a, b))), Places.place(r, 0));
        r.carvedIdentity = true;
        assertEquals(List.of(a, b), r.target.members(), "the identity stays the first member");
        assertEquals(List.of(b), r.liveMembers(), "the carved identity is no live member");
        assertEquals(Optional.of(new ClaimPlace.Blocks(Set.of(b))), Places.place(r, 0), "the claim leaves the carved place out");
        assertTrue(r.save(net.minecraft.nbt.NbtOps.INSTANCE).getBoolean("carved_identity"), "saved with the record");
    }

    @Test
    void theHarvestIsGivenTheLiveMembersOnlyOrNothing() {
        final BlockPos a = new BlockPos(0, 64, 0);
        final BlockPos b = new BlockPos(1, 64, 0);
        final Rec r = rec(a, b);
        assertTrue(Engine.harvestTarget(r) == r.target, "nothing carved: the target itself");
        r.carvedIdentity = true;
        final Target live = Engine.harvestTarget(r);
        assertEquals(List.of(b), live.members(), "the carved identity's place is not harvested");
        assertEquals(new TargetId.AtBlock(b), live.identity().id(), "its first live member is its identity (Heddle's rule)");
        final Target t = new Target(TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), OVERWORLD, new TargetId.AtBlock(a)), List.of(a));
        final Rec alone = new Rec(t, ResourceLocation.parse("mypack:blob"), 0L);
        alone.carvedIdentity = true;
        assertEquals(null, Engine.harvestTarget(alone), "no live member left: nothing is harvested");
    }
}
