package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Definitions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * How many of a staff's faces one bonus of its frame or its wood reaches [contract 2.5, 3.8]: those whose spell carries its
 * tag, after the pair's stage, and has its stat. A bonus on a stat the spell lacks does nothing, so it reaches nothing.
 *
 * @param wood  the wood's, else the frame's
 * @param faces 0 to {@link Loadout#FACES}
 */
public record Reach(boolean wood, Bonus bonus, int faces) {

    /** Every bonus of the staff's frame, then its wood's, in the order their files write them.
     *
     * @param faces what each face resolves to, if anything */
    public static List<Reach> of(final Definitions defs, final Loadout loadout, final List<Optional<ResolvedSpell>> faces) {
        final List<Reach> out = new ArrayList<>();
        loadout.frame().map(defs.frames()::get).ifPresent(f -> f.bonuses().forEach(b -> out.add(new Reach(false, b, count(b, faces)))));
        loadout.wood().map(defs.woods()::get).ifPresent(w -> w.bonuses().forEach(b -> out.add(new Reach(true, b, count(b, faces)))));
        return List.copyOf(out);
    }

    private static int count(final Bonus b, final List<Optional<ResolvedSpell>> faces) {
        return (int) faces.stream().flatMap(Optional::stream).filter(s -> b.appliesTo(s.spell(), s.tagSet()) && s.exact(b.stat()).isPresent()).count();
    }
}
