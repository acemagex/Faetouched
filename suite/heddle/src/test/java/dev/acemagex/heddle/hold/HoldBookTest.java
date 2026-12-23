package dev.acemagex.heddle.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.HoldLimit;
import dev.acemagex.heddle.api.HoldState;
import dev.acemagex.heddle.api.HoldView;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** The line of chunk holds: who has room, what a change does to the others, and what a save keeps (0.22.0). */
class HoldBookTest {

    private static final ResourceKey<Level> OVER = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final ResourceKey<Level> UNDER = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("the_nether"));
    private static final Optional<UUID> ANN = Optional.of(new UUID(1, 1));
    private static final Optional<UUID> BEN = Optional.of(new UUID(2, 2));
    private static final Optional<UUID> NOBODY = Optional.empty();
    private static final HoldBook.Caps CAPS = new HoldBook.Caps(2, 3, 1);

    private final HoldBook book = new HoldBook();

    private static HoldBook.Key key(final int n) {
        return new HoldBook.Key(ResourceLocation.fromNamespaceAndPath("vats", "retting"), OVER, new BlockPos(n * 100, 64, 0));
    }

    private void ask(final int n, final Optional<UUID> player, final long now) {
        assertEquals(key(n), book.request(key(n), 1, player, CAPS, now).key);
    }

    private HoldView view(final int n) {
        return view(n, 0);
    }

    private HoldView view(final int n, final long now) {
        return book.get(key(n)).view(CAPS, now);
    }

    /** The places whose services are to be told, who then know. */
    private List<BlockPos> told() {
        final List<HoldBook.Hold> out = book.untold();
        out.forEach(h -> h.told = h.state);
        return out.stream().map(h -> h.key.at()).toList();
    }

    @Test
    void aPlayerHasRoomUpToTheirCapAndTheServerUpToIts() {
        ask(1, ANN, 10);
        ask(2, ANN, 10);
        ask(3, ANN, 10);
        assertTrue(view(1).held() && view(2).held());
        assertEquals(HoldLimit.PLAYER, view(3).limit());
        assertEquals(HoldState.FROZEN, view(3).state());
        // Ann's third takes no room, so one behind it still gets the server's last
        ask(4, BEN, 10);
        assertTrue(view(4).held());
        ask(5, BEN, 10);
        assertEquals(HoldLimit.SERVER, view(5).limit());
    }

    @Test
    void aPlaceNobodyOwnsCountsForTheServerAlone() {
        for (int n = 1; n <= 3; n++) {
            ask(n, NOBODY, 0);
            assertTrue(view(n).held(), "place " + n);
        }
        ask(4, NOBODY, 0);
        assertEquals(HoldLimit.SERVER, view(4).limit());
        ask(5, ANN, 0);
        assertEquals(HoldLimit.SERVER, view(5).limit());
    }

    @Test
    void theFirstWaitingIsHeldWhenOneGoesFromThenOn() {
        for (int n = 1; n <= 4; n++) ask(n, ANN, 10);
        book.remove(key(1));
        book.settle(CAPS, 500);
        assertEquals(List.of(key(3).at()), told());
        assertEquals(List.of(), told(), "once");
        assertTrue(view(3).held());
        assertEquals(500, view(3).since());
        assertEquals(10, view(2).since(), "one that did not change keeps its time");
        assertFalse(view(4).held());
    }

    @Test
    void aNewOneNeverPushesAnOlderOneOut() {
        ask(1, ANN, 0);
        assertEquals(List.of(), told(), "the caller has its own answer, and is not told of it as well");
        ask(2, ANN, 0);
        ask(3, ANN, 5);
        assertEquals(List.of(), told(), "nobody else changed");
        assertTrue(view(1).held() && view(2).held());
    }

    @Test
    void aLoweredCapFreezesTheLatestAndARaisedOneHoldsThemAgain() {
        for (int n = 1; n <= 3; n++) ask(n, NOBODY, 0);
        book.settle(new HoldBook.Caps(2, 1, 1), 40);
        assertEquals(List.of(key(2).at(), key(3).at()), told());
        assertFalse(view(2).held());
        assertEquals(40, view(2).since());
        book.settle(CAPS, 90);
        assertEquals(List.of(key(2).at(), key(3).at()), told());
        assertEquals(90, view(2).since());
        book.settle(new HoldBook.Caps(0, 0, 0), 91);
        assertEquals(List.of(key(1).at(), key(2).at(), key(3).at()), told(), "a cap of 0 holds nothing");
    }

    @Test
    void aChangeThatWasUndoneBeforeItsServiceHeardOfItIsNotTold() {
        ask(1, NOBODY, 0);
        book.settle(new HoldBook.Caps(0, 0, 0), 5);
        book.settle(CAPS, 5);
        assertEquals(List.of(), told());
        book.settle(new HoldBook.Caps(0, 0, 0), 6);
        assertEquals(List.of(key(1).at()), told());
    }

    @Test
    void askingAgainKeepsThePlaceInLineAndTheTime() {
        ask(1, ANN, 7);
        ask(2, ANN, 7);
        ask(3, ANN, 7);
        book.request(key(1), 3, ANN, new HoldBook.Caps(2, 3, 4), 80);
        assertTrue(view(1).held());
        assertEquals(7, view(1).since());
        assertEquals(3, book.get(key(1)).margin);
        assertEquals(1, view(1).margin(), "the server's widest margin bounds it");
        assertFalse(view(3).held());
    }

    @Test
    void movingAHoldToAnotherPlayerMakesRoomForTheFirst() {
        ask(1, ANN, 0);
        ask(2, ANN, 0);
        ask(3, ANN, 0);
        ask(1, BEN, 60);
        assertEquals(List.of(key(3).at()), told());
        assertTrue(view(3).held());
        assertEquals(BEN, view(1).player());
    }

    @Test
    void theSameBlockInAnotherDimensionOrServiceIsAnotherHold() {
        ask(1, NOBODY, 0);
        final HoldBook.Key below = new HoldBook.Key(key(1).service(), UNDER, key(1).at());
        final HoldBook.Key other = new HoldBook.Key(ResourceLocation.fromNamespaceAndPath("vats", "clams"), OVER, key(1).at());
        book.request(below, 0, NOBODY, CAPS, 0);
        book.request(other, 0, NOBODY, CAPS, 0);
        assertEquals(3, book.all().size());
        book.remove(below);
        assertTrue(book.get(key(1)) != null && book.get(other) != null);
    }

    // ---------- the clock ----------

    /** What the end of each tick from one to another does, both included, with these places ticked. */
    private void ticks(final long from, final long to, final Integer... loaded) {
        final Set<HoldBook.Key> there = Arrays.stream(loaded).map(HoldBookTest::key).collect(Collectors.toSet());
        for (long now = from; now <= to; now++) book.clocks(k -> true, there::contains, now);
    }

    @Test
    void theClockOfAFrozenPlaceRunsOnlyWhileItIsTicked() {
        for (int n = 1; n <= 3; n++) ask(n, ANN, 100);
        assertEquals(100, view(3, 100).time(), "it begins with the game time");
        ticks(100, 149, 3);
        ticks(150, 899);
        assertEquals(150, view(3, 899).time(), "nobody was there");
        // somebody comes: its block asks before the end of the tick it loads in
        assertEquals(150, view(3, 900).time());
        ticks(900, 939, 3);
        assertEquals(190, view(3, 940).time(), "40 ticks of company");
        ticks(940, 2000);
        assertEquals(190, view(3, 2000).time());
    }

    @Test
    void theClockOfAHeldPlaceRunsWithNobodyNearAndNotForTheTimeItWaited() {
        for (int n = 1; n <= 3; n++) ask(n, ANN, 100);
        ticks(100, 599);
        assertEquals(600, view(1, 600).time());
        assertEquals(100, view(3, 600).time());
        book.remove(key(1));
        book.settle(CAPS, 600);
        ticks(600, 899);
        assertEquals(400, view(3, 900).time(), "from 600 on, its turn; the plain difference would give it 500 more");
        // and it is frozen again while it is away
        book.settle(new HoldBook.Caps(2, 0, 1), 900);
        ticks(900, 5000);
        assertEquals(400, view(3, 5000).time());
    }

    @Test
    void theClockOfAHeldPlaceStandsStillWithoutItsDimension() {
        ask(1, ANN, 100);
        ticks(100, 199);
        for (long now = 200; now < 700; now++) book.clocks(k -> false, k -> false, now);
        assertEquals(200, view(1, 700).time());
        ticks(700, 749);
        assertEquals(250, view(1, 750).time());
    }

    /** The page's example: a place that notes the clock when it works its time out, whenever that happens to be. */
    @Test
    void aPlaceLosesNoTimeWhateverItMissed() {
        for (int n = 1; n <= 3; n++) ask(n, ANN, 100);
        long workedOut = view(3, 100).time();
        // somebody stays from 1000 to 1999 and leaves without touching it; it is unloaded with nothing worked out or saved
        ticks(100, 999);
        ticks(1000, 1999, 3);
        ticks(2000, 2999);
        assertEquals(1000, view(3, 3000).elapsed(workedOut));
        workedOut = view(3, 3000).time();
        assertEquals(0, view(3, 3000).elapsed(workedOut), "no time twice");
        // its turn comes and goes again while it is away, and it is told of neither
        book.settle(new HoldBook.Caps(3, 3, 1), 3000);
        ticks(3000, 3499);
        book.settle(CAPS, 3500);
        ticks(3500, 4000);
        assertEquals(500, view(3, 4000).elapsed(workedOut));
    }

    @Test
    void aHoldCountsNothingFromBeforeItWasMade() {
        ask(1, ANN, 100);
        final long workedOut = view(1, 150).time();
        book.remove(key(1));
        ask(1, ANN, 900);
        assertEquals(0, view(1, 900).elapsed(workedOut));
        assertEquals(30, view(1, 930).elapsed(workedOut));
        assertEquals(20, view(1, 930).elapsed(910));
        assertEquals(0, view(1, 930).elapsed(2000), "never less than none, as after a crash took the world back");
    }

    @Test
    void onlyAClockThatStopsOrStartsIsAChangeToSave() {
        for (int n = 1; n <= 3; n++) ask(n, ANN, 100);
        assertFalse(book.clocks(k -> true, k -> true, 100));
        assertTrue(book.clocks(k -> true, k -> false, 101));
        assertFalse(book.clocks(k -> true, k -> false, 102));
        assertTrue(book.clocks(k -> true, k -> true, 103));
    }

    @Test
    void aFrozenOneSaysWhichCapInWords() {
        for (int n = 1; n <= 3; n++) ask(n, ANN, 0);
        ask(4, BEN, 0);
        ask(5, BEN, 0);
        assertTrue(view(1).why().isEmpty());
        assertEquals("heddle.hold.frozen.player", ((TranslatableContents) view(3).why().orElseThrow().getContents()).getKey());
        assertEquals("heddle.hold.frozen.server", ((TranslatableContents) view(5).why().orElseThrow().getContents()).getKey());
    }

    // ---------- the save ----------

    private static HoldFile saved(final HoldFile f) {
        return HoldFile.load(f.save(new CompoundTag(), null), null);
    }

    @Test
    void aSaveKeepsTheLineAndThatAPlaceWasFrozen() {
        final HoldFile f = new HoldFile();
        for (int n = 3; n >= 1; n--) f.book.request(key(n), n, n == 2 ? NOBODY : ANN, new HoldBook.Caps(1, 9, 4), 40 + n);
        f.book.request(new HoldBook.Key(key(9).service(), UNDER, new BlockPos(-5, -60, -7)), 0, BEN, new HoldBook.Caps(1, 9, 4), 77);
        final HoldFile again = saved(f);
        assertEquals(f.book.all().stream().map(h -> h.key).toList(), again.book.all().stream().map(h -> h.key).toList(), "in the same order");
        for (final HoldBook.Hold was : f.book.all()) {
            final HoldBook.Hold is = again.book.get(was.key);
            assertEquals(was.margin, is.margin);
            assertEquals(was.player, is.player);
            assertEquals(was.state, is.state);
            assertEquals(was.since, is.since);
            assertTrue(was.confirmed);
            assertFalse(is.confirmed, "its block has to ask for it again");
        }
        assertEquals(HoldState.FROZEN, again.book.get(key(1)).state);
        // with the same caps the first settling changes nothing, and only then knows the cap a frozen one waits for
        again.book.settle(new HoldBook.Caps(1, 9, 4), 900);
        assertEquals(List.of(), again.book.untold());
        assertEquals(HoldLimit.PLAYER, again.book.get(key(1)).limit);
        assertEquals(41, again.book.get(key(1)).since);
        // with a lower one, its service is told
        again.book.settle(new HoldBook.Caps(0, 9, 4), 901);
        assertEquals(List.of(key(3)), again.book.untold().stream().filter(h -> h.player.equals(ANN)).map(h -> h.key).toList());
    }

    @Test
    void aRestartLosesAndAddsNoTime() {
        final HoldFile f = new HoldFile();
        for (int n = 1; n <= 3; n++) f.book.request(key(n), 0, ANN, CAPS, 100);
        // place 1 held, 3 frozen and away since 200 after having been away before, 2 frozen by a cap lowered while the server is stopped
        f.book.clocks(k -> true, k -> false, 120);
        f.book.clocks(k -> true, k -> true, 150);
        f.book.clocks(k -> true, k -> false, 200);
        final HoldFile again = saved(f);
        for (int n = 1; n <= 3; n++) {
            assertEquals(f.book.get(key(n)).time(1000), again.book.get(key(n)).time(1000), "place " + n);
            assertEquals(100, again.book.get(key(n)).begun);
        }
        again.book.settle(new HoldBook.Caps(1, 3, 1), 1000);
        again.book.clocks(k -> true, k -> false, 1000);
        assertEquals(900, again.book.get(key(2)).view(CAPS, 5000).elapsed(100), "all it was held for, told of or not");
        assertEquals(70, again.book.get(key(3)).view(CAPS, 5000).elapsed(100));
        assertEquals(4900, again.book.get(key(1)).view(CAPS, 5000).elapsed(100));
    }

    @Test
    void anEntryThatCannotBeReadIsLeftOutAlone() {
        final HoldFile f = new HoldFile();
        f.book.request(key(1), 0, NOBODY, CAPS, 0);
        f.book.request(key(2), 0, NOBODY, CAPS, 0);
        final CompoundTag tag = f.save(new CompoundTag(), null);
        tag.getList("holds", Tag.TAG_COMPOUND).getCompound(0).remove("at");
        assertEquals(List.of(key(2)), HoldFile.load(tag, null).book.all().stream().map(h -> h.key).toList());
    }

    /** Read as 0 it would give a frozen place all the time it stood still. */
    @Test
    void anEntryWithoutItsClockIsLeftOut() {
        for (final String field : List.of("begun", "stood")) {
            final HoldFile f = new HoldFile();
            f.book.request(key(1), 0, NOBODY, CAPS, 0);
            f.book.request(key(2), 0, NOBODY, CAPS, 0);
            final CompoundTag tag = f.save(new CompoundTag(), null);
            tag.getList("holds", Tag.TAG_COMPOUND).getCompound(0).remove(field);
            assertEquals(List.of(key(2)), HoldFile.load(tag, null).book.all().stream().map(h -> h.key).toList(), field);
        }
    }

    @Test
    void aNewerFileIsNotReadAndNotWrittenOver() {
        final HoldFile f = new HoldFile();
        f.book.request(key(1), 0, NOBODY, CAPS, 0);
        final CompoundTag tag = f.save(new CompoundTag(), null);
        tag.putInt("format", HoldFile.FORMAT + 1);
        final HoldFile newer = HoldFile.load(tag, null);
        assertTrue(newer.book.all().isEmpty());
        newer.setDirty();
        assertFalse(newer.isDirty());
        f.setDirty();
        assertTrue(f.isDirty());
    }
}
