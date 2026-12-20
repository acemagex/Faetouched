package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.Claims;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.record.Rec;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

/** Stint 0.3.1's input rules (B-168): whose a refused touch is, the place each record claims, the kinds, the session's claims. */
class InputTest {

    private static final ResourceKey<net.minecraft.world.level.Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("minecraft:overworld"));
    private static final ResourceLocation BLOB = ResourceLocation.parse("heddle:block_blob");

    @Test
    void aRefusalIsTheStintsOnlyOnWhatItStartsFrom() {
        final Set<String> ore = Set.of("tin_ore", "deepslate_tin_ore");
        // a touched block of the kind: the refusal (too large, a neighbour unloaded) is shown and the press is the stint's
        assertTrue(Engine.refusalCounts(ore, Set.<String>of(), Optional.of("tin_ore"), Optional.<String>empty()));
        // another block (an ordinary one), or a block whose chunk is not loaded (no block read): the press goes on
        assertFalse(Engine.refusalCounts(ore, Set.<String>of(), Optional.of("dirt"), Optional.<String>empty()));
        assertFalse(Engine.refusalCounts(ore, Set.<String>of(), Optional.<String>empty(), Optional.<String>empty()));
        // an entity of the spec's types counts; another does not; an entity touch on a block spec does not
        assertTrue(Engine.refusalCounts(Set.<String>of(), Set.of("cow"), Optional.<String>empty(), Optional.of("cow")));
        assertFalse(Engine.refusalCounts(Set.<String>of(), Set.of("cow"), Optional.<String>empty(), Optional.of("pig")));
        assertFalse(Engine.refusalCounts(ore, Set.<String>of(), Optional.<String>empty(), Optional.of("cow")));
        // a spec naming neither set (another mod's kind that does not answer them) keeps 0.3.0's rule: its refusal counts
        assertTrue(Engine.refusalCounts(Set.<String>of(), Set.<String>of(), Optional.of("dirt"), Optional.<String>empty()));
    }

    @Test
    void eachLiveRecordClaimsItsPlace() {
        final BlockPos a = new BlockPos(10, 64, 10);
        final BlockPos b = a.east();
        final Rec vein = new Rec(new Target(TargetIdentity.of(BLOB, OVERWORLD, new TargetId.AtBlock(a)), List.of(a, b)), ResourceLocation.parse("mypack:vein"), 0);
        final Optional<ClaimPlace> veinPlace = Places.place(vein, 0);
        assertTrue(veinPlace.isPresent() && veinPlace.get() instanceof ClaimPlace.Blocks);
        assertTrue(veinPlace.get().contains(a) && veinPlace.get().contains(b));
        assertFalse(veinPlace.get().contains(b.east()), "only the members");

        final TargetId.Zone z = new TargetId.Zone(new BlockPos(0, 64, 0), new Vec3i(4, 1, 4));
        final Rec plot = new Rec(new Target(TargetIdentity.of(ResourceLocation.parse("heddle:zone"), OVERWORLD, z), List.of()), ResourceLocation.parse("mypack:plot"), 0);
        final Optional<ClaimPlace> plotPlace = Places.place(plot, 3);
        assertTrue(plotPlace.isPresent() && plotPlace.get() instanceof ClaimPlace.Box);
        assertEquals(BoundingBox.fromCorners(new BlockPos(0, 64, 0), new BlockPos(3, 67, 3)), ((ClaimPlace.Box) plotPlace.get()).box(), "the zone and the air its watch covers");

        final UUID cow = UUID.randomUUID();
        final Rec animal = new Rec(new Target(TargetIdentity.ofEntity(ResourceLocation.parse("heddle:entity"), cow), List.of()), ResourceLocation.parse("mypack:cow"), 0);
        assertEquals(Optional.of(new ClaimPlace.OfEntity(cow)), Places.place(animal, 0));

        // control: a released record (kept between stints, nobody's) claims nothing
        vein.released = true;
        assertTrue(Places.place(vein, 0).isEmpty());
    }

    @Test
    void theKindsAreTheUnionOfEveryTargetFilesBlocks() {
        assertEquals(Set.of("tin_ore", "deepslate_tin_ore", "moss"), Places.kindBlocks(List.of(Set.of("tin_ore", "deepslate_tin_ore"), Set.of(), Set.of("moss", "tin_ore"))));
        assertTrue(Places.kindBlocks(List.<Set<String>>of()).isEmpty(), "no target files: an empty claim, which clears it");
    }

    @Test
    void aTargetFileThatThrowsNamingItsBlocksIsLoggedAndSkipped() {
        // one file's claimBlocks() throws: it names no blocks, is reported once, and the other files are still claimed, so
        // the engine's start, a /reload and the test reload go on
        final List<String> failed = new java.util.ArrayList<>();
        final List<Set<String>> per = Places.blocksPerFile(List.of("tin", "broken", "moss"),
                f -> {
                    if (f.equals("broken")) throw new IllegalStateException("no tags bound");
                    return Set.of(f + "_block");
                },
                (f, ex) -> failed.add(f + ": " + ex.getMessage()));
        assertEquals(List.of("broken: no tags bound"), failed);
        assertEquals(Set.of("tin_block", "moss_block"), Places.kindBlocks(per));
        // control: with nothing throwing, nothing is reported and every file's blocks are read
        final List<String> none = new java.util.ArrayList<>();
        assertEquals(3, Places.blocksPerFile(List.of("a", "b", "c"), f -> Set.of(f), (f, ex) -> none.add(f)).size());
        assertTrue(none.isEmpty());
    }

    @Test
    void theSessionClaimsTheUseButton() {
        // a stint's session ends a spell's channel begun beneath it (activities.md, "The use button, held")
        assertEquals(Set.of(Claims.ATTACK, Claims.BEAT, Claims.USE), Sessions.rules().claims());
    }
}
