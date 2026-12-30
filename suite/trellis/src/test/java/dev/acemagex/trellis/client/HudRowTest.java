package dev.acemagex.trellis.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.trellis.client.HudRow.Cell;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.GardenView.Charges;
import dev.acemagex.trellis.core.rules.GardenView.Seeds;
import dev.acemagex.trellis.core.rules.Kinds.Grade;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** What the HUD row shows for a given view of a garden. */
class HudRowTest {

    private static final List<Charges> CHARGES = List.of(new Charges(1, 3, 0, List.of(100, 240)), new Charges(2, 2, 0, List.of()), new Charges(2, 1, 2, List.of(60)));

    private static GardenView view(final int rounds, final int best, final int trowel, final List<Seeds> hand, final boolean defence) {
        return new GardenView(3, rounds, best, 12, CHARGES, trowel, hand, defence, false);
    }

    private static final GardenView PLAIN = view(1, 0, 0, List.of(), false);

    /** A text as its key and what fills it, or as itself. */
    private static String said(final Component c) {
        if (!(c.getContents() instanceof TranslatableContents t)) return c.getString();
        final StringBuilder out = new StringBuilder(t.getKey());
        for (final Object a : t.getArgs()) out.append(' ').append(a instanceof Component k ? said(k) : a);
        return out.toString();
    }

    private static Cell cell(final List<Cell> line, final String icon) {
        return line.stream().filter(c -> c.icon().equals(icon)).findFirst().orElseThrow(() -> new AssertionError("no " + icon + " in " + line));
    }

    @Test
    void aPlainGardenShowsItsTierItsManaAndItsThreeTools() {
        final HudRow r = HudRow.of(PLAIN, 0, null, "");
        assertEquals(List.of("tier", "mana", "mode/mattock", "mode/watering_can", "mode/scythe"), r.tools().stream().map(Cell::icon).toList());
        assertEquals("trellis.hud.tier 3", said(cell(r.tools(), "tier").text()));
        assertEquals("12", said(cell(r.tools(), "mana").text()));
        assertTrue(r.seeds().isEmpty());
        assertTrue(r.tools().stream().noneMatch(Cell::chosen), "no tool in hand");
    }

    @Test
    void chargesAreLitSpentAndSpare() {
        final List<Cell> t = HudRow.of(PLAIN, 0, Mode.SCYTHE, "").tools();
        assertEquals(new Cell("mode/mattock", 1, 3, 0, cell(t, "mode/mattock").text(), false), cell(t, "mode/mattock"));
        assertEquals(2, cell(t, "mode/watering_can").full());
        final Cell scythe = cell(t, "mode/scythe");
        assertEquals(List.of(0, 1, 2), List.of(scythe.full(), scythe.cap(), scythe.spares()), "both it has are spares: its own one is spent");
        assertTrue(scythe.chosen() && !cell(t, "mode/mattock").chosen());
    }

    @Test
    void theNextChargeComesNearerBetweenViews() {
        assertEquals("trellis.hud.seconds 5", said(cell(HudRow.of(PLAIN, 0, null, "").tools(), "mode/mattock").text()));
        assertEquals("trellis.hud.seconds 5", said(cell(HudRow.of(PLAIN, 19, null, "").tools(), "mode/mattock").text()), "a started second is counted whole");
        assertEquals("trellis.hud.seconds 4", said(cell(HudRow.of(PLAIN, 20, null, "").tools(), "mode/mattock").text()));
        assertEquals("trellis.hud.seconds 1", said(cell(HudRow.of(PLAIN, 500, null, "").tools(), "mode/mattock").text()), "due, and the server's word still on its way");
        assertEquals("", said(cell(HudRow.of(PLAIN, 0, null, "").tools(), "mode/watering_can").text()), "none is on its way");
    }

    @Test
    void roundsTheTrowelAndADefenceShowWhereThereAreAny() {
        final List<Cell> t = HudRow.of(view(2, 1, 4, List.of(), true), 0, Mode.TROWEL, "").tools();
        assertEquals("trellis.hud.tier_rounds 3 1 2", said(cell(t, "tier").text()));
        assertEquals("4", said(cell(t, "mode/trowel").text()));
        assertTrue(cell(t, "mode/trowel").chosen());
        assertEquals("trellis.hud.defence", said(cell(t, "defence").text()));
    }

    @Test
    void theHandNamesTheSeedTwoClicksPlant() {
        final GardenView v = view(1, 0, 0, List.of(new Seeds("mypack:ash", false, 0, 3), new Seeds("mypack:dewcap", true, 1, 1), new Seeds("mypack:dewcap", false, 0, 2),
                new Seeds("mypack:gone", false, 0, 0)), false);
        final List<Cell> s = HudRow.of(v, 0, null, "mypack:dewcap").seeds();
        assertEquals(List.of("seed/mypack:dewcap", "bred/mypack:dewcap", "seed/mypack:ash"), s.stream().map(Cell::icon).toList(), "the one planted last, then bred ones; and none of a kind is no cell");
        assertEquals(List.of("trellis.hud.next trellis.species.mypack.dewcap 2", "1", "3"), s.stream().map(c -> said(c.text())).toList());
        assertEquals(List.of(true, false, false), s.stream().map(Cell::chosen).toList(), "a bred one lies in no middle");
        for (final String last : List.of("", "mypack:gone")) assertTrue(HudRow.of(v, 0, null, last).seeds().stream().noneMatch(Cell::chosen), "none is planted by two clicks");
    }

    @Test
    void aKindBredInTwoRoundsIsOneCell() {
        final List<Cell> s = HudRow.of(view(2, 1, 0, List.of(new Seeds("mypack:elder", true, 1, 2), new Seeds("mypack:elder", true, 2, 1), new Seeds("mypack:elder", false, 0, 4)), false), 0, null, "").seeds();
        assertEquals(List.of("3", "4"), s.stream().map(c -> said(c.text())).toList());
    }

    @Test
    void aFullHandIsCutShortAndTheRestCounted() {
        final List<Seeds> hand = IntStream.range(0, HudRow.MOST_SEEDS + 2).mapToObj(i -> new Seeds("mypack:p" + i, false, 0, 3)).toList();
        final List<Cell> s = HudRow.of(view(1, 0, 0, hand, false), 0, null, "").seeds();
        assertEquals(HudRow.MOST_SEEDS + 1, s.size());
        assertEquals("trellis.hud.more 6", said(s.get(HudRow.MOST_SEEDS).text()));
    }

    @Test
    void everyPictureInTheRowHasAStandIn() {
        final HudRow r = HudRow.of(view(2, 1, 4, List.of(), true), 0, null, "");
        for (final Cell c : r.tools()) assertTrue(GardenHud.STAND_INS.containsKey(c.icon()), c.icon());
    }

    @Test
    void aPestsTextureIsFoundByItsModel() {
        assertEquals("mypack:textures/entity/trellis/pest/slug.png", PestLook.file("mypack:grey_slug", "slug").orElseThrow().toString());
        assertEquals("mypack:textures/entity/trellis/pest/grey_slug.png", PestLook.file("mypack:grey_slug", "").orElseThrow().toString(), "a file that names no model goes by its own ID");
        assertTrue(PestLook.file("", "").isEmpty(), "a pest that has not been told its type");
        assertTrue(PestLook.size(Grade.HARD) > PestLook.size(Grade.MEDIUM) && PestLook.size(Grade.MEDIUM) > PestLook.size(Grade.EASY));
    }
}
