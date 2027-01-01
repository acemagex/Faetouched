package dev.acemagex.stint.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.client.WorkWords.Hand;
import dev.acemagex.stint.client.WorkWords.Say;
import dev.acemagex.stint.client.WorkWords.Work;
import dev.acemagex.stint.data.HandRule;
import dev.acemagex.stint.work.Workpiece.Next;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** Which words stand beside a piece of work (0.22.0), from what a client is sent of it. */
class WorkWordsTest {

    private static final UUID ME = new UUID(1, 1);
    private static final UUID YOU = new UUID(2, 2);
    private static final ClientStep CARVING = step("stint:carve", StepState.PENDING, true);

    private static ClientStep step(final String type, final StepState state, final boolean begun) {
        return new ClientStep("a", ResourceLocation.parse(type), state, OptionalDouble.empty(), OptionalLong.empty(), begun ? Optional.of(new CompoundTag()) : Optional.empty());
    }

    private static Optional<ClientRecord> record(final boolean released, final List<ClientStep> steps, final UUID... holders) {
        final TargetIdentity id = new TargetIdentity(ResourceLocation.parse("heddle:block_blob"), Optional.of(Level.OVERWORLD), new TargetId.AtBlock(BlockPos.ZERO));
        return Optional.of(new ClientRecord(id, ResourceLocation.parse("mypack:t"), released, Optional.empty(), steps, Map.of(), List.of(), Set.of(holders)));
    }

    private static Say said(final boolean piece, final Optional<ClientRecord> record, final boolean sizeKnown) {
        return said(piece ? Optional.of(Next.START) : Optional.empty(), record, sizeKnown);
    }

    private static Say said(final Optional<Next> next, final Optional<ClientRecord> record, final boolean sizeKnown) {
        return WorkWords.of(Work.of(next, record, ME), sizeKnown, false, Hand.UNASKED, true);
    }

    @Test
    void aPieceNobodyHasBegunSaysHowToStart() {
        assertEquals(Say.START, said(true, Optional.empty(), false));
        assertEquals(Say.START, said(true, record(true, List.of()), true), "a stint that was reset is not under way");
        assertEquals(Say.NOTHING, said(false, Optional.empty(), false), "a client cannot tell which blocks of the world a target file is for");
    }

    @Test
    void withNoStintOnItAPieceSaysWhatTheServerTold() {
        assertEquals(Say.GO_ON, said(Optional.of(Next.GO_ON), Optional.empty(), true), "one put down half worked");
        assertEquals(Say.NOTHING, said(Optional.of(Next.NOTHING), Optional.empty(), false), "a ruined one, or one that no target file takes");
        assertEquals(Say.GO_ON, said(Optional.of(Next.NOTHING), record(false, List.of(CARVING)), true), "a stint on it is under way, whatever was told before");
    }

    @Test
    void whereTheClickLiftsThePieceOffOnlyTheChipIsSpokenOf() {
        final Optional<Next> start = Optional.of(Next.START);
        assertEquals(Say.NOTHING, WorkWords.of(Work.of(start, Optional.empty(), ME), false, true, Hand.UNASKED, true));
        assertEquals(Say.NOTHING, WorkWords.of(Work.of(start, record(false, List.of(CARVING)), ME), false, true, Hand.UNASKED, true));
        assertEquals(Say.SIZE, WorkWords.of(Work.of(start, record(false, List.of(CARVING), ME), ME), false, true, Hand.UNASKED, true), "a carver with an empty hand sneaks to scroll");
    }

    @Test
    void onePutAsideSaysHowToGoOn() {
        assertEquals(Say.GO_ON, said(true, record(false, List.of(CARVING)), true));
        assertEquals(Say.GO_ON, said(false, record(false, List.of(CARVING)), true), "a carving of blocks too, once it has begun");
        assertEquals(Say.GO_ON, said(true, record(false, List.of(step("stint:trace", StepState.PENDING, true))), true), "a piece with another step open");
        assertEquals(Say.NOTHING, said(false, record(false, List.of(step("stint:trace", StepState.PENDING, true))), true), "a vein says nothing of its own");
    }

    @Test
    void theCarverIsToldOfTheChipUntilTheyHaveChangedIt() {
        assertEquals(Say.SIZE, said(true, record(false, List.of(CARVING), ME), false));
        assertEquals(Say.SIZE, said(false, record(false, List.of(CARVING), ME), false));
        assertEquals(Say.NOTHING, said(true, record(false, List.of(CARVING), ME), true));
    }

    @Test
    void theChipIsNamedWhileThereIsAnyToTake() {
        assertEquals(Say.NOTHING, said(true, record(false, List.of(step("stint:carve", StepState.PASSED, true)), ME), false), "the carving is done");
        assertEquals(Say.NOTHING, said(true, record(false, List.of(step("stint:trace", StepState.PENDING, true)), ME), false), "a line has no chips");
    }

    @Test
    void aCarvingThatHasYetToBeginIsBegunByOneMoreClick() {
        final ClientStep traced = step("stint:trace", StepState.PASSED, true);
        final ClientStep next = step("stint:carve", StepState.PENDING, false);
        assertEquals(Say.GO_ON, said(true, record(false, List.of(traced, next), ME), true), "its holder had no knife in hand");
        assertEquals(Say.GO_ON, said(false, record(false, List.of(traced, next)), true));
        assertEquals(Say.NOTHING, said(true, record(false, List.of(traced, next), YOU), true));
        assertEquals(Say.NOTHING, said(true, record(false, List.of(step("stint:trace", StepState.PENDING, true), next), ME), true), "the line comes first");
    }

