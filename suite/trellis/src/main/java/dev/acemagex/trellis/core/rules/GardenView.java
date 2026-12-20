package dev.acemagex.trellis.core.rules;

import java.util.List;

/**
 * What clients are shown (never the checkpoint): the tier and its rounds, the best round grown, mana, each charged
 * mode's charges with the ticks until each spent one returns, trowel uses, the seed hand, whether a defence runs, and
 * whether the session is over. Charged modes in {@link Kinds.Mode#CHARGED}'s order.
 */
public record GardenView(int tier, int rounds, int bestRound, int mana, List<Charges> charges, int trowelUses,
                         List<Seeds> hand, boolean defence, boolean over) {

    /** One charged mode: available now (spares included), its cap, its spares, and ticks until each spent charge returns. */
    public record Charges(int available, int cap, int spares, List<Integer> returning) {
    }

    /** Seeds in hand of one kind: {@code bred} for seeds bred in this session, at their round. */
    public record Seeds(String species, boolean bred, int round, int count) {
    }
}
