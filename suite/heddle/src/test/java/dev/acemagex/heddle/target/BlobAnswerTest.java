package dev.acemagex.heddle.target;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.acemagex.heddle.api.BlobFill;
import dev.acemagex.heddle.api.TargetFound;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** What a blob target answers for each fill result (0.11.1, B-168): the touched block unloaded is no known member. */
class BlobAnswerTest {

    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("heddle", "block_blob");
    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final BlockPos TOUCHED = new BlockPos(64, 150, 0);

    private static TargetFound answer(final BlobFill.Result r) {
        return Kinds.Blob.answer(KIND, OVERWORLD, TOUCHED, r);
    }

    @Test
    void theTouchedBlockUnloadedIsNotThis() {
        // K3's press (B-167): a block in a chunk the server had not loaded; its state cannot be read, so it is no known member
        assertInstanceOf(TargetFound.NotThis.class, answer(new BlobFill.Result.Unloaded(TOUCHED)));
    }

    @Test
    void anUnloadedNeighbourOfAMemberStillRefuses() {
        // the touched block is a member (the fill went past it), so the press is the stint's: move closer
        assertInstanceOf(TargetFound.Refused.class, answer(new BlobFill.Result.Unloaded(TOUCHED.east())));
    }

    @Test
    void theOtherAnswersAreAsBefore() {
        assertInstanceOf(TargetFound.NotThis.class, answer(new BlobFill.Result.NotAMember()));
        assertInstanceOf(TargetFound.Refused.class, answer(new BlobFill.Result.TooLarge(64)));
        assertInstanceOf(TargetFound.Found.class, answer(new BlobFill.Result.Complete(List.of(TOUCHED))));
    }
}
