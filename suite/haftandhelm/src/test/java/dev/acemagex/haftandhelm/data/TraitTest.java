package dev.acemagex.haftandhelm.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.haftandhelm.TestEnv;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What a piece has about it: how such a file is read, what is refused, and whom it holds for. */
class TraitTest {

    @BeforeAll
    static void theGamesItems() {
        // The game's own classes ask NeoForge for the mods found at launch; here there are none.
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final String HEAD = "{'format':1,'items':'my:head','place':'head','shape':'pick'}";
    private static final String RED = "{'type':'item_is','item':'minecraft:red_wool'}";
    private static final String TRAIT = "{'format':1,'name':'Red','places':'head','when':" + RED
            + ",'attributes':{'minecraft:generic.attack_damage':{'type':'if','condition':" + RED + ",'then':5000,'else':-5000}},'against':{'minecraft:arrow':{'type':'constant','value':3}},'pricks':2}";

    private static final String NIGHT = "{'type':'compare','left':{'type':'time_of_day'},'op':'>','right':13000}";

    private final List<String> log = new ArrayList<>();

    private Catalog read(final String trait) {
        log.clear();
        return TestEnv.catalog(log::add, "piece/head", HEAD, "trait/red", trait);
    }

    private static RuleContext about(final Item item) {
        return RuleContext.of(TestEnv.LEVEL).item(new ItemStack(item)).build();
    }

    @Test
    void itHoldsForAPieceByItsPlaceAndItsStack() {
        final Trait red = read(TRAIT).traits().get(ResourceLocation.parse("my:red"));
        assertEquals(List.of(), log);
        assertTrue(red.on("head", about(Items.RED_WOOL)));
        assertFalse(red.on("head", about(Items.BLUE_WOOL)));
        assertFalse(red.on("haft", about(Items.RED_WOOL)));
        assertTrue(read(TRAIT.replace("'places':'head',", "")).traits().get(ResourceLocation.parse("my:red")).on("haft", about(Items.RED_WOOL)));
    }

    /** A rule may answer any number; what is given stays within what a plain number may be. */
    @Test
    void whatItGivesIsHeldWithinBounds() {
        final Trait red = read(TRAIT).traits().get(ResourceLocation.parse("my:red"));
        final var damage = red.attributes().get(ResourceLocation.parse("minecraft:generic.attack_damage"));
        assertEquals(1024, damage.value(about(Items.RED_WOOL)));
        assertEquals(-1024, damage.value(about(Items.BLUE_WOOL)));
        assertEquals(1, red.against().getFirst().share().value(about(Items.RED_WOOL)));
        assertEquals(2, red.pricks().orElseThrow().value(about(Items.RED_WOOL)));
    }

    private static final String FORGED = "{'format':1,'name':'Forged','places':'head','when':" + RED + ",'lasts':{'edge':{'type':'if','condition':" + RED
            + ",'then':1.5,'else':0}},'mining_speed':1.1,'damage':{'type':'constant','value':900}}";

    @Test
    void itSaysHowLongPartsLastAndHowTheToolDigsAndHits() {
        final Trait forged = read(FORGED).traits().get(ResourceLocation.parse("my:red"));
        assertEquals(List.of(), log);
        assertEquals(1.5, forged.lasts().get("edge").value(about(Items.RED_WOOL)));
        assertEquals(0.01, forged.lasts().get("edge").value(about(Items.BLUE_WOOL)), "a life of 0 would be wear without end");
        assertEquals(1.1, forged.miningSpeed().orElseThrow().value(about(Items.RED_WOOL)));
        assertEquals(100, forged.damage().orElseThrow().value(about(Items.RED_WOOL)));
        final Trait red = read(TRAIT).traits().get(ResourceLocation.parse("my:red"));
        assertTrue(red.lasts().isEmpty() && red.miningSpeed().isEmpty() && red.damage().isEmpty());
    }

    private void refuses(final String from, final String to, final String why) {
        final String trait = TRAIT.replace(from, to);
        assertFalse(trait.equals(TRAIT), from);
        final String said = read(trait).refused().getOrDefault("trait my:red", "accepted");
        assertTrue(said.contains(why), why + " but " + said);
    }

    @Test
    void aBadOneIsRefused() {
        refuses("'name':'Red',", "", "name: some text");
        refuses("'when':" + RED + ",", "", "when: missing");
        refuses("'places':'head'", "'places':[]", "places: at least one place");
        refuses("'places':'head'", "'places':'Head'", "is no name");
        refuses("generic.attack_damage", "damage", "no attribute minecraft:damage exists");
        refuses("minecraft:arrow", "minecraft:arow", "no damage type minecraft:arow exists");
        refuses("{'type':'constant','value':3}", "3", "against.minecraft:arrow");
        refuses("'pricks':2", "'pricks':-2", "pricks");
        refuses("'pricks':2", "'thorns':2", "thorns");
        refuses("'pricks':2", "'lasts':{}", "lasts");
        refuses("'pricks':2", "'lasts':{'edge':0}", "lasts.edge");
        refuses("'pricks':2", "'lasts':{'Edge':2}", "is no name");
        refuses("'pricks':2", "'mining_speed':-1", "mining_speed");
        refuses("'pricks':2", "'damage':101", "damage");
        refuses("'pricks':2", "'damage':{'type':'random','min':0,'max':2}", "damage: it needs the server");
        final String nothing = "{'format':1,'name':'Red','when':" + RED + "}";
        assertEquals("it gives nothing: one of attributes, against, pricks, lasts, mining_speed, damage", read(nothing).refused().get("trait my:red"));
    }

    /** What a stack gives is taken off again by asking a second time: a rule that would answer otherwise then leaves it on for good. */
    @Test
    void aRuleAboutMoreThanTheStackIsRefused() {
        final String when = "'when':" + RED;
        refuses(when, "'when':" + NIGHT + "", "when: it reads more than the piece's own stack");
        refuses(when, "'when':{'type':'all','conditions':[" + RED + "," + NIGHT + "]}", "when: it reads more than the piece's own stack");
        refuses(when, "'when':{'type':'item_is','item':'minecraft:red_wool','subject':'lining'}", "when: it reads more than the piece's own stack");
        refuses(when, "'when':{'type':'chance','probability':0.5}", "when: it needs the server");
        refuses(when, "'when':{'type':'my:gone'}", "a rule type in it is not there");
        refuses("'pricks':2", "'pricks':{'type':'random','min':0,'max':2}", "pricks: it needs the server");
    }

    /** A piece is no tool, so whether its part is dull would always be answered no. */
    @Test
    void aRuleAboutAPartOfThePieceIsRefused() {
        final String dull = "{'type':'haftandhelm:part_state','part':'edge','at_least':'dull'}";
        refuses("'when':" + RED, "'when':{'type':'not','condition':" + dull + "}", "when: a piece is no tool");
        refuses("'pricks':2", "'pricks':{'type':'if','condition':" + dull + ",'then':1,'else':2}", "pricks: a piece is no tool");
    }

    @Test
    void aPlaceThatNoPieceGoesIsWarnedOf() {
        assertEquals(1, read(TRAIT.replace("'places':'head'", "'places':['head','sleeve']")).traits().size());
        assertEquals(List.of("trait my:red: places: no piece file has the place \"sleeve\""), log);
    }
}
