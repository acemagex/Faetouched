package dev.acemagex.heddle.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.HoldLimit;
import dev.acemagex.heddle.api.HoldState;
import dev.acemagex.heddle.api.HoldView;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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

    private List<HoldBook.Hold> ask(final int n, final Optional<UUID> player, final long now) {
        return book.request(key(n), 1, player, CAPS, now);
    }

    private HoldView view(final int n) {
        return book.get(key(n)).view(CAPS);
    }

    private static List<BlockPos> places(final List<HoldBook.Hold> holds) {
        return holds.stream().map(h -> h.key.at()).toList();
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
        final List<HoldBook.Hold> changed = book.settle(CAPS, 500);
        assertEquals(List.of(key(3).at()), places(changed));
        assertTrue(view(3).held());
        assertEquals(500, view(3).since());
        assertEquals(10, view(2).since(), "one that did not change keeps its time");
        assertFalse(view(4).held());
    }

    @Test
    void aNewOneNeverPushesAnOlderOneOut() {
        assertEquals(List.of(), ask(1, ANN, 0), "the caller has its own answer, and is not told of it as well");
        ask(2, ANN, 0);
        assertEquals(List.of(), ask(3, ANN, 5), "nobody else changed");
        assertTrue(view(1).held() && view(2).held());
    }

    @Test
    void aLoweredCapFreezesTheLatestAndARaisedOneHoldsThemAgain() {
        for (int n = 1; n <= 3; n++) ask(n, NOBODY, 0);
        assertEquals(List.of(key(2).at(), key(3).at()), places(book.settle(new HoldBook.Caps(2, 1, 1), 40)));
        assertFalse(view(2).held());
        assertEquals(40, view(2).since());
        assertEquals(List.of(key(2).at(), key(3).at()), places(book.settle(CAPS, 90)));
        assertEquals(90, view(2).since());
        assertEquals(List.of(key(1).at(), key(2).at(), key(3).at()), places(book.settle(new HoldBook.Caps(0, 0, 0), 91)), "a cap of 0 holds nothing");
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
        assertEquals(List.of(key(3).at()), places(ask(1, BEN, 60)), "the caller is told of the others, not of its own");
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

    @Test
    void aFrozenPlaceCountsOnlyTheTimeItWasLoaded() {
        for (int n = 1; n <= 3; n++) ask(n, ANN, 100);
        assertEquals(0, view(3).elapsed(120, 900, 900), "nobody was there");
        assertEquals(40, view(3).elapsed(120, 860, 900), "somebody came at 860");
        assertEquals(20, view(3).elapsed(880, 860, 900));
        assertEquals(0, view(3).elapsed(950, 860, 900), "never less than none");
    }

    @Test
    void aHeldPlaceCountsAllItsTimeButNotTheTimeItWasFrozenAndAway() {
        for (int n = 1; n <= 3; n++) ask(n, ANN, 100);
        assertEquals(30, view(1).elapsed(120, 100, 150));
        assertEquals(30, view(1).elapsed(120, 145, 150), "a held place whose chunk was away for a moment loses nothing");
        book.remove(key(1));
        book.settle(CAPS, 700);
        // it last settled at 120, was away, was held from 700 and loaded at 702: a plain difference would give it 780
        assertEquals(200, view(3).elapsed(120, 702, 900));
        assertEquals(50, view(3).elapsed(850, 702, 900));
        assertEquals(300, view(3).elapsed(600, 500, 900), "somebody was there before its turn came");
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
        assertEquals(List.of(), again.book.settle(new HoldBook.Caps(1, 9, 4), 900));
        assertEquals(HoldLimit.PLAYER, again.book.get(key(1)).limit);
        assertEquals(41, again.book.get(key(1)).since);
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
