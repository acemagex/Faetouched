package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.faces;
import static dev.acemagex.cantrip.engine.Harness.rl;
import static dev.acemagex.cantrip.engine.Harness.staff;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.Definitions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the workstation says of a staff and of what is worn [contract 3.8], as far as it needs no game. */
class StationRulesTest {

    private static final Definitions DEFS = EngineRulesTest.with(
            "wood", "cantrip_test:w_wide", "{\"format\":1,\"logs\":[\"minecraft:crimson_stem\"],\"bonuses\":["
                    + "{\"scope\":\"tag\",\"tag\":\"cantrip:lightning\",\"stat\":\"cantrip:radius\",\"flat\":1}]}");

    private static List<Integer> reached(final Loadout l) {
        final Harness h = new Harness(DEFS);
        h.loadout(h.caster(), l);
        final List<Optional<ResolvedSpell>> r = IntStream.range(0, Loadout.FACES).mapToObj(i -> h.battle.resolve(h.caster().id, i)).toList();
        return Reach.of(DEFS, l, r).stream().map(Reach::faces).toList();
    }

    @Test
    void aBonusReachesTheFacesWhoseSpellCarriesItsTag() {
        // F1: Sorcery damage, Sorcery range. W1: Fire damage, Ice radius. S1, S2 and S3 are Sorcery; S1 is the Fire one, S3 the Ice one.
        assertEquals(List.of(3, 3, 1, 1), reached(staff(1, "f1", "w1", null, faces("s1", "s2", "s3", "s4"))));
        assertEquals(List.of(0, 0, 0, 0), reached(staff(2, "f1", "w1", null, faces("s5"))), "a bonus that reaches nothing is still listed");
        assertEquals(List.of(), reached(staff(3, faces("s1"))), "no frame and no wood");
    }

    @Test
    void aTagTheGlyphAddsCountsAndAStatTheSpellLacksDoesNot() {
        // W2: Lightning charges, Poison duration. L2 makes S3 a Lightning spell too.
        assertEquals(List.of(0, 0), reached(staff(1, null, "w2", null, faces("s3"))));
        assertEquals(List.of(1, 0), reached(staff(2, null, "w2", null, faces("s3+l2"))));
        // S2 is Lightning and has no radius: the bonus does nothing to it.
        assertEquals(List.of(0), reached(staff(3, null, "w_wide", null, faces("s2"))));
        assertEquals(List.of(1), reached(staff(4, null, "w_wide", null, faces("s2", "s3+l2"))));
    }

    @Test
    void aSpellTwiceOnAStaffIsReachedOnce() {
        assertEquals(List.of(1, 1, 1, 0), reached(staff(1, "f1", "w1", null, faces("s1", "s1"))), "its second face casts nothing");
    }

    @Test
    void whatIsWornIsListedByEffectEachHalfOnce() {
        final List<Curios.Worn> worn = Curios.worn(DEFS, staff(1, null, null, null, List.of(), "o2", "o1", "o1", "r2", "r1", "o3", "gone"));
        assertEquals(List.of(rl("chain"), rl("linger")), worn.stream().map(Curios.Worn::effect).toList());
        assertEquals(List.of(rl("o1"), rl("o2")), worn.get(0).sources());
        assertEquals(List.of(rl("r1"), rl("r2")), worn.get(0).results());
        assertTrue(worn.get(0).whole());
        assertEquals(List.of(), worn.get(1).results());
        assertTrue(!worn.get(1).whole(), "a source with nothing to add to it");
        assertTrue(!Curios.worn(DEFS, staff(1, null, null, null, List.of(), "r3")).get(0).whole(), "a result nothing starts");
    }

    /** The screen's word against the engine's: an effect is whole exactly where the engine makes a trigger of it. */
    @Test
    void anEffectIsWholeExactlyWhereTheEngineMakesIt() {
        final String[] all = {"o1", "o2", "o3", "r1", "r2", "r3", "r4"};
        for (int mask = 0; mask < 1 << all.length; mask++) {
            final List<String> some = new ArrayList<>();
            for (int i = 0; i < all.length; i++) if ((mask >> i & 1) == 1) some.add(all[i]);
            final Loadout l = staff(1, null, null, null, List.of(), some.toArray(String[]::new));
            final Set<ResourceLocation> made = Curios.join(DEFS, l, TestEnv.REREAD).stream().map(Curios.Joined::effect).collect(Collectors.toSet());
            assertEquals(made, Curios.worn(DEFS, l).stream().filter(Curios.Worn::whole).map(Curios.Worn::effect).collect(Collectors.toSet()), some.toString());
        }
    }
}
