package dev.acemagex.haftandhelm.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.serialization.JsonOps;
import dev.acemagex.haftandhelm.TestEnv;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Cause;
import dev.acemagex.haftandhelm.data.Tool;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class WearTest {

    private static Tool tool(final Catalog c, final String name) {
        return c.tools().get(ResourceLocation.parse(name));
    }

    private static final Tool PICK = tool(TestEnv.catalog(line -> { }), "my:pick");

    private static double edge(final double... amounts) {
        Wear w = Wear.NONE;
        for (final double a : amounts) w = w.plus(PICK, Map.of("edge", a));
        return w.part("edge").wear();
    }

    @Test
    void wearAddsUpBetweenNewAndTheMost() {
        assertEquals(1.5, edge(1, 0.5));
        assertEquals(30, edge(29, 5));
        assertEquals(30, edge(Double.POSITIVE_INFINITY));
        assertEquals(29, edge(1e9, -1));
        assertEquals(0, edge(1, -5));
        assertEquals(3, edge(3, Double.NaN));
    }

    @Test
    void aStateBeginsAtItsWear() {
        assertEquals("keen", Wear.NONE.state(PICK, "edge").id());
        assertEquals("keen", Wear.NONE.plus(PICK, Map.of("edge", 19.99)).state(PICK, "edge").id());
        assertEquals("dull", Wear.NONE.plus(PICK, Map.of("edge", 20.0)).state(PICK, "edge").id());
        assertEquals("sound", Wear.NONE.plus(PICK, Map.of("edge", 20.0)).state(PICK, "haft").id());
    }

    @Test
    void aPartTheToolLacksIsNotWornAndOneItLostIsKept() {
        assertEquals(Wear.NONE, Wear.NONE.plus(PICK, Map.of("hilt", 3.0, "edge", 0.0)));
        final Wear old = Wear.NONE.with("hilt", new PartWear(3)).plus(PICK, Map.of("edge", 1.0));
        assertEquals(3, old.part("hilt").wear());
    }

    @Test
    void itIsWrittenAndReadAndOddNumbersReadAsNew() {
        final Wear w = Wear.NONE.with("edge", new PartWear(2.25)).with("haft", new PartWear(1));
        assertEquals(w, Wear.CODEC.parse(JsonOps.INSTANCE, Wear.CODEC.encodeStart(JsonOps.INSTANCE, w).getOrThrow()).getOrThrow());
        final ByteBuf wire = Unpooled.buffer();
        Wear.STREAM_CODEC.encode(wire, w);
        assertEquals(w, Wear.STREAM_CODEC.decode(wire));
        assertEquals(0, new PartWear(-3).wear());
        assertEquals(0, new PartWear(Double.NaN).wear());
        assertEquals(0, Wear.CODEC.parse(JsonOps.INSTANCE, TestEnv.json("{'edge':{}}")).getOrThrow().part("edge").wear());
    }

    /** Every cause that fits adds up; one about another tool, or whose condition says no, adds nothing. */
    @Test
    void causesAddUp() {
        final Catalog c = TestEnv.catalog(line -> { },
                "cause/all", "{'format':1,'on':'damage','wear':{'edge':1,'haft':0.5}}",
                "cause/pick", "{'format':1,'on':'damage','tools':'my:pick','wear':{'edge':2}}",
                "cause/axe", "{'format':1,'on':'damage','tools':'my:axe','wear':{'edge':100}}",
                "cause/never", "{'format':1,'on':'damage','when':{'type':'haftandhelm:block_is','block':'minecraft:stone'},'wear':{'edge':1000}}",
                "cause/hit", "{'format':1,'on':'hit','wear':{'edge':10000}}");
        assertEquals(Map.of("edge", 9.0, "haft", 1.5), Cause.amounts(c.causes(Cause.On.DAMAGE), tool(c, "my:pick"), 3, TestEnv.context()));
        assertEquals(Map.of("edge", 101.0, "haft", 0.5), Cause.amounts(c.causes(Cause.On.DAMAGE), tool(c, "my:axe"), 1, TestEnv.context()));
    }
}
