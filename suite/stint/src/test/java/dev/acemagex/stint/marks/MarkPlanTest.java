package dev.acemagex.stint.marks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Sheet;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkPlan.Did;
import dev.acemagex.stint.api.marks.MarkPlan.Side;
import dev.acemagex.stint.api.marks.MarkState;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Marks on a sheet of metal (0.28.0): their order, what a blow does, and the bend. */
class MarkPlanTest {

    /** A knee plate: a middle of 3 blows, then five about it. */
    private static final MarkPlan KNEE = new MarkPlan(new MarkPlan.Form(0.5, 0.56, 1, 0.02, 0.12, 0.14), ring(), 0.07, new MarkPlan.Dents(4, 1, 0.02));

    private static List<MarkPlan.Mark> ring() {
        final List<MarkPlan.Mark> out = new ArrayList<>(List.of(new MarkPlan.Mark(0, 0, 3)));
        for (int i = 0; i < 5; i++) {
            final double a = Math.toRadians(90 + 72 * i);
            out.add(new MarkPlan.Mark(0.17 * Math.cos(a), 0.17 * Math.sin(a), i == 4 ? 1 : 2));
        }
        return out;
    }

    private static MarkState play(final MarkState from, final int blows) {
        MarkState s = from;
        for (int i = 0; i < blows; i++) s = KNEE.strike(s, KNEE.place(s, KNEE.due(s).orElseThrow())).after();
        return s;
    }

    @Test
    void theMarksComeInTheirOrder() {
        MarkState s = MarkState.START;
        final List<Integer> due = new ArrayList<>();
        final List<Did> did = new ArrayList<>();
        while (KNEE.due(s).isPresent()) {
            due.add(KNEE.due(s).getAsInt());
            final MarkPlan.Hit h = KNEE.strike(s, KNEE.place(s, due.getLast()));
            did.add(h.did());
            s = h.after();
        }
        assertEquals(List.of(0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5), due);
        assertEquals(KNEE.blows(), due.size());
        assertEquals(List.of(Did.GOOD, Did.GOOD, Did.MARK_DONE, Did.GOOD, Did.MARK_DONE, Did.GOOD, Did.MARK_DONE, Did.GOOD, Did.MARK_DONE, Did.GOOD, Did.MARK_DONE, Did.LAST), did);
        assertEquals(OptionalInt.of(1), KNEE.next(MarkState.START));
        assertEquals(OptionalInt.empty(), KNEE.next(play(MarkState.START, 11)));
    }

    @Test
    void anotherMarkTakesNothing() {
        final MarkPlan.Hit h = KNEE.strike(MarkState.START, KNEE.place(MarkState.START, 3));
        assertEquals(Did.NOT_ITS_TURN, h.did());
        assertEquals(MarkState.START, h.after());
        final MarkState half = play(MarkState.START, 5);
        assertEquals(Did.NOT_ITS_TURN, KNEE.strike(half, KNEE.place(half, 0)).did(), "one that is done, too");
    }

    @Test
    void aBlowBesideThemLeavesADentThatWantsRaising() {
        final MarkState half = play(MarkState.START, 5);
        final Vec3 beside = KNEE.bent(half, 0.09, -0.02);
        final MarkPlan.Hit h = KNEE.strike(half, beside);
        assertEquals(Did.DENT, h.did());
        assertEquals(0.09, h.after().dents().getFirst().x(), 1e-3, "kept as it was on the flat sheet");
        assertEquals(-0.02, h.after().dents().getFirst().z(), 1e-3);
        assertEquals(Did.BESIDE, KNEE.strike(h.after(), KNEE.place(h.after(), 6)).did(), "the same place again");
        final MarkState marked = play(h.after(), 7);
        assertEquals(OptionalInt.of(6), KNEE.due(marked), "after every mark");
        final MarkPlan.Hit last = KNEE.strike(marked, KNEE.place(marked, 6));
        assertEquals(Did.LAST, last.did());
        assertEquals(KNEE.sheet(play(MarkState.START, 12)), KNEE.sheet(last.after()), "raised again, nothing of it is left");
    }

