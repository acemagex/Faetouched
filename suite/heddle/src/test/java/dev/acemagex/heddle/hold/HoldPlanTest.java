package dev.acemagex.heddle.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.HoldLimit;
import dev.acemagex.heddle.api.HoldState;
import dev.acemagex.heddle.api.HoldView;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

/** Which chunks a held place forces, and how the land that exists is told from new land (0.22.0). */
class HoldPlanTest {

    private static HoldView hold(final int chunkX, final int chunkZ, final int margin, final HoldState state) {
        return new HoldView(ResourceLocation.fromNamespaceAndPath("vats", "retting"),
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new BlockPos(chunkX * 16 + 15, 64, chunkZ * 16), margin,
                Optional.empty(), state, 0, state == HoldState.HELD ? HoldLimit.NONE : HoldLimit.SERVER, 0, 0);
    }

    private static LongSet square(final int cx, final int cz, final int around) {
        final LongSet out = new LongOpenHashSet();
        for (int x = cx - around; x <= cx + around; x++) for (int z = cz - around; z <= cz + around; z++) out.add(ChunkPos.asLong(x, z));
        return out;
    }

    @Test
    void aPlaceAndItsMarginAreForcedWhereTheLandExists() {
        assertEquals(square(-3, 5, 1), new LongOpenHashSet(HoldPlan.wanted(List.of(hold(-3, 5, 1, HoldState.HELD)), square(-3, 5, 3)::contains)));
        assertEquals(square(-3, 5, 0), new LongOpenHashSet(HoldPlan.wanted(List.of(hold(-3, 5, 0, HoldState.HELD)), square(-3, 5, 3)::contains)));
    }

    @Test
    void aMarginChunkIsLeftOutWhenForcingItWouldMakeNewLandTwoChunksOff() {
        final LongSet land = square(0, 0, 3);
        land.remove(ChunkPos.asLong(3, 3));
        final LongSet wanted = HoldPlan.wanted(List.of(hold(0, 0, 1, HoldState.HELD)), land::contains);
        assertFalse(wanted.contains(ChunkPos.asLong(1, 1)), "the missing corner is within its two rings");
        assertEquals(8, wanted.size(), "and within nobody else's");
    }

    @Test
    void thePlacesOwnChunkNeedsOnlyItself() {
        assertEquals(square(8, 8, 0), new LongOpenHashSet(HoldPlan.wanted(List.of(hold(8, 8, 2, HoldState.HELD)), square(8, 8, 0)::contains)));
        assertTrue(HoldPlan.wanted(List.of(hold(8, 8, 2, HoldState.HELD)), c -> false).isEmpty(), "a chunk that is gone is never made again");
    }

    @Test
    void aFrozenPlaceForcesNothingAndSharedChunksAreForcedOnce() {
        final LongSet wanted = HoldPlan.wanted(List.of(hold(0, 0, 1, HoldState.HELD), hold(50, 0, 1, HoldState.FROZEN), hold(1, 0, 1, HoldState.HELD)), c -> true);
        final LongSet both = square(0, 0, 1);
        both.addAll(square(1, 0, 1));
        assertEquals(both, new LongOpenHashSet(wanted));
        assertEquals(12, wanted.size());
        // the places themselves come first
        final var in = wanted.iterator();
        assertEquals(ChunkPos.asLong(0, 0), in.nextLong());
        assertEquals(ChunkPos.asLong(1, 0), in.nextLong());
    }

    // ---------- what exists ----------

    private final LongSet loaded = new LongOpenHashSet();
    private final List<Long> asked = new ArrayList<>();
    private final List<CompletableFuture<Boolean>> replies = new ArrayList<>();
    private final Explored explored = new Explored(loaded::contains, c -> {
        asked.add(c);
        final CompletableFuture<Boolean> f = new CompletableFuture<>();
        replies.add(f);
        return f;
    });

    @Test
    void aLoadedChunkExistsWithoutAskingTheSaveAndIsRemembered() {
        loaded.add(5L);
        assertTrue(explored.exists(5));
        loaded.clear();
        assertTrue(explored.exists(5));
        assertTrue(asked.isEmpty());
    }

    @Test
    void theSaveIsAskedOnceAndItsAnswerTaken() {
        assertFalse(explored.exists(7));
        assertFalse(explored.exists(7));
        assertFalse(explored.absent(7), "not known yet");
        assertTrue(explored.unsure());
        assertEquals(List.of(7L), asked);
        replies.get(0).complete(true);
        assertFalse(explored.exists(7), "answers are taken in the tick");
        assertTrue(explored.tick(1));
        assertTrue(explored.exists(7));
        assertFalse(explored.tick(2), "no more answers");
        assertFalse(explored.unsure());
        assertEquals(1, asked.size());
    }

    @Test
    void aMissingChunkIsLookedUpAgainLater() {
        explored.tick(10);
        explored.exists(7);
        replies.get(0).complete(false);
        explored.tick(11);
        assertTrue(explored.absent(7));
        explored.tick(11 + Explored.RECHECK - 1);
        assertFalse(explored.exists(7));
        assertEquals(1, asked.size());
        explored.tick(11 + Explored.RECHECK);
        assertFalse(explored.exists(7));
        assertEquals(2, asked.size());
        assertTrue(explored.absent(7), "still so while it is looked up again");
        replies.get(1).complete(true);
        explored.tick(12 + Explored.RECHECK);
        assertTrue(explored.exists(7));
        assertFalse(explored.absent(7));
    }

    @Test
    void aSaveThatCannotBeReadSaysNothing() {
        explored.exists(7);
        replies.get(0).completeExceptionally(new IOException("disk"));
        explored.tick(1);
        assertFalse(explored.exists(7));
        assertFalse(explored.absent(7), "a hold is not dropped for a failed read");
        explored.tick(1 + Explored.RECHECK);
        explored.exists(7);
        assertEquals(2, asked.size());
    }

    @Test
    void aChunkLoadedWhileTheSaveWasReadStaysKnown() {
        explored.exists(7);
        loaded.add(7L);
        assertTrue(explored.exists(7));
        loaded.clear();
        replies.get(0).complete(false);
        explored.tick(1);
        assertTrue(explored.exists(7));
        assertFalse(explored.absent(7));
        assertFalse(explored.unsure());
    }
}
