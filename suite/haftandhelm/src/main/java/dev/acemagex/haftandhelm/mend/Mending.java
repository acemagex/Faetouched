package dev.acemagex.haftandhelm.mend;

import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Mend;
import dev.acemagex.haftandhelm.data.Part;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.wear.PartWear;
import dev.acemagex.haftandhelm.wear.Wear;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The rules of mending: which mend fits a tool as it is, how a bench's strokes add up, and what is different afterwards. They
 * know no block, player or click, so whatever works a bench by hand asks the same questions.
 */
public final class Mending {

    /** A mend, and the place on the tool it would mend. */
    public record Offer(Mend mend, String place) { }

    /** A mend begun at a bench: how many strokes it has had. */
    public record Begun(net.minecraft.resources.ResourceLocation mend, String place, int strokes) { }

    /** What a stroke at a bench did. */
    public sealed interface Stroke {
        /** What was used mends nothing on this tool as it is. */
        record Nothing() implements Stroke { }

        record Going(Offer offer, Begun begun) implements Stroke { }

        record Done(Offer offer, Wear wear) implements Stroke { }
    }

    private Mending() {
    }

    /**
     * What is best mended now: of all that fits, the part nearest its worst, then the tool file's order, then the mend's ID.
     *
     * @param has whether what a mend is done with is at hand
     */
    public static Optional<Offer> best(final Catalog catalog, final Tool tool, final Wear wear, final Mend.Where where, final Predicate<Mend> has) {
        Offer best = null;
        double worst = -1;
        for (final Map.Entry<String, Part> e : tool.parts().entrySet()) {
            final PartWear own = wear.part(e.getKey());
            final double how = own.wear() / own.of(e.getValue().most());
            if (how <= worst) continue;
            for (final Mend m : catalog.mends().values()) {
                if (m.where() != where || !needs(e.getValue(), own, m) || !has.test(m)) continue;
                best = new Offer(m, e.getKey());
                worst = how;
                break;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Whether this part, worn like this, would be better for that mend. */
    static boolean needs(final Part part, final PartWear own, final Mend mend) {
        if (!mend.parts().contains(part.id()) || own.wear() <= own.of(part.from(mend.to()))) return false;
        return mend.atLeast().isEmpty() || own.wear() >= own.of(part.from(mend.atLeast().get()));
    }

    /** The tool's wear once that mend is done: back to the state's beginning, some metal the less, and its mark left. */
    public static Wear after(final Tool tool, final Wear wear, final Offer offer) {
        final Part part = tool.parts().get(offer.place());
        PartWear own = wear.part(offer.place()).losing(offer.mend().grinds(), part.canLose());
        own = own.wornTo(own.of(part.from(offer.mend().to())));
        if (offer.mend().mark().isPresent()) own = own.marked(offer.mend().mark().get().id());
        return wear.with(offer.place(), own);
    }

    /** One stroke at a bench. A stroke for something else than was begun begins anew. */
    public static Stroke stroke(final Catalog catalog, final Tool tool, final Wear wear, final Optional<Begun> before, final Predicate<Mend> has) {
        final Offer offer = best(catalog, tool, wear, Mend.Where.BENCH, has).orElse(null);
        if (offer == null) return new Stroke.Nothing();
        final int strokes = 1 + before.filter(b -> b.mend().equals(offer.mend().id()) && b.place().equals(offer.place())).map(Begun::strokes).orElse(0);
        if (strokes >= offer.mend().takes()) return new Stroke.Done(offer, after(tool, wear, offer));
        return new Stroke.Going(offer, new Begun(offer.mend().id(), offer.place(), strokes));
    }
}