    /** A smith of the game's height a block away sees a ring on the flat sheet a third as high as wide. */
    @Test
    void aBlowCountsWhereItLooksToBeOnTheMark() {
        final Vec3 low = new Vec3(0, 0.42, 1.1);
        assertEquals(Did.GOOD, KNEE.strike(MarkState.START, new Vec3(0, 0, 0.13), low).did(), "longer toward the eye");
        assertEquals(Did.GOOD, KNEE.strike(MarkState.START, new Vec3(0, 0, -0.13), low).did(), "and away from it");
        assertEquals(Did.NOT_ITS_TURN, KNEE.strike(MarkState.START, new Vec3(0, 0, 0.13)).did(), "that is the next mark's place");
        assertEquals(Did.DENT, KNEE.strike(MarkState.START, new Vec3(0.08, 0, 0.02), low).did(), "as wide as it was");
        final MarkPlan.Area area = KNEE.area(MarkState.START, 0, low);
        assertEquals(0.07, area.across().length(), 1e-9);
        assertTrue(area.longer() * 0.42 / low.length() > 0.65, "at least two thirds as high as wide to the eye: " + area);
        assertEquals(1, KNEE.area(MarkState.START, 0, new Vec3(0, 1, 0)).longer(), 1e-9, "round from above");
    }

    /** Bent metal faces the eye by itself, and a mark is never more than twice as long, whatever the eye. */
    @Test
    void anAreaLiesOnTheMetalAsItIsBent() {
        for (int blows = 0; blows < 12; blows++) {
            final MarkState s = play(MarkState.START, blows);
            for (int k = 0; k < 6; k++) {
                for (int i = 0; i < 12; i++) {
                    final double a = Math.toRadians(30 * i);
                    final MarkPlan.Area area = KNEE.area(s, k, new Vec3(1.1 * Math.cos(a), 0.42, 1.1 * Math.sin(a)));
                    assertTrue(area.longer() >= 1 - 1e-9 && area.longer() <= MarkPlan.LONGEST + 1e-9, area.toString());
                    assertEquals(0, area.along().dot(area.across()), 1e-9);
                    assertTrue(area.has(area.middle()) && area.has(area.middle().add(area.along().scale(0.99))) && !area.has(area.middle().add(area.across().scale(1.01))), area.toString());
                    final Vec3 on = KNEE.sheet(s).at(area.middle().x + area.across().x * 0.5, area.middle().z + area.across().z * 0.5).orElseThrow().point();
                    assertTrue(area.has(on), "half way to its side the bent metal is still in it: " + on + ", " + area);
                }
            }
        }
    }

    /** Whatever a client says: a dent off the sheet would be due for ever, with no place to strike it. */
    @Test
    void aBlowOffTheSheetLeavesNothing() {
        for (final int blows : new int[] {0, 5, 11}) {
            final MarkState s = play(MarkState.START, blows);
            for (final Vec3 at : new Vec3[] {new Vec3(0.3, 0, 0), new Vec3(1.4, 0, -1.2), new Vec3(-40, 3, 40), new Vec3(Double.NaN, 0, 0)}) {
                assertEquals(new MarkPlan.Hit(Did.BESIDE, s), KNEE.strike(s, at), blows + " blows, at " + at);
            }
        }
    }

    /** A plan can ask for less than it did when the sheet was begun. */
    @Test
    void aSheetThatWantsNoMoreIsDoneWithTheNextBlow() {
        final MarkState more = new MarkState(List.of(4, 3, 2, 2, 2, 2), List.of());
        assertEquals(new MarkPlan.Hit(Did.LAST, more), KNEE.strike(more, new Vec3(0.09, 0, 0)));
    }

    @Test
    void aSheetHasOnlySoManyDents() {
        MarkState s = MarkState.START;
        int dents = 0;
        for (int i = 0; i < 12; i++) {
            final double a = Math.toRadians(30 * i);
            final MarkPlan.Hit h = KNEE.strike(s, new Vec3(0.24 * Math.cos(a), 0, 0.24 * Math.sin(a)));
            if (h.did() == Did.DENT) dents++;
            s = h.after();
        }
        assertEquals(4, dents);
    }

