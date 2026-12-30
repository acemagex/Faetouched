package dev.acemagex.cantrip.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Curios;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the spellbook says is worn: each effect once, with both its halves or the one there is. */
class CurioPartsTest {

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("t", path);
    }

    private static CurioParts.Part part(final String id, final boolean source, final String effect) {
        return new CurioParts.Part(id(id), source, new Defs.Things(List.of(id(id)), Optional.empty()), id(effect));
    }

    @Test
    void wornPartsAreJoinedByTheirEffects() {
        final CurioParts.Part ring = part("ring", true, "spark");
        assertEquals(List.of(
                new Curios.Worn(id("frost"), List.of(), List.of(id("belt"))),
                new Curios.Worn(id("spark"), List.of(id("ring")), List.of(id("charm"), id("lens")))),
                CurioParts.worn(List.of(ring, part("lens", false, "spark"), part("belt", false, "frost"), part("charm", false, "spark"), ring)));
        assertEquals(List.of(), CurioParts.worn(List.of()));
    }
}
