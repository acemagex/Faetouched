package dev.acemagex.stint.table;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.stint.api.Traced;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * The lines begun on a piece and not finished, by side, by the target file they belong to and by its step: the component {@code stint:half_traced},
 * written on the piece itself, so that a turn, a lifting, a save or a broken table loses none. A piece without one has none. Pure.
 */
public record HalfTraced(List<Line> lines) {

    public record Line(int side, ResourceLocation target, String step, Traced traced) {
        static final Codec<Line> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, Lie.COUNT).fieldOf("side").forGetter(Line::side),
                ResourceLocation.CODEC.fieldOf("target").forGetter(Line::target),
                Codec.STRING.fieldOf("step").forGetter(Line::step),
                Traced.CODEC.fieldOf("traced").forGetter(Line::traced)).apply(i, Line::new));

        private boolean is(final int s, final ResourceLocation t) {
            return side == s && target.equals(t);
        }
    }

    public static final HalfTraced NONE = new HalfTraced(List.of());
    public static final Codec<HalfTraced> CODEC = Line.CODEC.listOf().xmap(HalfTraced::new, HalfTraced::lines);

    public HalfTraced {
        lines = List.copyOf(lines);
    }

    public Optional<Traced> of(final int side, final ResourceLocation target, final String step) {
        return lines.stream().filter(l -> l.is(side, target) && l.step().equals(step)).map(Line::traced).findFirst();
    }

    /** With what a step traced on a side as it is now; a step that traced nothing is left out. */
    public HalfTraced with(final int side, final ResourceLocation target, final String step, final Traced now) {
        final List<Line> next = new ArrayList<>(lines);
        next.removeIf(l -> l.is(side, target) && l.step().equals(step));
        if (!now.isNone()) next.add(new Line(side, target, step, now));
        return new HalfTraced(next);
    }

    /** With nothing of a side's work: it is done. */
    public HalfTraced without(final int side, final ResourceLocation target) {
        return new HalfTraced(lines.stream().filter(l -> !l.is(side, target)).toList());
    }
}
