package dev.acemagex.haftandhelm.mend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.acemagex.haftandhelm.TestEnv;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Mend;
import dev.acemagex.haftandhelm.data.Symptoms;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.wear.PartWear;
import dev.acemagex.haftandhelm.wear.Wear;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The rules of mending, with no bench and no player. */
class MendingTest {

    private static final Catalog FILES = TestEnv.catalog(line -> { },
            "part/edge", "{'format':1,'name':'Edge','most':40,'can_lose':0.25,'states':[{'id':'keen','name':'keen','from':0},{'id':'worn','name':'worn','from':10,'symptoms':{'mining_speed':0.8}},"
                    + "{'id':'dull','name':'dull','from':20,'symptoms':{'mining_speed':0.5,'damage':0.5}}]}",
            "part/haft", "{'format':1,'name':'Haft','most':8,'states':[{'id':'sound','name':'sound','from':0},{'id':'cracked','name':'cracked','from':5,'symptoms':{'mining_speed':0.5}},"
                    + "{'id':'snapped','name':'snapped','from':8,'symptoms':{'works':false}}]}",
            "mend/whet", "{'format':1,'name':'Whetting','where':'hand','parts':'my:edge','with':'my:stone','to':'worn','takes':20}",
            "mend/regrind", "{'format':1,'name':'Regrinding','where':'bench','parts':'my:edge','with':'my:stone','to':'keen','takes':3,'grinds':0.1,'mark':{'id':'ground','name':'ground'}}",
            "mend/bind", "{'format':1,'name':'Binding','where':'bench','parts':'my:haft','with':'my:stick','to':'cracked','at_least':'snapped','takes':1}");
    private static final Tool PICK = FILES.tools().get(ResourceLocation.parse("my:pick"));

    private static Wear wear(final double edge, final double haft) {
        return Wear.NONE.with("edge", new PartWear(edge, 0, Map.of())).with("haft", new PartWear(haft, 0, Map.of()));
    }

    private static String best(final Wear wear, final Mend.Where where) {
        return Mending.best(FILES, PICK, wear, where, m -> true).map(o -> o.mend().id().getPath() + " " + o.place()).orElse("nothing");
    }

    /** The parts' numbers multiply, and one part that is of no use makes the whole tool so. */
    @Test
    void symptomsAddUp() {
        assertEquals(new Symptoms.Whole(1, 1, 1, true), Symptoms.of(PICK, wear(9, 4)));
        assertEquals(new Symptoms.Whole(0.4, 1, 1, true), Symptoms.of(PICK, wear(10, 5)));
        assertEquals(new Symptoms.Whole(0.25, 0.5, 1, true), Symptoms.of(PICK, wear(20, 5)));
        assertEquals(false, Symptoms.of(PICK, wear(0, 8)).works());
        assertEquals(0.5, new Symptoms.Whole(1, 1, 0.5, true).guards());
        assertEquals(0, new Symptoms.Whole(1, 1, 0.5, false).guards());
    }

    @Test
    void theWorstPartThatNeedsItIsMendedFirst() {
        assertEquals("nothing", best(wear(0, 0), Mend.Where.BENCH));
        assertEquals("regrind edge", best(wear(1, 0), Mend.Where.BENCH));
        assertEquals("nothing", best(wear(10, 0), Mend.Where.HAND));
        assertEquals("whet edge", best(wear(10.1, 0), Mend.Where.HAND));
        // cracked, but the mend is only for a haft that has snapped
        assertEquals("nothing", best(wear(0, 7), Mend.Where.BENCH));
        assertEquals("bind haft", best(wear(39, 8), Mend.Where.BENCH));
        assertEquals("regrind edge", best(wear(40, 8), Mend.Where.BENCH));
    }

    @Test
    void strokesCountUpAndStartAnewForAnotherMend() {
        final Wear wear = wear(30, 8);
        final Mending.Stroke.Going one = assertInstanceOf(Mending.Stroke.Going.class, stroke(wear, Optional.empty(), "my:regrind"));
        assertEquals(1, one.begun().strokes());
        final Mending.Stroke.Going two = assertInstanceOf(Mending.Stroke.Going.class, stroke(wear, Optional.of(one.begun()), "my:regrind"));
        assertEquals(2, two.begun().strokes());
        assertInstanceOf(Mending.Stroke.Done.class, stroke(wear, Optional.of(two.begun()), "my:bind"));
        final Mending.Stroke.Done done = assertInstanceOf(Mending.Stroke.Done.class, stroke(wear, Optional.of(two.begun()), "my:regrind"));
        assertEquals(new PartWear(0, 0.1, Map.of("ground", 1)), done.wear().part("edge"));
        assertEquals(wear.part("haft"), done.wear().part("haft"));
        final Mending.Begun other = new Mending.Begun(ResourceLocation.parse("my:bind"), "haft", 2);
        assertEquals(1, assertInstanceOf(Mending.Stroke.Going.class, stroke(wear, Optional.of(other), "my:regrind")).begun().strokes());
        assertInstanceOf(Mending.Stroke.Nothing.class, stroke(wear(0, 0), Optional.empty(), "my:regrind"));
    }

    private static Mending.Stroke stroke(final Wear wear, final Optional<Mending.Begun> before, final String mend) {
        return Mending.stroke(FILES, PICK, wear, before, m -> m.id().equals(ResourceLocation.parse(mend)));
    }

    /** Less metal makes each state begin sooner, and no more goes than the part may lose. */
    @Test
    void metalLostIsLostForGood() {
        Wear wear = wear(30, 0);
        for (int i = 0; i < 4; i++) wear = Mending.after(PICK, wear, new Mending.Offer(FILES.mends().get(ResourceLocation.parse("my:regrind")), "edge"));
        assertEquals(new PartWear(0, 0.25, Map.of("ground", 4)), wear.part("edge"));
        assertEquals("dull", wear.with("edge", wear.part("edge").wornTo(15)).state(PICK, "edge").id());
        assertEquals("worn", wear.with("edge", wear.part("edge").wornTo(14.9)).state(PICK, "edge").id());
        assertEquals(30, wear.plus(PICK, Map.of("edge", 1000.0)).part("edge").wear());
        final Wear whet = Mending.after(PICK, wear.with("edge", wear.part("edge").wornTo(30)), new Mending.Offer(FILES.mends().get(ResourceLocation.parse("my:whet")), "edge"));
        assertEquals("worn", whet.state(PICK, "edge").id());
        assertEquals(7.5, whet.part("edge").wear());
    }
}
