package dev.acemagex.cantrip.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.PartsValue;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The codex and a glyph's list: what is counted, what is named, and what is only counted [contract 3.8]. */
class CodexTest {

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("t", path);
    }

    /** Red: three cuts, of levels 3, 1 and 1. Blue: one. Grey: a gem type nobody has written a cut for. */
    private static PartsValue parts() {
        final SortedMap<ResourceLocation, PartsValue.Spell> spells = new TreeMap<>();
        spells.put(id("ash"), new PartsValue.Spell(1, Optional.of(id("red")), 3, dev.acemagex.cantrip.data.Look.NONE));
        spells.put(id("bolt"), new PartsValue.Spell(1, Optional.of(id("red")), 1, dev.acemagex.cantrip.data.Look.NONE));
        spells.put(id("coal"), new PartsValue.Spell(1, Optional.of(id("red")), 1, dev.acemagex.cantrip.data.Look.NONE));
        spells.put(id("drip"), new PartsValue.Spell(1, Optional.of(id("blue")), 1, dev.acemagex.cantrip.data.Look.NONE));
        spells.put(id("echo"), new PartsValue.Spell(1, Optional.empty(), 1, dev.acemagex.cantrip.data.Look.NONE));
        final SortedMap<ResourceLocation, PartsValue.Gem> gems = new TreeMap<>();
        for (final String g : List.of("red", "blue", "grey")) gems.put(id(g), new PartsValue.Gem(new Defs.Things(List.of(id("raw_" + g)), Optional.empty()), id("cut_" + g), 0));
        return new PartsValue(spells, gems, new TreeSet<>(Set.of(id("split"), id("wide"), id("idle"))),
                Set.of("t:ash|t:split", "t:bolt|t:split", "t:bolt|t:wide", "t:echo|t:split"));
    }

    @Test
    void aGlyphsListCountsEveryCutAndNamesOnlyTheKnown() {
        assertEquals(List.of(new Codex.GlyphLine(id("red"), List.of(Optional.of(id("bolt")), Optional.empty()), 3)), Codex.glyph(parts(), Set.of(id("bolt")), id("split")),
                "2 of 3, the lightest first; a gem it works with no cut of is left out, and so is a spell no gem is cut into");
        assertEquals(2, Codex.glyph(parts(), Set.of(), id("split")).get(0).works(), "known or not, the count is the same");
        assertEquals(List.of(), Codex.glyph(parts(), Set.of(id("bolt")), id("idle")));
        assertEquals(List.of(), Codex.glyph(parts(), Set.of(), id("gone")));
    }

    @Test
    void theCodexNamesTheKnownCutsAndCountsTheRest() {
        assertEquals(List.of(
                new Codex.GemPage(id("blue"), List.of(), 1),
                new Codex.GemPage(id("red"), List.of(new Codex.Cut(id("bolt"), List.of(id("split"), id("wide"))), new Codex.Cut(id("coal"), List.of())), 1)),
                Codex.pages(parts(), Set.of(id("coal"), id("bolt"), id("not_there"))));
    }
}
