package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.staff;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.cast.SpellShape;
import dev.acemagex.cantrip.data.DataReader;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What the hand is told of a spell is what its first piece goes by, whatever the file leaves out or however high it writes. */
class SpellShapeTest {

    /** A caster who bears the one spell written here, which the reader takes. */
    private static final class Bearer {
        final Harness h;
        final Harness.Stand caster;

        Bearer(final String stats, final String cast) {
            final var files = TestEnv.sliceFiles();
            TestEnv.put(files, "spell", "cantrip_test:only", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{" + stats + "},\"recharge\":\"cantrip_test:heavy\",\"cast\":" + cast + "}");
            final DataReader.Result r = DataReader.read(files, TestEnv.env());
            assertTrue(r.definitions().refused().isEmpty(), String.join("\n", r.definitions().refused()));
            h = new Harness(r.definitions());
            caster = h.caster();
            h.loadout(caster, staff(1, Harness.faces("only")));
        }

        SpellShape shape() {
            return SpellShape.of(h.battle.resolve(caster.id, 0).orElseThrow());
        }
    }

    @Test
    void aBlinkThatSaysNoRangeIsShownAsFarAsItGoes() {
        final Bearer b = new Bearer("\"max_charges\":3", "{\"piece\":\"cantrip:blink\"}");
        final Vec3 from = b.caster.pos;
        assertEquals(Battle.CastResult.CAST, b.h.battle.cast(b.caster, 0));
        assertEquals(b.caster.pos.distanceTo(from), b.shape().range(), 0.001);
    }

    @Test
    void aNumberPastWhatAnIntHoldsStopsNothing() {
        final Bearer b = new Bearer("\"damage\":1,\"range\":20,\"max_charges\":3000000000,\"cooldown\":3000000000,\"recovery\":1e300,\"num_projectiles\":1",
                "{\"piece\":\"cantrip:line\",\"on_hit\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:fire\"}]}");
        assertEquals(Integer.MAX_VALUE, b.h.battle.resolve(b.caster.id, 0).orElseThrow().whole(StatDef.MAX_CHARGES, 1));
        assertEquals(Battle.CastResult.CAST, b.h.battle.cast(b.caster, 0));
        b.h.battle.present(b.caster.id);
        b.h.run(5);
        assertEquals(1, b.h.books.get(b.caster.id).state(Harness.rl("only")).spent());
        assertEquals(Battle.CastResult.RECOVERY, b.h.battle.cast(b.caster, 0));
    }

    private static final String BOLTS = "{\"piece\":\"cantrip:bolt\",\"on_hit\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:fire\"}]}";

    @Test
    void aVolleyHasNoMoreBoltsThanTheSettingsLet() {
        final int most = Settings.DEFAULTS.boltCap();
        final Bearer b = new Bearer("\"damage\":1,\"max_charges\":3,\"num_projectiles\":" + most, BOLTS);
        assertEquals(most, b.shape().count());
        assertEquals(Battle.CastResult.CAST, b.h.battle.cast(b.caster, 0));
        assertEquals(most, b.h.pens.bolts);
        assertEquals(0, b.h.battle.instruments().drops(Instruments.Drop.BOLT_CAP), "as many as may be are not too many");
        final Bearer more = new Bearer("\"damage\":1,\"max_charges\":3,\"num_projectiles\":" + (most + 1), BOLTS);
        assertEquals(most, more.shape().count(), "and the hand is told of no more");
        assertEquals(Battle.CastResult.CAST, more.h.battle.cast(more.caster, 0));
        assertEquals(most, more.h.pens.bolts);
        assertEquals(1, more.h.battle.instruments().drops(Instruments.Drop.BOLT_CAP), "a volley cut short is counted, once");
        final Bearer few = new Bearer("\"damage\":1,\"max_charges\":3,\"num_projectiles\":" + most, BOLTS);
        few.h.settings = Settings.DEFAULTS.withBoltCap(2);
        assertEquals(Battle.CastResult.CAST, few.h.battle.cast(few.caster, 0));
        assertEquals(2, few.h.pens.bolts, "the number is the settings', not the code's");
    }

