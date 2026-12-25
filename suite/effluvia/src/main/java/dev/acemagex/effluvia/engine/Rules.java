package dev.acemagex.effluvia.engine;

import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.Reaction;
import java.util.ArrayList;
import java.util.List;

/** Every gas, and the reactions each is tried for, in order. It never changes; a data reload makes a new one. */
public final class Rules {

    /** @param asPartner whether the gas is the rule's partner here, and its neighbour the one that reacts */
    record Listed(Rule rule, boolean asPartner) {
    }

    final List<Gas> gases;
    private final List<List<Listed>> byGas = new ArrayList<>();
    /** Each gas's first rule with an explosion, which a blast sets off; null if it has none. */
    private final Rule[] ignitions;

    private Rules(final List<Gas> gases) {
        this.gases = List.copyOf(gases);
        this.ignitions = new Rule[gases.size()];
        gases.forEach(g -> byGas.add(new ArrayList<>()));
    }

    public static Rules of(final Definitions d) {
        final Rules rules = new Rules(d.gases().stream().map(GasFile::motion).toList());
        for (final Reaction r : d.reactions()) {
            final Rule rule = Rule.of(r, d);
            rules.byGas.get(rule.gas()).add(new Listed(rule, false));
            for (final int partner : rule.partners()) {
                if (partner >= 0) {
                    rules.byGas.get(partner).add(new Listed(rule, true));
                }
            }
            if (rule.explodes() && rules.ignitions[rule.gas()] == null) {
                rules.ignitions[rule.gas()] = rule;
            }
        }
        return rules;
    }

    /** These gases, and no reactions. */
    public static Rules none(final List<Gas> gases) {
        return new Rules(gases);
    }

    /** A gas's index by its {@link Gas#key}, or -1. */
    int gasNamed(final String key) {
        for (int i = 0; i < gases.size(); i++) {
            if (gases.get(i).key().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    List<Listed> of(final int gas) {
        return byGas.get(gas);
    }

    Rule ignition(final int gas) {
        return ignitions[gas];
    }
}
