package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.handandhearth.data.Saved;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

/** A station saved and read back at any moment goes on as if nobody had saved it. */
class SavedTest {

    @Test
    void savedAndReadBackItIsTheSame() {
        for (int seed = 0; seed < 500; seed++) {
            final Drawn d = new Drawn(seed);
            final Engine<String> engine = new Engine<>(d.station, d.processes);
            State whole = d.state;
            State kept = d.state;
            for (int i = 0; i < 6; i++) {
                final int ticks = d.upTo(300);
                whole = engine.run(whole, ticks, d.alone).state();
                kept = engine.run(Saved.STATE.parse(NbtOps.INSTANCE, Saved.STATE.encodeStart(NbtOps.INSTANCE, kept).getOrThrow()).getOrThrow(), ticks, d.alone).state();
                assertEquals(whole, kept, "seed " + seed + ", part " + i);
            }
        }
    }

    @Test
    void aBrokenSaveIsAnErrorAndNoEndlessList() {
        final String good = "{ \"clock\": \"game\", \"at\": 5, \"looked\": 5, \"slots\": 2, \"works\": [{ \"slot\": 1, \"work\": { \"process\": \"a:b\", \"stage\": \"c\" } }] }";
        final State s = Saved.STATE.parse(JsonOps.INSTANCE, JsonParser.parseString(good)).getOrThrow();
        assertEquals(2, s.slots().size());
        assertTrue(s.slots().get(0).isEmpty() && s.slots().get(1).isPresent());
        for (final String[] change : new String[][] {{"\"slots\": 2", "\"slots\": 1000000000"}, {"\"slot\": 1", "\"slot\": -1"}, {"\"slot\": 1", "\"slot\": 1000000000"}, {"\"at\": 5, ", ""}, {"\"at\": 5", "\"alone\": -5, \"at\": 5"}}) {
            assertTrue(Saved.STATE.parse(JsonOps.INSTANCE, JsonParser.parseString(good.replace(change[0], change[1]))).isError(), change[1]);
        }
        // work beyond the slots it says it has is not lost
        assertEquals(2, Saved.STATE.parse(JsonOps.INSTANCE, JsonParser.parseString(good.replace("\"slots\": 2", "\"slots\": 0"))).getOrThrow().slots().size());
    }
}
