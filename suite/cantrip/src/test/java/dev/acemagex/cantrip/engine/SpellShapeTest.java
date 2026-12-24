package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.staff;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.cast.SpellShape;
import dev.acemagex.cantrip.data.DataReader;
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
}
