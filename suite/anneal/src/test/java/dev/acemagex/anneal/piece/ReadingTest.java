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

/** The words of danger after a line at the trough: one at most, and the one that can take the piece there. */
class ReadingTest {

    private static final ResourceLocation BLADE = ResourceLocation.fromNamespaceAndPath("anneal", "plain_blade");
    private static final Definitions<String> SHIPPED = Shipped.definitions();
    private static final Shaping SHAPING = SHIPPED.works().get(BLADE).shaping();

    /** The keys said after a line about a forged piece at cherry with so much burnt and so many cracks. */
    @SuppressWarnings("unchecked")
    private static List<String> said(final int burnt, final int cracks) {
        // its items are only names here, and nothing asks for them
        final WorkFile<Item> blade = (WorkFile<Item>) (WorkFile<?>) SHIPPED.works().get(BLADE);
        final Piece piece = new Piece(800, 0, burnt, 2, false, SHAPING.blows(), cracks, Piece.UNTOLD, Quenched.NEVER);
        final Component line = new Reading(new PieceState(BLADE, piece), blade, SHIPPED.metals().get(blade.metal()), piece).withDanger(Component.literal("a line"));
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
}
