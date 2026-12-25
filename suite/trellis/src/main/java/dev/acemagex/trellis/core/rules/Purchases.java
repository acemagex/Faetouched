package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Defs.Prices;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.Rings.Offer;
import java.util.ArrayList;
import java.util.List;

/** What mana buys (the contract's "Mana and the radial menu"). Every refusal spends nothing. */
final class Purchases {

    private Purchases() {
    }

    static GardenAct.Outcome buy(final GardenSession s, final Purchase what, final Mode mode) {
        final String why = why(s, what, mode);
        if (why != null) return GardenAct.Outcome.no(why);
        s.pay(price(s, what, mode));
        final Prices prices = s.settings.prices();
        switch (what) {
            case SUMMON -> s.hand.merge(new GardenSession.Seed(summonPick(s), false, 0), 1, Integer::sum);
            case RAISE -> {
                final GardenSession.Charge c = s.charges[mode.chargeIndex()];
                c.cap++;
                c.raises++;
            }
            case SPARE -> s.charges[mode.chargeIndex()].spares++;
            case TROWEL -> s.trowelUses += prices.trowelUses();
        }
        return GardenAct.Outcome.OK;
    }

    /** What it costs now: a tool's cap costs more with each raise. */
    static int price(final GardenSession s, final Purchase what, final Mode mode) {
        final Prices prices = s.settings.prices();
        return switch (what) {
            case SUMMON -> prices.summon();
            case RAISE -> prices.raise() * (s.charges[mode.chargeIndex()].raises + 1);
            case SPARE -> prices.spare();
            case TROWEL -> prices.trowel();
        };
    }

    /** Why it can't be bought, what waiting won't mend first; null when it can. */
    static String why(final GardenSession s, final Purchase what, final Mode mode) {
        if (!sold(s, what)) return "trellis.refuse.tier";
        if ((what == Purchase.RAISE || what == Purchase.SPARE) && (mode == null || !mode.charged())) return "trellis.refuse.mode";
        if (what == Purchase.RAISE && s.charges[mode.chargeIndex()].cap >= s.settings.maxCap()) return "trellis.refuse.raise.max";
        if (what == Purchase.SPARE && s.available(mode) > 0) return "trellis.refuse.spare.have";
        return s.canPay(price(s, what, mode)) ? null : "trellis.refuse.mana";
    }

    private static boolean sold(final GardenSession s, final Purchase what) {
        return switch (what) {
            case SPARE -> s.data.mechanicsAt(s.tier).contains(Mechanic.SPARES);
            case TROWEL -> s.data.mechanicsAt(s.tier).contains(Mechanic.TROWEL);
            default -> true;
        };
    }

    /** All that this garden's tier sells, always in the same order: each kind on its own side of the ring, the tools alike in both. */
    static List<Offer> offers(final GardenSession s) {
        final List<Offer> out = new ArrayList<>();
        out.add(offer(s, "summon", Purchase.SUMMON, null));
        for (final Mode m : Mode.CHARGED) out.add(offer(s, "raise_" + m.key(), Purchase.RAISE, m));
        if (sold(s, Purchase.TROWEL)) out.add(offer(s, "trowel", Purchase.TROWEL, null));
        if (sold(s, Purchase.SPARE)) for (final Mode m : Mode.CHARGED) out.add(offer(s, "spare_" + m.key(), Purchase.SPARE, m));
        return out;
    }

    private static Offer offer(final GardenSession s, final String key, final Purchase what, final Mode mode) {
        return new Offer(key, what, mode, price(s, what, mode), why(s, what, mode));
    }

    /** One of the four brought species, weighted 1 / difficulty (the author's point 5). */
    static String summonPick(final GardenSession s) {
        double total = 0;
        for (final String sp : s.four) total += 1.0 / s.sp(sp).difficulty();
        double r = s.rng.nextDouble() * total;
        for (final String sp : s.four) {
            r -= 1.0 / s.sp(sp).difficulty();
            if (r < 0) return sp;
        }
        return s.four.get(s.four.size() - 1);
    }
}
