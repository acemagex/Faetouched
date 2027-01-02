package dev.acemagex.effluvia.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.DefinitionReader;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.FileText;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.PackFiles;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.engine.Gas;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The files on their way to a client, and what its pages say of them. */
class PagesTest {

    private static final Names IDS = new Names() {
        @Override
        public Component block(final String ref) {
            return Component.literal(ref);
        }

        @Override
        public Component fluid(final String ref) {
            return Component.literal(ref);
        }

        @Override
        public Component item(final String id) {
            return Component.literal(id);
        }

        @Override
        public Component effect(final String id) {
            return Component.literal(id);
        }
    };

    private static PackFiles pack;
    private static JsonObject lang;

    @BeforeAll
    static void read() throws IOException {
        pack = PackFiles.read();
        try (Reader r = new InputStreamReader(Objects.requireNonNull(PagesTest.class.getResourceAsStream("/assets/effluvia/lang/en_us.json")), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(r).getAsJsonObject();
        }
    }

    // --- The way to the client ---

    @Test
    void aClientReadsWhatTheServerRead() {
        final String text = FileText.write(pack.files(), Set.of());
        assertEquals(pack.loaded().definitions(), DefinitionReader.read(FileText.read(text), Map.of(), pack.names()).definitions());
        assertTrue(text.length() < 64 * 1024, "Heddle asks for less than 64 KiB: " + text.length());
    }

    @Test
    void aFileLeftOutIsNotSent() {
        final String gone = pack.loaded().definitions().reactions().getFirst().id();
        final Map<String, ?> sent = FileText.read(FileText.write(pack.files(), Set.of("reaction " + gone))).get("reaction");
        assertFalse(sent.containsKey(gone));
        assertEquals(pack.files().get("reaction").size() - 1, sent.size());
    }

    // --- The pages ---

    @Test
    void everyPageOfThePackHasItsWords() {
        final Definitions d = pack.loaded().definitions();
        d.gases().forEach(g -> GasPage.of(g, d, IDS).forEach(PagesTest::known));
        d.reactions().forEach(r -> ReactionPage.of(r, d, IDS).notes().forEach(PagesTest::known));
        for (final Condition c : Condition.values()) {
            if (c != Condition.ALWAYS) {
                known(Notes.when(List.of(c)));
            }
        }
    }

    private static void known(final Component line) {
        if (line.getContents() instanceof final TranslatableContents t) {
            assertTrue(lang.has(t.getKey()), "no words for " + t.getKey());
            assertEquals(t.getArgs().length, lang.get(t.getKey()).getAsString().replace("%%", "").split("%s", -1).length - 1, t.getKey());
            Stream.of(t.getArgs()).filter(Component.class::isInstance).forEach(a -> known((Component) a));
        }
        line.getSiblings().forEach(PagesTest::known);
    }

    @Test
    void aGasSaysWhatItDoesAndWhoKnowsIt() {
        final Definitions d = new Definitions(List.of(gas("t:a", true, null), gas("t:b", false, "t:fluid")), List.of(),
                List.of(new Definitions.Intake("t:i", "t:b", "t:ice", 5, List.of(Condition.SNOWY)), new Definitions.Intake("t:j", "t:b", "t:rock", 5, List.of(Condition.ALWAYS))),
                List.of(new Definitions.Sensor("t:s", "t:plant", Set.of("t:b"), List.of("up"), 1, 1, 0, 20, null)),
                List.of(new Definitions.Mask("t:m", "t:beak", Set.of("t:b"))), List.of(new Definitions.Detector("t:d", "t:lamp", Map.of("t:b", "blue"))), List.of(),
                List.of(new Definitions.Emission("t:e", "t:rot", "t:b", 1, 1, null, 1)));
        assertEquals(List.of("rises", "gives t:slow 2 4", "hurts 1.5 0.5"), said(GasPage.of(d.gases().get(0), d, IDS)));
        assertEquals(List.of("sinks", "settles t:fluid 3", "gives t:slow 2 4", "hurts 1.5 0.5", "mask t:beak", "detector t:lamp", "sensor t:plant",
                "emission t:rot", "intake t:ice when when.snowy", "intake t:rock"), said(GasPage.of(d.gases().get(1), d, IDS)));
    }

    private static GasFile gas(final String id, final boolean rising, final String settles) {
        return new GasFile(id, id + "_cloud", id, new Gas(id, rising, 1, 1, 0, Gas.NO_CEILING, Map.of(), settles == null ? 0 : 60), settles,
                List.of(new GasFile.Potion("t:slow", 4, 1), new GasFile.Damage("t:burn", 1.5, 10)));
    }

    @Test
    void amountsAreThoseOfOneFiring() {
        final ReactionPage some = page(1, 3, 2, new Reaction.MakeGas("t:b", 0, 0, false, false));
        assertEquals(List.of(375, 250, 375), List.of(some.gasMb(), some.otherMb(), some.madeMb()));
        assertEquals(125, page(1, 3, 2, new Reaction.MakeGas("t:b", 1, 0, false, false)).madeMb());
        assertEquals(375, page(1, 3, 2, new Reaction.MakeGas("t:b", 5, 0, false, false)).madeMb(), "never more than was used");
        assertEquals(125, page(1, 3, 2, new Reaction.MakeGas("t:b", 0, 0.5, false, false)).madeMb(), "rounded down");
        final ReactionPage all = page(4, Reaction.ALL, 0, new Reaction.MakeGas("t:b", 0, 0.5, false, false));
        assertEquals(List.of(1000, 125, 500), List.of(all.gasMb(), all.otherMb(), all.madeMb()));
        assertEquals(List.of("beside t:b", "needs 4", "chance 12.5", "uses_all", "other_stays"), said(all.notes()));
    }

    @Test
    void whatIsUsedUpToIsTold() {
        assertEquals(List.of("beside t:b", "chance 12.5", "uses_up_to 3 1", "neighbour_becomes"), said(page(1, 3, 1, new Reaction.PutBlock("t:stone", true)).notes()));
        assertEquals("uses_up_to 3 2", said(page(2, 3, 1, new Reaction.PutBlock("t:stone", true)).notes()).get(2));
        assertEquals(List.of("beside t:b", "chance 12.5", "neighbour_becomes"), said(page(3, 3, 1, new Reaction.PutBlock("t:stone", true)).notes()), "always the same amount");
    }

    /** The slot shows what a firing uses at most, and one layer sets it off all the same. */
    @Test
    void aLittleOfTheOtherGasIsToldToBeEnough() {
        assertEquals(List.of("beside t:b", "chance 12.5", "other_up_to 4"), said(page(1, 1, 4, new Reaction.MakeGas("t:b", 0, 0, false, false)).notes()));
        assertFalse(said(ReactionPage.of(beside(4, new Reaction.OfBlock("t:rock", Map.of(), false)), two(), IDS).notes()).contains("other_up_to 4"), "a block is no gas");
    }

    @Test
    void waterThatDriesUpIsTold() {
        assertEquals(List.of("neighbour_becomes", "water_dries"), lastTwo(new Reaction.PutFluid("minecraft:water", true)));
        assertEquals(List.of("chance 12.5", "neighbour_becomes"), lastTwo(new Reaction.PutFluid("t:fluid", true)));
        assertEquals(List.of("chance 12.5", "gas_becomes"), lastTwo(new Reaction.PutFluid("minecraft:water", false)), "only a neighbour dries up");
    }

    private static List<String> lastTwo(final Reaction.Result result) {
        final List<String> all = said(page(1, 1, 1, result).notes());
        return all.subList(all.size() - 2, all.size());
    }

    @Test
    void aCropSaysTheLightItNeeds() {
        final Reaction.Partner crop = new Reaction.OfBlock("t:crop", Map.of(), true);
        assertEquals("beside growing t:crop 9", said(ReactionPage.of(beside(0, crop), two(), IDS).notes()).getFirst());
    }

    @Test
    void gasThatAppearsAtTheNeighbourIsTold() {
        assertEquals(List.of("beside t:b", "chance 12.5"), said(page(1, 1, 1, new Reaction.MakeGas("t:b", 0, 0, false, false)).notes()));
        assertEquals(List.of("beside t:b", "chance 12.5", "gas_at_partner"), said(page(1, 1, 1, new Reaction.MakeGas("t:b", 0, 0, true, false)).notes()));
        assertEquals(List.of("beside t:b", "chance 12.5", "gas_at_partner", "gas_flips"), said(page(1, 1, 1, new Reaction.MakeGas("t:b", 0, 0, true, true)).notes()));
    }

    @Test
    void aGasAmongBlocksSaysItsAmount() {
        final Reaction.Partner gas = new Reaction.OfGas("t:b");
        final Reaction.Partner rock = new Reaction.OfBlock("t:rock", Map.of(), false);
        assertEquals("beside of_gas t:b 250, t:rock", said(ReactionPage.of(beside(2, gas, rock), two(), IDS).notes()).getFirst());
        assertEquals("beside t:rock, of_gas t:b 125", said(ReactionPage.of(beside(0, rock, gas), two(), IDS).notes()).getFirst(), "a layer, where none is used up");
        assertEquals("beside t:b, t:b", said(ReactionPage.of(beside(2, gas, gas), two(), IDS).notes()).getFirst(), "the slot shows it");
    }

    private static Reaction beside(final int consumeOther, final Reaction.Partner... with) {
        return new Reaction("t:r", 0, "t:a", List.of(with), List.of(), 1, 1, 1, consumeOther, null, null, false, null, 0);
    }

    @Test
    void onlyTheRuleABlastSetsOffSaysSo() {
        final Reaction.Explosion bang = new Reaction.Explosion(1, 1, true, false);
        final List<Reaction> rules = List.of(burst(1, "t:a", null), burst(2, "t:a", bang), burst(3, "t:a", bang), burst(4, "t:b", bang));
        final Definitions d = new Definitions(two().gases(), rules, List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        assertEquals(List.of(false, true, false, true), rules.stream().map(r -> said(ReactionPage.of(r, d, IDS).notes()).contains("any_blast")).toList());
    }

    private static Reaction burst(final int order, final String gas, final Reaction.Burst burst) {
        return new Reaction("t:r" + order, order, gas, List.of(), List.of(Condition.ALWAYS), 1, 1, 1, 0, null, burst, false, null, 0);
    }

    @Test
    void aBlockThatChangesIsToldInWords() {
        final ReactionPage put = page(2, 0, 1, new Reaction.PutBlock("t:stone", true));
        assertEquals(250, put.gasMb(), "what it needs, since it uses none");
        assertEquals(new Reaction.PutBlock("t:stone", true), put.made());
        assertEquals(List.of("beside t:b", "needs 2", "chance 12.5", "uses_none", "neighbour_becomes"), said(put.notes()));
        assertEquals("gas_becomes", said(page(1, 8, 1, new Reaction.PutFluid("t:fluid", false)).notes()).getLast());
        final ReactionPage gone = page(1, 1, 1, new Reaction.PutBlock("minecraft:air", true));
        assertNull(gone.made());
        assertEquals("neighbour_goes", said(gone.notes()).getLast());
        final ReactionPage out = page(1, 1, 1, new Reaction.SetState(Map.of("lit", "false")));
        assertNull(out.made());
        assertEquals("neighbour_state lit: false", said(out.notes()).getLast());
        assertEquals("neighbour_grows", said(page(1, 1, 1, new Reaction.Tick(3)).notes()).getLast());
        assertEquals("vanishes", said(page(1, 1, 1, null).notes()).getLast());
    }

    @Test
    void neighboursPlacesAndBlastsAreTold() {
        final Definitions d = two();
        final Reaction r = new Reaction("t:r", 0, "t:a", List.of(new Reaction.OfBlock("#t:candles", Map.of("lit", "true"), false), new Reaction.OfBlock("#t:crops", Map.of(), true),
                new Reaction.OfBlock("t:rock", Map.of(), false), new Reaction.OfFluid("#t:water", true), new Reaction.OfFluid("t:lava", false)),
                List.of(Condition.DAY, Condition.SKY), 1, 1, 1, 0, null, new Reaction.Explosion(1, 1, true, true), true, null, 3);
        assertEquals(List.of("beside in_state #t:candles lit: true, growing #t:crops 9, t:rock, source #t:water, t:lava", "when when.day, when.sky", "not_ultrawarm",
                "explodes", "fire", "bleaches 3"), said(ReactionPage.of(r, d, IDS).notes()));
        final Reaction quiet = new Reaction("t:q", 0, "t:a", List.of(), List.of(Condition.ALWAYS), 1, 1, 1, 0, null, new Reaction.Explosion(1, 1, false, false), false, null, 0);
        assertEquals(List.of("flashes"), said(ReactionPage.of(quiet, d, IDS).notes()));
    }

    private static Definitions two() {
        return new Definitions(List.of(gas("t:a", true, null), gas("t:b", false, null)), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    private static ReactionPage page(final int minLayers, final int consume, final int consumeOther, final Reaction.Result result) {
        return ReactionPage.of(new Reaction("t:r", 0, "t:a", List.of(new Reaction.OfGas("t:b")), List.of(), minLayers, 0.125, consume, consumeOther, result, null, false, null, 0),
                two(), IDS);
    }

    @Test
    void aTagIsNamedByItsLastPart() {
        final TranslatableContents t = (TranslatableContents) Names.tag("block", "#c:glass_blocks/cheap_ones").getContents();
        assertEquals("tag.block.c.glass_blocks.cheap_ones", t.getKey());
        assertEquals("Cheap Ones", t.getFallback());
    }

    /** Each line as its key, without what all share, and what is put into it. */
    private static List<String> said(final List<Component> lines) {
        return lines.stream().map(PagesTest::said).toList();
    }

    private static String said(final Component line) {
        final StringBuilder out = new StringBuilder();
        if (line.getContents() instanceof final TranslatableContents t) {
            out.append(t.getKey().replace("effluvia.page.", ""));
            Stream.of(t.getArgs()).forEach(a -> out.append(' ').append(a instanceof final Component c ? said(c) : a));
        } else {
            out.append(line.plainCopy().getString());
        }
        line.getSiblings().forEach(s -> out.append(said(s)));
        return out.toString();
    }
}
