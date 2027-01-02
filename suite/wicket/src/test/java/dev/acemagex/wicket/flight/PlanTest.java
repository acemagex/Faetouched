package dev.acemagex.wicket.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PlanTest {

    private static final String WAY = "{\"keys\": [[0, 1, 2, 3, 180, 0], [4]], \"melts\": 1, \"opens\": [0, 1]}";

    private static String plan(final int reach, final String brief) {
        return "{\"about\": \"\", \"reach\": " + reach + ", \"gate\": {\"from\": [4, 113, 22], \"to\": [-4, 101, 20], \"of\": [\"minecraft:dark_oak_fence\"]}, \"long\": " + WAY + ", \"short\": " + brief + "}";
    }

    @Test
    void readsWhatPeopleWrite() {
        final Plan p = Plan.read(plan(13, WAY.replace("\"melts\": 1", "\"melts\": 1, \"needs\": 5")));
        assertEquals(new Plan.Gate(-4, 101, 20, 4, 113, 22, Set.of("minecraft:dark_oak_fence"), Map.of()), p.gate(), "whichever corner comes first");
        assertEquals(4, p.full().seconds());
        assertEquals(13, p.full().needs(), "all of the land where nothing is said");
        assertEquals(5, p.brief().needs());
        assertEquals(3, Plan.read(plan(3, WAY.replace("\"melts\": 1", "\"melts\": 1, \"needs\": 5"))).brief().needs(), "there is no more than all of it");
    }

    @Test
    void readsTheMoonAndTheMist() {
        assertNull(Plan.read(plan(13, WAY)).moon(), "a castle may have none");
        assertEquals(0, Plan.read(plan(13, WAY)).roam());
        final Plan p = Plan.read(plan(13, WAY).replace("\"reach\"", "\"roam\": 100, \"moon\": {\"at\": [1, 2, 3], \"radius\": 4, \"shines\": [[5, \"93A2EC\", 0.5]]}, \"reach\""));
        assertEquals(100, p.roam());
        assertEquals(Double.NEGATIVE_INFINITY, p.deep(), "one falls to the end of the world");
        assertEquals(12, Plan.read(plan(13, WAY).replace("\"reach\"", "\"deep\": 12, \"reach\"")).deep());
        assertEquals(new Plan.Moon(1, 2, 3, 4, List.of(new Plan.Shine(5, 0x93A2EC, 0.5))), p.moon());
    }

    @Test
    void readsTheSky() {
        assertNull(Plan.read(plan(13, WAY)).sky(), "then it is the game's own");
        final String s = plan(13, WAY).replace("\"reach\"", "\"sky\": {\"clouds\": 24, \"colour\": \"081048\", \"light\": 0.2, \"mist\": \"26438F\"}, \"reach\"");
        assertEquals(new Plan.Sky(24, 0x081048, 0.2, 0x26438F), Plan.read(s).sky());
        for (final String wrong : new String[] {s.replace("0.2", "1.5"), s.replace("0.2", "-1"), s.replace("081048", "blue"), s.replace("\"clouds\": 24, ", "")}) assertThrows(IllegalArgumentException.class, () -> Plan.read(wrong), wrong);
    }

    @Test
    void readsTheModsItIsBuiltWith() {
        assertEquals(List.of(), Plan.read(plan(13, WAY)).mods());
        assertEquals(List.of("create", "a_mod"), Plan.read(plan(13, WAY).replace("\"reach\"", "\"mods\": [\"create\", \"a_mod\"], \"reach\"")).mods());
    }

    @Test
    void readsWhereOneArrives() {
        final Plan once = Plan.read(plan(13, WAY)), now = Plan.read(plan(13, WAY).replace("\"reach\"", "\"arrives\": [0.5, 101, 6], \"reach\""));
        assertEquals(new Vec3(0.5, 101, 4.5), once.arrives(), "a castle that says nothing was saved when everybody came to stand there");
        assertEquals(new Vec3(0.5, 101, 6), now.arrives());
        assertEquals(5, once.away(3.5, 8.5), 1e-9, "and the mist is counted from there");
        assertEquals(5, now.away(3.5, 10), 1e-9);
    }

    @Test
    void readsWhatTheGateBecomes() {
        final String s = plan(13, WAY).replace("\"of\"", "\"rests\": {\"a:lamp[lit=true]\": \"a:lamp_out\"}, \"of\"");
        assertEquals(Map.of("a:lamp[lit=true]", "a:lamp_out"), Plan.read(s.replace("minecraft:dark_oak_fence", "a:lamp")).gate().rests());
        assertThrows(IllegalArgumentException.class, () -> Plan.read(s), "no part of the gate");
        // or nobody could tell the gate shut again
        assertThrows(IllegalArgumentException.class, () -> Plan.read(s.replace("minecraft:dark_oak_fence\"", "a:lamp\", \"a:lamp_out\"")));
        assertThrows(IllegalArgumentException.class, () -> Plan.read(s.replace("minecraft:dark_oak_fence\"", "a:lamp\", \"a:light\"").replace("lamp_out\"}", "lamp_out\", \"a:light\": \"a:lamp_out\"}")));
    }

    /** Whatever is wrong with it, the caller can say so and take Wicket's own castle. */
    @Test
    void saysWhatIsWrong() {
        for (final String s : new String[] {"", "[]", "{}", "{\"reach\": 13}", plan(0, WAY), plan(24, WAY), plan(13, "{}"), plan(13, "5"), plan(13, WAY.replace("[4]", "[\"four\"]")), plan(13, WAY.replace("[0, 1]", "[0]")), plan(13, WAY).replace("\"reach\"", "\"arrives\": [0.5, 101], \"reach\"")}) {
            assertThrows(IllegalArgumentException.class, () -> Plan.read(s), s);
        }
    }

    /** By the game's own rule for what a player is sent. */
    @Test
    void theDistanceHoldsAllOfTheLandAndNotMuchMore() {
        for (int reach = 1; reach <= 23; reach++) {
            final int d = Plan.read(plan(reach, WAY)).distance();
            for (int x = -reach; x < reach; x++) {
                for (int z = -reach; z < reach; z++) assertTrue(ChunkTrackingView.isWithinDistance(0, 0, d, x, z, true), reach + ": " + x + ", " + z);
            }
            assertTrue(d <= reach * 1.45 + 1, reach + ": " + d);
        }
    }
}
