package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Defs.Prices;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;

/** The radial menu's purchases (the contract's "Mana and the radial menu"). Every refusal spends nothing. */
final class Purchases {

    private Purchases() {
    }

    static GardenAct.Outcome buy(final GardenSession s, final Purchase what, final Mode mode) {
        final Prices prices = s.settings.prices();
        switch (what) {
            case SUMMON -> {
                if (s.mana < prices.summon()) return GardenAct.Outcome.no("trellis.refuse.mana");
                s.mana -= prices.summon();
                s.hand.merge(new GardenSession.Seed(summonPick(s), false, 0), 1, Integer::sum);
                return GardenAct.Outcome.OK;
            }
            case RAISE -> {
                if (mode == null || !mode.charged()) return GardenAct.Outcome.no("trellis.refuse.mode");
                final GardenSession.Charge c = s.charges[mode.chargeIndex()];
                if (c.cap >= s.settings.maxCap()) return GardenAct.Outcome.no("trellis.refuse.raise.max");
                final int price = prices.raise() * (c.raises + 1);
                if (s.mana < price) return GardenAct.Outcome.no("trellis.refuse.mana");
                s.mana -= price;
                c.cap++;
                c.raises++;
                return GardenAct.Outcome.OK;
            }
            case SPARE -> {
                if (!s.data.mechanicsAt(s.tier).contains(Mechanic.SPARES)) return GardenAct.Outcome.no("trellis.refuse.tier");
                if (mode == null || !mode.charged()) return GardenAct.Outcome.no("trellis.refuse.mode");
                if (s.available(mode) > 0) return GardenAct.Outcome.no("trellis.refuse.spare.have");
                if (s.mana < prices.spare()) return GardenAct.Outcome.no("trellis.refuse.mana");
                s.mana -= prices.spare();
                s.charges[mode.chargeIndex()].spares++;
                return GardenAct.Outcome.OK;
            }
            case TROWEL -> {
                if (!s.data.mechanicsAt(s.tier).contains(Mechanic.TROWEL)) return GardenAct.Outcome.no("trellis.refuse.tier");
                if (s.mana < prices.trowel()) return GardenAct.Outcome.no("trellis.refuse.mana");
                s.mana -= prices.trowel();
                s.trowelUses += prices.trowelUses();
                return GardenAct.Outcome.OK;
            }
            default -> {
                return GardenAct.Outcome.no("trellis.refuse.mode");
            }
        }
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