    @Test
    void whatSomebodyElseWorksSaysNothing() {
        assertEquals(Say.NOTHING, said(true, record(false, List.of(CARVING), YOU), false));
        assertEquals(Say.SIZE, said(true, record(false, List.of(CARVING), YOU, ME), false), "worked together, it is one's own work too");
    }

    private static Say without(final Optional<Next> next, final Optional<ClientRecord> record, final boolean lifting) {
        return WorkWords.of(Work.of(next, record, ME), false, lifting, Hand.LACKS, true);
    }

    private static Say passing(final Optional<Next> next, final Optional<ClientRecord> record, final Hand hand) {
        return WorkWords.of(Work.of(next, record, ME), false, false, hand, false);
    }

    @Test
    void whoOnlyLooksPastReadsNothing() {
        final Optional<Next> start = Optional.of(Next.START);
        for (final Hand hand : List.of(Hand.UNASKED, Hand.LACKS)) {
            assertEquals(Say.NOTHING, passing(start, Optional.empty(), hand), "a whole piece");
            assertEquals(Say.NOTHING, passing(Optional.of(Next.GO_ON), Optional.empty(), hand), "one put down half worked");
            assertEquals(Say.NOTHING, passing(start, record(false, List.of(CARVING)), hand), "one whose stint nobody is at");
        }
    }

    @Test
    void theToolThatFitsBringsUpTheRightClick() {
        assertEquals(Say.START, passing(Optional.of(Next.START), Optional.empty(), Hand.FITS));
        assertEquals(Say.GO_ON, passing(Optional.of(Next.GO_ON), Optional.empty(), Hand.FITS));
        assertEquals(Say.GO_ON, passing(Optional.empty(), record(false, List.of(CARVING)), Hand.FITS), "blocks put aside");
        assertEquals(Say.NOTHING, passing(Optional.of(Next.START), record(false, List.of(CARVING), YOU), Hand.FITS), "somebody else's work");
    }

    @Test
    void onesOwnWorkIsSilentAtAGlanceToo() {
        final Optional<Next> start = Optional.of(Next.START);
        assertEquals(Say.NOTHING, passing(start, record(false, List.of(CARVING), ME), Hand.FITS), "how to change the chip");
        assertEquals(Say.NOTHING, passing(start, record(false, List.of(CARVING), ME), Hand.LACKS), "the tool it wants");
        assertEquals(Say.GO_ON, passing(start, record(false, List.of(waiting("[a saw]")), ME), Hand.FITS), "a right-click begins it, and the tool fits");
    }

    @Test
    void withoutItsToolThatIsWhatTheWorkSays() {
        final Optional<Next> start = Optional.of(Next.START);
        final ClientStep waits = waiting("[a saw]");
        assertEquals(Say.TOOL, without(start, Optional.empty(), false), "ahead of how to start");
        assertEquals(Say.TOOL, without(start, record(false, List.of(CARVING), ME), false), "ahead of the chip");
        assertEquals(Say.TOOL, without(Optional.empty(), record(false, List.of(CARVING)), false), "blocks put aside");
        assertEquals(Say.TOOL, without(start, record(false, List.of(waits), ME), false), "a carving that has yet to begin");
        assertEquals(Say.TOOL, without(start, record(false, List.of(CARVING), ME), true), "a carver whose hand is empty, though they sneak");
        assertEquals(Say.NOTHING, without(start, Optional.empty(), true), "one who sneaks to lift it off");
        assertEquals(Say.NOTHING, without(start, record(false, List.of(CARVING), YOU), false), "somebody else's work");
        assertEquals(Say.NOTHING, without(Optional.of(Next.NOTHING), Optional.empty(), false), "a ruined piece");
    }

    private static ClientStep waiting(final String tool) {
        final CompoundTag t = new CompoundTag();
        t.putBoolean(HandRule.WAITS, true);
        HandRule.put(t, List.of(tool));
        return new ClientStep("b", ResourceLocation.parse("stint:carve"), StepState.PENDING, OptionalDouble.empty(), OptionalLong.empty(), Optional.of(t));
    }

    @Test
    void theToolIsTheOneOfTheCarvingUnderWayOrElseThePieces() {
        final Optional<List<String>> piece = Optional.of(List.of("[a knife]"));
        assertEquals(List.of("[a knife]"), WorkWords.tool(piece, Optional.empty()));
        assertEquals(List.of("[a knife]"), WorkWords.tool(piece, record(true, List.of())), "a stint that was reset is not under way");
        assertEquals(List.of("[a saw]"), WorkWords.tool(piece, record(false, List.of(step("stint:trace", StepState.PASSED, true), waiting("[a saw]")))));
        assertEquals(List.of(), WorkWords.tool(piece, record(false, List.of(step("stint:trace", StepState.PENDING, true), step("stint:carve", StepState.PENDING, false)))), "a line comes first, and asks for none");
        assertEquals(List.of(), WorkWords.tool(Optional.empty(), Optional.empty()));
    }
}
