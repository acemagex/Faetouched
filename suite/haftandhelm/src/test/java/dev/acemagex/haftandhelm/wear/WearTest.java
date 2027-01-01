package dev.acemagex.haftandhelm.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import dev.acemagex.haftandhelm.TestEnv;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Cause;
import dev.acemagex.haftandhelm.data.Symptoms;
import dev.acemagex.haftandhelm.data.Tool;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class WearTest {

    private static PartWear worn(final double wear) {
        return new PartWear(wear, 0, Map.of());
    }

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

    /** So a part mended to new, or taken off, leaves no trace that would keep two like stacks apart. */
    @Test
    void aPartAsNewIsNotKept() {
        final Wear worn = Wear.NONE.with("edge", worn(3)).with("haft", worn(0));
        assertEquals(Map.of("edge", worn(3)), worn.parts());
        assertEquals(Wear.NONE, worn.without("edge"));
        assertEquals(Wear.NONE, worn.without("edge").without("gone"));
    }

    @Test
    void aStateBeginsAtItsWear() {
        assertEquals("keen", Wear.NONE.state(PICK, "edge").id());
        assertEquals("keen", Wear.NONE.plus(PICK, Map.of("edge", 19.99)).state(PICK, "edge").id());
        assertEquals("dull", Wear.NONE.plus(PICK, Map.of("edge", 20.0)).state(PICK, "edge").id());
        assertEquals("sound", Wear.NONE.plus(PICK, Map.of("edge", 20.0)).state(PICK, "haft").id());
    }

    /** The same thousand uses each time, by the seed. */
    @Test
    void aPartSlipsAsOftenAsItsChanceSays() {
        final Tool loose = tool(TestEnv.catalog(line -> { }, "part/edge", "{'format':1,'name':'Edge','most':30,'states':[{'id':'keen','name':'keen','from':0,'symptoms':{'slips':{'chance':0.25,'to':'dull'}}},{'id':'dull','name':'dull','from':20}]}"), "my:pick");
        final RandomSource random = RandomSource.create(7);
        int slips = 0;
        for (int i = 0; i < 1000; i++) if (Effects.slipped(loose, Wear.NONE, Wear.NONE, random).part("edge").wear() == 20) slips++;
        assertEquals(250, slips, 50);
    }

    @Test
    void aPartTheToolLacksIsNotWornAndOneItLostIsKept() {
        assertEquals(Wear.NONE, Wear.NONE.plus(PICK, Map.of("hilt", 3.0, "edge", 0.0)));
        final Wear old = Wear.NONE.with("hilt", worn(3)).plus(PICK, Map.of("edge", 1.0));
        assertEquals(3, old.part("hilt").wear());
    }

    @Test
    void itIsWrittenAndReadAndOddNumbersReadAsNew() {
        final Wear w = Wear.NONE.with("edge", worn(2.25)).with("haft", worn(1));
        assertEquals(w, Wear.CODEC.parse(JsonOps.INSTANCE, Wear.CODEC.encodeStart(JsonOps.INSTANCE, w).getOrThrow()).getOrThrow());
        final ByteBuf wire = Unpooled.buffer();
        Wear.STREAM_CODEC.encode(wire, w);
        assertEquals(w, Wear.STREAM_CODEC.decode(wire));
        assertEquals(0, worn(-3).wear());
        assertEquals(0, worn(Double.NaN).wear());
        assertEquals(0, Wear.CODEC.parse(JsonOps.INSTANCE, TestEnv.json("{'edge':{}}")).getOrThrow().part("edge").wear());
    }

    @Test
    void aPieceIsGoneOnlyWhileThePartThatHeldItHasLetGo() {
        final Catalog c = TestEnv.catalog(line -> { },
                "part/joint", "{'format':1,'name':'Joint','most':20,'states':[{'id':'tight','name':'tight','from':0},{'id':'off','name':'off','from':10,'symptoms':{'works':false,"
                        + "'flies':{'piece':'top','shows':'my:head','back_to':'tight'}}}]}",
                "part/pin", "{'format':1,'name':'Pin','most':20,'states':[{'id':'in','name':'in','from':0},{'id':'out','name':'out','from':10,'symptoms':{'flies':{'shows':'my:wedge','back_to':'in'}}}]}",
                "tool/bow", "{'format':1,'items':'my:bow','parts':{'head':'my:joint','pin':'my:pin'}}");
        final Tool bow = tool(c, "my:bow");
        assertEquals(Set.of(), Symptoms.gone(bow, Wear.NONE.with("head", worn(9))));
        assertEquals(Set.of("top"), Symptoms.gone(bow, Wear.NONE.with("head", worn(10))));
        assertEquals(Set.of(), Symptoms.gone(bow, Wear.NONE.with("pin", worn(10))));
    }

    /** What is saved must also fit what is sent, or a client could never be shown the stack; and what cannot be read is as new. */
    @Test
    void oddDataNeverCostsTheTool() {
        final Map<String, PartWear> many = new HashMap<>(Map.of("x".repeat(65), worn(1)));
        for (int i = 0; i < 100; i++) many.put("place" + i, worn(1));
        final Wear w = new Wear(many);
        assertEquals(64, w.parts().size());
        final ByteBuf wire = Unpooled.buffer();
        Wear.STREAM_CODEC.encode(wire, w);
        assertEquals(w, Wear.STREAM_CODEC.decode(wire));
        assertEquals(Wear.NONE, Wear.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("much")).getOrThrow());
        final Wear half = Wear.CODEC.parse(JsonOps.INSTANCE, TestEnv.json("{'edge':{'wear':'much'},'haft':{'wear':2}}")).getOrThrow();
        assertEquals(0, half.part("edge").wear());
        assertEquals(2, half.part("haft").wear());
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

    /** A part that lasts half as long again wears by two thirds; what dries or mends does so as on any, and a part nothing is said of is plain. */
    @Test
    void aPartThatLastsLongerWearsLess() {
        final Map<String, Double> amounts = Map.of("edge", 3.0, "head", 3.0, "haft", 3.0, "lining", -3.0);
        assertEquals(Map.of("edge", 2.0, "head", 4.0, "haft", 3.0, "lining", -3.0), Cause.lasting(amounts, Map.of("edge", 1.5, "head", 0.75, "lining", 2.0, "sleeve", 2.0)));
        assertEquals(amounts, Cause.lasting(amounts, Map.of()));
    }
}
