package dev.acemagex.anneal.piece;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.anneal.Shipped;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.rules.Shaping;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;

/** The words of danger after a line: at the trough one at most, and the one that can take the piece there, on the anvil every one; and how well a piece is forged. */
class ReadingTest {

    private static final ResourceLocation BLADE = ResourceLocation.fromNamespaceAndPath("anneal", "plain_blade");
    private static final Definitions<String> SHIPPED = Shipped.definitions();
    private static final Shaping SHAPING = SHIPPED.works().get(BLADE).shaping();

    @SuppressWarnings("unchecked")
    private static Reading reading(final int purity, final Piece piece) {
        // its items are only names here, and nothing asks for them
        final WorkFile<Item> blade = (WorkFile<Item>) (WorkFile<?>) SHIPPED.works().get(BLADE);
        return new Reading(new PieceState(BLADE, piece), blade, SHIPPED.metals().get(blade.metal()), purity, piece);
    }

    /** The keys said after a line about a forged piece at cherry with so much burnt and so many cracks. */
    private static List<String> said(final int burnt, final int cracks) {
        return words(forged(burnt, cracks).withDanger(Component.literal("a line")));
    }

    private static Reading forged(final int burnt, final int cracks) {
        return reading(0, new Piece(800, 0, burnt, 2, false, SHAPING.blows(), cracks, Piece.UNTOLD, Quenched.NEVER));
    }

    private static List<String> words(final Component line) {
        return line.getSiblings().stream().filter(c -> c.getContents() instanceof TranslatableContents).map(c -> ((TranslatableContents) c.getContents()).getKey()).toList();
    }

    @Test
    void theCracksComeBeforeTheBurning() {
        final int burnt = SHAPING.burn().most();
        final int cracks = SHAPING.crack().warn();
        assertEquals(List.of(), said(0, 0));
        assertEquals(List.of("anneal.danger.spent.short"), said(burnt, 0));
        assertEquals(List.of("anneal.danger.cracking.short"), said(0, cracks));
        assertEquals(List.of("anneal.danger.cracking.short"), said(burnt, cracks), "at the trough a crack more is what takes it");
    }

    /** What the anvil says of the same piece as it goes on: the line it chose, then the dangers. */
    private static List<String> anvil(final int burnt, final int cracks) {
        final Component line = forged(burnt, cracks).withDangers(Component.literal("a line"), Component.literal("short"));
        return Stream.concat(Stream.of(line.plainCopy().getString()), words(line).stream()).toList();
    }

    /** As a lump goes on as a blade: a blow can take it for its cracks and for its burning, and its smith is warned of both. */
    @Test
    void onTheAnvilEveryDangerIsSaid() {
        final int burnt = SHAPING.burn().most();
        final int cracks = SHAPING.crack().warn();
        assertEquals(List.of("a line"), anvil(0, 0));
        assertEquals(List.of("a line", "anneal.danger.spent.short"), anvil(burnt, 0));
        assertEquals(List.of("a line", "anneal.danger.cracking.short"), anvil(0, cracks));
        assertEquals(List.of("short", "anneal.danger.spent.short", "anneal.danger.cracking.short"), anvil(burnt, cracks), "both fit the window only after fewer words");
    }

    /** A blade quenched and tempered without a fault but for its cracks. */
    private static Reading blade(final int purity, final int cracks) {
        return reading(purity, new Piece(240, 0, 0, SHAPING.forging().heats(), false, SHAPING.blows(), cracks, Piece.UNTOLD, new Quenched(0, 1, 240)));
    }

    private static List<Object> word(final Reading r) {
        final TranslatableContents word = (TranslatableContents) r.forgingWord().getContents();
        final List<Object> out = new ArrayList<>(List.of(word.getKey()));
        out.addAll(List.of(word.getArgs()));
        return out;
    }

    @Test
    void theSmithsFaultsTakeTheirShareOfWhatTheMetalGives() {
        assertEquals(0.6, blade(0, 0).forging(), 1e-9, "iron that no bloomery made");
        assertEquals(0.725, blade(50, 0).forging(), 1e-9);
        assertEquals(0.85, blade(100, 0).forging(), 1e-9, "the purest iron leaves room for a better metal");
        final double smith = 1 - 3 * SHAPING.forging().perCrack();
        assertEquals(0.85 * smith, blade(100, 3).forging(), 1e-9);
        assertEquals(0.6 * smith, blade(0, 3).forging(), 1e-9);
        assertTrue(blade(0, 1).forging() < blade(0, 0).forging(), "one crack shows on the poorest iron");
    }

    @Test
    void outOfTheFireItCoolsFromThatMomentOn() {
        final Reading hot = blade(50, 1).with(new Piece(1200, 100, 5, 2, false, 18, 1, Piece.UNTOLD, Quenched.NEVER));
        final Piece later = hot.cooled(400).now();
        assertEquals(20 + 1180 * Math.exp(-0.5), later.degrees(), 1e-9);
        assertEquals(400, later.at());
        assertTrue(later.burnt() > 5, "it burns on while it is over white");
        assertEquals(later.degrees(), hot.cooled(250).cooled(400).now().degrees(), 1e-9, "in one gap as in two");
        assertEquals(hot.now(), hot.cooled(100).now());
    }

    @Test
    void noMetalGivesMoreThanItsBest() {
        assertTrue(0.067 + (1 - 0.067) * 100 / 100 > 1, "the sum alone is over 1, or this shows nothing");
        for (int poor = 0; poor <= 1000; poor++) assertEquals(1, new Metal.Best(poor / 1000.0, 1).at(100), 0, "from " + poor);
    }

    @Test
    void theSmithReadsWhatTheBladeCarriesAndWhatItsMetalGives() {
        assertEquals(List.of("anneal.forging.best", 72, 72), word(blade(50, 0)), "0.725 is stored as 72");
        assertEquals(List.of("anneal.forging.best", 33, 60), word(blade(0, 3)));
        assertEquals(29, Reading.percent(0.29), "which times 100 is a little less than 29");
        assertEquals(28, Reading.percent(0.289999999995), "which is less than 29, and Qualia stores 28");
        final Reading iron = blade(0, 1);
        final Metal m = iron.metal();
        final Metal steel = new Metal(m.air(), m.slow(), m.blend(), m.bands(), m.temper(), Metal.Best.ANY);
        assertEquals(List.of("anneal.forging", 85), word(new Reading(iron.state(), iron.work(), steel, 0, iron.now())), "a metal that holds nobody back");
    }
}