    @Test
    void aSummonWithNoPlaceIsTriedNoOftenerThanSummonsMayStand() {
        final Bearer b = new Bearer("\"max_charges\":3,\"num_summons\":5000", "{\"piece\":\"cantrip:summon\",\"entity\":\"minecraft:wolf\",\"element\":\"cantrip:physical\"}");
        b.h.pens.noPlace = true;
        assertEquals(Battle.CastResult.CAST, b.h.battle.cast(b.caster, 0));
        final int cap = Settings.DEFAULTS.summonCap();
        assertEquals(cap + 1, b.h.pens.tries);
        b.h.pens.noPlace = false;
        b.h.run(20);
        assertEquals(Battle.CastResult.CAST, b.h.battle.cast(b.caster, 0));
        assertEquals(cap, b.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).count(), "a control: with a place, as many as may stand");
        assertEquals(1, b.h.battle.instruments().drops(Instruments.Drop.SUMMON_CAP), "and the next is refused, and told");
    }

    @Test
    void aStatReachesNoFurtherThanASettingMayBeWritten() {
        final String high = "\"damage\":1,\"max_charges\":3,\"range\":1e9,\"radius\":1e9,\"speed\":1e9,\"knockback\":1e9";
        final String hit = "[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:fire\"}]";
        final Bearer zone = new Bearer(high, "{\"piece\":\"cantrip:zone\",\"who\":\"all\",\"each_pulse\":" + hit + "}");
        final Harness.Stand near = zone.h.enemy("near", 100, 0, null, new Vec3(30, 0, 0));
        final Harness.Stand far = zone.h.enemy("far", 100, 0, null, new Vec3(80, 0, 0));
        final List<Double> made = new ArrayList<>();
        zone.h.battle.onArea(z -> made.add(z.radius()));
        assertEquals(Battle.CastResult.CAST, zone.h.battle.cast(zone.caster, 0));
        zone.h.run(25);
        assertEquals(List.of(32.0), made);
        assertTrue(near.taken > 0, "a control: it does reach");
        assertEquals(0, far.taken);
        assertEquals(32, zone.shape().radius());
        assertEquals(List.of(SpellShape.Kind.ZONE, false), List.of(zone.shape().kind(), zone.shape().surface()), "a zone needs no ground");
        final SpellShape pool = new Bearer(high, "{\"piece\":\"cantrip:pool\",\"each_pulse\":" + hit + "}").shape();
        assertEquals(List.of(SpellShape.Kind.POOL, true, 32F, 256F), List.of(pool.kind(), pool.surface(), pool.radius(), pool.range()));
        assertEquals(256, zone.shape().range(), "and the hand is told of no more");
        final Bearer line = new Bearer(high, "{\"piece\":\"cantrip:line\",\"on_hit\":" + hit + "}");
        final Harness.Stand first = line.h.enemy("first", 100, 0, null, new Vec3(10, 0, 0));
        final Harness.Stand past = line.h.enemy("past", 100, 0, null, new Vec3(300, 0, 0));
        assertEquals(Battle.CastResult.CAST, line.h.battle.cast(line.caster, 0));
        assertEquals(0, past.taken);
        assertTrue(first.pushes.get(0).startsWith("16.0 from "), first.pushes.toString());
        assertEquals(10, new Bearer(high, BOLTS).shape().speed());
        final Bearer pull = new Bearer(high.replace("\"knockback\":", "\"knockback\":-"), "{\"piece\":\"cantrip:line\",\"on_hit\":" + hit + "}");
        final Harness.Stand pulled = pull.h.enemy("pulled", 100, 0, null, new Vec3(10, 0, 0));
        assertEquals(Battle.CastResult.CAST, pull.h.battle.cast(pull.caster, 0));
        assertTrue(pulled.pushes.get(0).startsWith("-16.0 from "), "and a pull no harder than a push: " + pulled.pushes);
        final Bearer blink = new Bearer(high, "{\"piece\":\"cantrip:blink\"}");
        final Vec3 from = blink.caster.pos;
        assertEquals(Battle.CastResult.CAST, blink.h.battle.cast(blink.caster, 0));
        assertEquals(128, blink.caster.pos.distanceTo(from), 0.001, "a blink may write less than the others");
        assertEquals(128, blink.shape().range());
    }

    @Test
    void wardsUponWardsNeverTurnIntoNone() {
        final Statuses s = new Harness(new Bearer("\"max_charges\":3", BOLTS).h.defs).battle.statuses();
        final java.util.UUID who = new java.util.UUID(0, 9);
        assertEquals(2_000_000_000, s.addWards(who, 2_000_000_000, OptionalInt.empty()));
        assertEquals(Integer.MAX_VALUE - 2_000_000_000, s.addWards(who, 2_000_000_000, OptionalInt.empty()));
        assertEquals(Integer.MAX_VALUE, s.wards(who));
        assertTrue(s.spendWard(who));
    }

    @Test
    void aStreamsLongTimeAndItsLongWaitsAddUpToNoShortOne() {
        final Bearer b = new Bearer("\"damage\":1,\"range\":20,\"max_charges\":3,\"cast_time\":3000000000,\"pulse\":10,\"cooldown\":3000000000,\"recovery\":3000000000",
                "{\"piece\":\"cantrip:line\",\"on_hit\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:fire\"}]},\"channel\":\"stream\"");
        final long now = b.h.tick;
        assertEquals(Battle.CastResult.CAST, b.h.battle.open(b.caster, 0, true).result());
        assertEquals(now + Integer.MAX_VALUE, b.h.tempos.get(b.caster.id).recoveryUntil());
        assertEquals(now + Integer.MAX_VALUE, b.h.books.get(b.caster.id).state(Harness.rl("only")).readyAt());
    }
}
