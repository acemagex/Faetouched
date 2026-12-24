package dev.acemagex.cantrip.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.engine.Kept;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What a creature keeps of a battle, in every order the game leaves, saves and brings back (the sketch of 0.4.0, section 8). */
class KeepingTest {

    /** A level's battle: what it has of the one creature. */
    private static final class Battle implements Keeping.Holder {
        Optional<Kept> has = Optional.empty();

        @Override
        public Optional<Kept> keep() {
            return has;
        }

        @Override
        public void gone() {
            has = Optional.empty();
        }
    }

    private static ResourceLocation rl(final String s) {
        return ResourceLocation.parse(s);
    }

    private static Kept kept(final int wards) {
        final CastRecord r = new CastRecord(7, 7, 2, true, new CastRecord.Marks(true, false, true, true, Set.of("b|x:y", "a|x:z")), new UUID(1, 2),
                new CastRecord.About(Optional.of(rl("x:bolt")), Set.of(rl("x:fire"), rl("x:sorcery")), Set.of(rl("x:damage"))), 3);
        return new Kept(Map.of(rl("x:burning"), new Kept.Status(List.of(new Kept.Stack(OptionalInt.of(40), 12, r), new Kept.Stack(OptionalInt.empty(), 0, r)), 8)), wards,
                Optional.of(new Kept.Meter(9, 2, 30, 0, 55, 100, Set.of(new UUID(3, 4)))));
    }

    @Test
    void aSaveWhileItIsInTheLevelAsksTheBattle() {
        final Battle b = new Battle();
        final Keeping k = new Keeping(b);
        assertNull(k.write(), "nothing to keep writes nothing");
        b.has = Optional.of(kept(1));
        assertEquals(kept(1), Keeping.read(b, k.write()).take().orElseThrow());
        assertFalse(k.holds(), "asking takes nothing");
        assertTrue(b.has.isPresent());
    }

    @Test
    void itLeavesFirstAndIsSavedAfterAndOnceMore() {
        final Battle b = new Battle();
        final Keeping k = new Keeping(b);
        b.has = Optional.of(kept(1));
        k.leave();
        assertTrue(b.has.isEmpty(), "the battle has let it go");
        assertEquals(kept(1), Keeping.read(b, k.write()).take().orElseThrow());
        assertEquals(kept(1), Keeping.read(b, k.write()).take().orElseThrow(), "and once more after the level has closed");
        b.has = Optional.of(kept(5));
        assertEquals(kept(1), Keeping.read(b, k.write()).take().orElseThrow(), "what it holds, whatever a battle says under its ID");
    }

    @Test
    void oneNeverTakenUpStandsThroughLeavingAgain() {
        final Battle b = new Battle();
        final Keeping k = new Keeping(b);
        b.has = Optional.of(kept(1));
        k.leave();
        final Keeping back = Keeping.read(b, k.write());
        assertTrue(back.holds());
        back.leave();
        assertEquals(kept(1), back.take().orElseThrow(), "its chunk went again before any battle took it up");
        assertFalse(back.holds());
        assertTrue(back.take().isEmpty(), "taken up once");
        b.has = Optional.of(kept(2));
        back.leave();
        assertEquals(kept(2), back.take().orElseThrow(), "and the next leaving keeps anew");
    }

    @Test
    void everyFieldComesBack() {
        final Battle b = new Battle();
        b.has = Optional.of(kept(4));
        final Tag saved = new Keeping(b).write();
        assertEquals(Keeping.FORMAT, ((CompoundTag) saved).getInt("format"));
        assertEquals(kept(4), Keeping.read(b, saved).take().orElseThrow());
    }

    @Test
    void theFirstJoiningIsRememberedByItself() {
        final Battle b = new Battle();
        final Keeping k = new Keeping(b);
        k.markJoined();
        final Keeping back = Keeping.read(b, k.write());
        assertTrue(back.joined());
        assertFalse(back.holds(), "no state, so nothing waits");
    }

    @Test
    void whatItsResistancesShowedIsRememberedByItself() {
        final Battle b = new Battle();
        final Keeping k = new Keeping(b);
        k.shows(Map.of(rl("x:fire"), 50, rl("x:ice"), -25));
        final Keeping back = Keeping.read(b, k.write());
        assertEquals(Map.of(rl("x:fire"), 50, rl("x:ice"), -25), back.shown());
        assertFalse(back.holds(), "no state, so nothing waits");
        back.shows(Map.of());
        assertNull(back.write(), "and nothing is kept once nothing is shown");
    }

    @Test
    void whatALaterCantripWroteIsKeptAndNotRead() {
        final Battle b = new Battle();
        final CompoundTag later = new CompoundTag();
        later.putInt("format", Keeping.FORMAT + 1);
        later.putString("statuses", "another form");
        final Keeping k = Keeping.read(b, later);
        assertFalse(k.holds());
        b.has = Optional.of(kept(1));
        assertEquals(later, k.write());
    }

    @Test
    void whatCannotBeReadIsLetGoWithoutStoppingTheGame() {
        final CompoundTag bad = new CompoundTag();
        bad.putInt("format", 1);
        bad.putString("statuses", "nonsense");
        assertFalse(Keeping.read(new Battle(), bad).holds());
    }
}
