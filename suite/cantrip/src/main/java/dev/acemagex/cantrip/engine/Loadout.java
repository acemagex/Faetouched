package dev.acemagex.cantrip.engine;

import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * A bearer's attuned staff and worn curios, as IDs [contract 2.5, 2.9]: never item stacks, so plain tests can hold one.
 * The core makes a new one, with a higher version, whenever any of it changes. A player who wears curios and holds no
 * attuned staff has one with empty faces, since a curio counts whenever it is worn.
 *
 * @param version     raised on every change; the pipeline's cache keys on it
 * @param frame       the staff's frame, if carved
 * @param wood        the wood file of the log it was carved from, if there is one
 * @param enchantment the staff's enchantment, if any: its break effect, never a stat
 * @param faces       always four ("A staff, no matter the type, can always have four glyphs and four gems.", the author,
 *                    2026-12-15); fewer given are filled up with empty ones
 * @param sources     the curio source files the worn items match (each counted once, however often worn)
 * @param results     the curio result files the worn items match (each counted once)
 */
public record Loadout(long version, Optional<ResourceLocation> frame, Optional<ResourceLocation> wood, Optional<ResourceLocation> enchantment,
        List<Face> faces, List<ResourceLocation> sources, List<ResourceLocation> results) {

    public static final int FACES = 4;

    public Loadout {
        if (faces.size() > FACES) throw new IllegalArgumentException("a staff has " + FACES + " faces, not " + faces.size());
        final List<Face> four = new ArrayList<>(faces);
        while (four.size() < FACES) four.add(Face.EMPTY);
        faces = List.copyOf(four);
        sources = List.copyOf(sources);
        results = List.copyOf(results);
    }

    /** One face: the spell of the cut gem on it and the glyph carved in it, each optional, and the gem's rule context
     *  (empty where no game is behind it), which a pair's quantities read. */
    public record Face(Optional<ResourceLocation> spell, Optional<ResourceLocation> glyph, Optional<Supplier<RuleContext>> gemContext) {
        public static final Face EMPTY = new Face(Optional.empty(), Optional.empty(), Optional.empty());

        public static Face of(final ResourceLocation spell, final ResourceLocation glyph) {
            return new Face(Optional.ofNullable(spell), Optional.ofNullable(glyph), Optional.empty());
        }
    }

    /** The face holding this spell first, if any (a spell on two faces resolves only the first: contract 3.1). */
    public int slotOf(final ResourceLocation spell) {
        for (int i = 0; i < faces.size(); i++) {
            if (faces.get(i).spell().filter(spell::equals).isPresent()) return i;
        }
        return -1;
    }

    /** Whether this face is the first to hold its spell. */
    public boolean firstOfItsSpell(final int slot) {
        final Optional<ResourceLocation> s = faces.get(slot).spell();
        return s.isPresent() && slotOf(s.get()) == slot;
    }
}
