package dev.acemagex.anneal.piece;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.anneal.Shipped;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.rules.Shaping;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;

/** The words of danger after a line at the trough: one at most, and the one that can take the piece there; and how well a piece is forged. */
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
        final Component line = reading(0, new Piece(800, 0, burnt, 2, false, SHAPING.blows(), cracks, Piece.UNTOLD, Quenched.NEVER)).withDanger(Component.literal("a line"));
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

    /** A blade quenched and tempered without a fault but for its cracks. */
    private static Reading blade(final int purity, final int cracks) {
        return reading(purity, new Piece(240, 0, 0, SHAPING.forging().heats(), false, SHAPING.blows(), cracks, Piece.UNTOLD, new Quenched(0, 1, 240)));
    }

    private static List<Object> word(final Reading r) {
        final TranslatableContents word = (TranslatableContents) r.forgingWord().getContents();
        return List.of(word.getKey(), word.getArgs()[0]);
    }

    @Test
    void aPieceIsNoBetterThanItsMetalAndNoBetterThanItsSmith() {
        assertEquals(0.6, blade(0, 0).forging(), 1e-9, "iron that no bloomery made");
        assertEquals(0.725, blade(50, 0).forging(), 1e-9);
        assertEquals(0.85, blade(100, 0).forging(), 1e-9, "the purest iron leaves room for a better metal");
        assertEquals(1 - 3 * SHAPING.forging().perCrack(), blade(100, 3).forging(), 1e-9, "pure iron makes up for no crack");
        assertEquals(blade(100, 3).forging(), blade(0, 3).forging(), 1e-9, "and poor iron costs a poor smith nothing more");
    }

    @Test
    void theSmithIsToldWhenItWasTheMetal() {
        assertEquals(List.of("anneal.forging.best", 60L), word(blade(0, 0)));
        assertEquals(List.of("anneal.forging.best", 85L), word(blade(100, 0)));
        assertEquals(List.of("anneal.forging", 55L), word(blade(0, 3)));
    }
}
