package dev.acemagex.cantrip.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.cantrip.data.Defs;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Which resistance displays are run, and when [contract 2.11, "Shown as a quale while active"]. */
class ShownTest {

    private static final ResourceLocation FIRE = ResourceLocation.parse("cantrip:fire");
    private static final ResourceLocation ICE = ResourceLocation.parse("cantrip:ice");
    private static final ResourceLocation DARK = ResourceLocation.parse("cantrip:dark");
    private static final List<Defs.ResistanceDisplay> DISPLAYS = List.of(display(FIRE), display(ICE));

    private static Defs.ResistanceDisplay display(final ResourceLocation element) {
        return new Defs.ResistanceDisplay(ResourceLocation.parse("x:" + element.getPath()), element, null);
    }

    private static List<String> due(final Map<ResourceLocation, Integer> now, final Map<ResourceLocation, Integer> before, final boolean afresh, final boolean all) {
        return Shown.due(DISPLAYS, e -> now.getOrDefault(e, 0), before, afresh, all).stream().map(d -> d.display().element().getPath() + " " + d.value()).toList();
    }

    @Test
    void oneThatComesIsShownForWhatIsNotZero() {
        assertEquals(List.of("fire 50"), due(Map.of(FIRE, 50, DARK, 75), Map.of(), true, false), "Dark has no display");
        assertEquals(List.of(), due(Map.of(), Map.of(), true, false), "most creatures cost nothing");
        assertEquals(List.of("fire 50"), due(Map.of(FIRE, 50), Map.of(FIRE, 50), true, false), "again, though it was shown before: the pack's outcome may be another now");
    }

    @Test
    void oneShownBeforeTheFilesChangedIsShownAtZero() {
        assertEquals(List.of("fire 0", "ice 10"), due(Map.of(ICE, 10), Map.of(FIRE, 50), true, false), "or it would say 50 for good");
    }

    @Test
    void aPlayerWhoComesIsShownForEverything() {
        assertEquals(List.of("fire 0", "ice 0"), due(Map.of(), Map.of(), true, true));
    }

    @Test
    void anotherStaffShowsOnlyWhatItChanges() {
        assertEquals(List.of("ice -5"), due(Map.of(FIRE, 50, ICE, -5), Map.of(FIRE, 50), false, true));
        assertEquals(List.of("fire 0"), due(Map.of(), Map.of(FIRE, 50), false, true));
        assertEquals(List.of(), due(Map.of(FIRE, 50), Map.of(FIRE, 50), false, true));
    }

    @Test
    void whatIsKeptIsWhatIsNotZero() {
        assertEquals(Map.of(FIRE, 50), Shown.after(DISPLAYS, e -> e.equals(FIRE) ? 50 : e.equals(DARK) ? 75 : 0), "Dark has no display, so nothing was shown of it");
    }
}