    @Test
    void everyBlowBendsItFurther() {
        MarkState s = MarkState.START;
        assertEquals(0, KNEE.sheet(s).bounds().getYsize(), 1e-9, "flat");
        double was = 0;
        while (KNEE.due(s).isPresent()) {
            s = play(s, 1);
            final double is = KNEE.sheet(s).bounds().getYsize();
            assertTrue(is > was + 0.002, "a blow that is seen: " + was + " to " + is);
            was = is;
        }
        assertEquals(0.12, -KNEE.bent(s, 0.25, 0).y, 1e-6);
        assertEquals(0.14, -KNEE.bent(s, 0, 0.28).y, 1e-6);
        assertEquals(0, KNEE.bent(s, 0, 0).length(), "its middle stays on the stake");
        assertTrue(KNEE.sheet(s).bounds().getXsize() < 0.46, "it draws in as it bends");
    }

    @Test
    void itBendsMostWhereItIsStruck() {
        final MarkState s = play(MarkState.START, 5);
        assertTrue(-KNEE.bent(s, 0, 0.25).y > 1.5 * -KNEE.bent(s, 0, -0.25).y);
    }

    /** Bent as far as a form may be, it still has one height for each place. */
    @Test
    void theDeepestBowDoesNotFold() {
        final MarkPlan deep = new MarkPlan(new MarkPlan.Form(0.5, 0.5, 1, 0.02, 0.3, 0.3), List.of(new MarkPlan.Mark(0, 0, 1)), 0.07, KNEE.dents());
        final MarkState done = deep.strike(MarkState.START, Vec3.ZERO).after();
        double was = 0;
        for (double x = 0.01; x <= 0.25; x += 0.01) {
            final double is = deep.bent(done, x, 0).x;
            assertTrue(is > was, "it folds back at " + x);
            was = is;
        }
    }

    @Test
    void itFacesOutAllOver() {
        for (int blows = 0; blows <= 12; blows++) {
            final Sheet sheet = KNEE.sheet(play(MarkState.START, blows));
            for (int i = 0; i <= sheet.across(); i++) {
                for (int j = 0; j <= sheet.along(); j++) assertTrue(sheet.normal(i, j).y > 0.4, blows + " blows, at " + i + ", " + j + ": " + sheet.normal(i, j));
            }
        }
    }

    /** A smith of the game's height a block away: what the bent metal hides comes round by the shorter way. */
    @Test
    void theFarMarksWantTheSheetTurned() {
        final Vec3 eye = new Vec3(0, 0.42, 1.1);
        for (int k = 0; k < 6; k++) assertEquals(Side.SEEN, KNEE.side(KNEE.sheet(MarkState.START), MarkState.START, k, eye), "flat, all are seen");
        final MarkState bent = play(MarkState.START, 11);
        final Sheet sheet = KNEE.sheet(bent);
        assertEquals(Side.SEEN, KNEE.side(sheet, bent, 1, eye));
        final int left = KNEE.place(bent, 3).x < 0 ? 3 : 4;
        assertEquals(Side.TURN_RIGHT, KNEE.side(sheet, bent, left, eye));
        assertEquals(Side.TURN_LEFT, KNEE.side(sheet, bent, 7 - left, eye));
    }

    @Test
    void itIsKeptAndSentWhole() {
        final MarkState s = KNEE.strike(play(MarkState.START, 5), new Vec3(0.09, 0, 0)).after();
        assertEquals(s, MarkState.CODEC.parse(JsonOps.INSTANCE, MarkState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow());
        final ByteBuf buf = Unpooled.buffer();
        MarkState.STREAM_CODEC.encode(buf, s);
        assertEquals(s, MarkState.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void aPlanThatCannotBeStruckIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new MarkPlan(KNEE.form(), List.of(), 0.07, KNEE.dents()));
        assertThrows(IllegalArgumentException.class, () -> new MarkPlan(KNEE.form(), List.of(new MarkPlan.Mark(0.24, 0.24, 1)), 0.07, KNEE.dents()), "off the round sheet");
        assertThrows(IllegalArgumentException.class, () -> new MarkPlan.Form(0.5, 0.5, 2, 0.02, 0.1, 0.1));
        assertThrows(IllegalArgumentException.class, () -> new MarkPlan.Form(0.5, 0.5, 1, 0.02, 0.31, 0.1), "its edge would fold under it");
    }
}
