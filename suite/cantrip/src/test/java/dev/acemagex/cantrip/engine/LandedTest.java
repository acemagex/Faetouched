package dev.acemagex.cantrip.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.cantrip.data.Definitions;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What the arena is told a landing came to, to show it: whom it acts on, never those merely in its way. */
class LandedTest {

    private static String spell(final String cast) {
        return ("{'format':1,'tags':[],'damage_types':[],'stats':{'range':20,'max_charges':99,'recovery':0},'recharge':'cantrip_test:heavy','cast':" + cast + "}").replace('\'', '"');
    }

    private static final String HURT = "'on_hit':[{'piece':'cantrip:damage','element':'cantrip:fire','amount':1}]";

    private static final Definitions DEFS = EngineRulesTest.with(
            "spell", "cantrip_test:foes", spell("{'piece':'cantrip:line','who':'enemies'," + HURT + "}"),
            "spell", "cantrip_test:dart", spell("{'piece':'cantrip:bolt'," + HURT + "}"),
            "spell", "cantrip_test:blast", spell("{'piece':'cantrip:burst','radius':3," + HURT + "}"),
            "spell", "cantrip_test:arcs", spell("{'piece':'cantrip:bolt','on_hit':[{'piece':'cantrip:chain','targets':3,'range':4," + HURT + "}]}"),
            "spell", "cantrip_test:hop", spell("{'piece':'cantrip:blink','range':4}"));

    private final Harness h = new Harness(DEFS);
    private final Harness.Stand caster = h.caster();

    private List<String> cast(final String spell) {
        h.loadout(caster, Harness.staff(1, Harness.faces(spell)));
        assertEquals(Battle.CastResult.CAST, h.battle.cast(caster, 0));
        return h.pens.landed;
    }

    @Test
    void aLineIsShownOnWhomItActsOn() {
        h.player("friend", true, new Vec3(3, 0, 0));
        h.enemy("near", 20, 0, null, new Vec3(5, 0, 0));
        h.enemy("far", 20, 0, null, new Vec3(8, 0, 0));
        assertEquals(List.of("LINE near far"), cast("foes"));
    }

    @Test
    void aLineThatActsOnNobodyIsShownAtItsEnd() {
        h.player("friend", true, new Vec3(3, 0, 0));
        final Harness.Stand e = h.enemy("beyond", 20, 0, null, new Vec3(30, 0, 0));
        assertEquals(List.of("LINE at 20"), cast("foes"));
        assertEquals(20, e.health, "a control: it is out of the line's reach");
    }

    @Test
    void aBoltIsShownWhereItStrikes() {
        h.enemy("near", 20, 0, null, new Vec3(5, 0, 0));
        assertEquals(List.of("BOLT near"), cast("dart"));
    }

    /** A burst is shown as it goes off, which is before anyone knows whom it reaches. */
    @Test
    void aBurstIsNotShownAgain() {
        h.enemy("near", 20, 0, null, new Vec3(5, 0, 0));
        assertEquals(List.of(), cast("blast"));
    }

    @Test
    void aChainIsShownOnEachFurtherCreature() {
        h.enemy("one", 20, 0, null, new Vec3(5, 0, 0));
        h.enemy("two", 20, 0, null, new Vec3(8, 0, 0));
        h.enemy("three", 20, 0, null, new Vec3(11, 0, 0));
        assertEquals(List.of("BOLT one", "LINE two", "LINE three"), cast("arcs"));
    }

    @Test
    void aBlinkIsShownOnItsCaster() {
        assertEquals(List.of("LINE caster"), cast("hop"));
    }
}
