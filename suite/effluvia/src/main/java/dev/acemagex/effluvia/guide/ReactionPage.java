package dev.acemagex.effluvia.guide;

import static dev.acemagex.effluvia.guide.Notes.line;
import static dev.acemagex.effluvia.guide.Notes.number;

import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.GasLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * What a recipe viewer shows of one reaction, for one time it fires.
 *
 * @param gasMb   the reacting gas used up; what the rule needs, where it uses none
 * @param otherMb the partner gas used up; a layer, where the rule uses none
 * @param made    the gas, block or fluid it makes, or null if that is nothing a slot can hold
 * @param madeMb  how much gas it makes; 0 for a block or a fluid
 * @param notes   the rest, a line each
 */
public record ReactionPage(Reaction rule, int gasMb, int otherMb, Reaction.Result made, int madeMb, List<Component> notes) {

    private static final String AIR = "minecraft:air";
    private static final String WATER = "minecraft:water";
    private static final int PERCENT = 100;

    public ReactionPage {
        notes = List.copyOf(notes);
    }

    public static ReactionPage of(final Reaction r, final Definitions all, final Names names) {
        final int used = r.consume() == Reaction.ALL ? CellAccess.MAX_LAYERS : r.consume();
        final Reaction.Result made = switch (r.result()) {
            case null -> null;
            case final Reaction.PutBlock b when b.block().equals(AIR) -> null;
            case final Reaction.SetState s -> null;
            case final Reaction.Tick t -> null;
            default -> r.result();
        };
        return new ReactionPage(r, GasLevel.LAYER_MB * (used == 0 ? r.minLayers() : used), otherMb(r), made,
                made instanceof final Reaction.MakeGas g ? GasLevel.LAYER_MB * layers(g, used) : 0, notes(r, all, names));
    }

    private static int otherMb(final Reaction r) {
        return GasLevel.LAYER_MB * Math.max(1, r.consumeOther());
    }

    private static int layers(final Reaction.MakeGas g, final int used) {
        if (g.ratio() > 0) {
            return (int) Math.floor(used * g.ratio());
        }
        return g.layers() == 0 ? used : Math.min(g.layers(), used);
    }

    private static List<Component> notes(final Reaction r, final Definitions all, final Names names) {
        final List<Component> out = new ArrayList<>();
        if (!r.with().isEmpty()) {
            out.add(line("beside", Notes.list(r.with().stream().map(p -> partner(r, p, all, names)).toList())));
        }
        if (r.minLayers() > 1 && r.minLayers() > r.consume()) {
            out.add(line("needs", r.minLayers()));
        }
        final Component when = Notes.when(r.when());
        if (when != null) {
            out.add(when);
        }
        if (r.skipUltrawarm()) {
            out.add(line("not_ultrawarm"));
        }
        if (r.chance() < 1) {
            out.add(line("chance", number(r.chance() * PERCENT)));
        }
        if (r.consume() == Reaction.ALL) {
            out.add(line("uses_all"));
        } else if (r.consume() == 0) {
            out.add(line("uses_none"));
        } else if (r.consume() > r.minLayers()) {
            out.add(line("uses_up_to", r.consume(), r.minLayers()));
        }
        if (r.consumeOther() == 0 && r.with().stream().anyMatch(Reaction.OfGas.class::isInstance)) {
            out.add(line("other_stays"));
        } else if (r.consumeOther() > 1 && r.with().stream().anyMatch(Reaction.OfGas.class::isInstance)) {
            // A rule asks only that the other gas is there, and takes what it finds.
            out.add(line("other_up_to", r.consumeOther()));
        }
        switch (r.result()) {
            case null -> {
                if (!(r.burst() instanceof Reaction.Explosion)) {
                    out.add(line("vanishes"));
                }
            }
            case final Reaction.MakeGas g when g.atPartner() -> {
                out.add(line("gas_at_partner"));
                if (g.flip()) {
                    out.add(line("gas_flips"));
                }
            }
            case final Reaction.MakeGas g -> {
            }
            case final Reaction.PutBlock b -> out.add(line(!b.atPartner() ? "gas_becomes" : b.block().equals(AIR) ? "neighbour_goes" : "neighbour_becomes"));
            case final Reaction.PutFluid f -> {
                out.add(line(f.atPartner() ? "neighbour_becomes" : "gas_becomes"));
                if (f.atPartner() && f.fluid().equals(WATER) && !r.skipUltrawarm()) {
                    out.add(line("water_dries"));
                }
            }
            case final Reaction.SetState s -> out.add(line("neighbour_state", state(s.state())));
            case final Reaction.Tick t -> out.add(line("neighbour_grows"));
        }
        if (r.burst() instanceof final Reaction.Explosion e) {
            out.add(line(e.breaksBlocks() ? "explodes" : "flashes"));
            if (e.fire()) {
                out.add(line("fire"));
            }
            if (r.equals(all.ignition(r.gas()))) {
                out.add(line("any_blast"));
            }
        }
        if (r.bleachRadius() > 0) {
            out.add(line("bleaches", r.bleachRadius()));
        }
        return out;
    }

    private static Component partner(final Reaction r, final Reaction.Partner of, final Definitions all, final Names names) {
        return switch (of) {
            case final Reaction.OfGas g -> {
                final Component gas = names.fluid(all.gases().get(all.gasIndex(g.gas())).fluid());
                // A slot that turns through gases and blocks can show no amount, so it is told here.
                yield r.with().stream().allMatch(Reaction.OfGas.class::isInstance) ? gas : line("of_gas", gas, otherMb(r));
            }
            case final Reaction.OfFluid f -> f.source() ? line("source", names.fluid(f.ref())) : names.fluid(f.ref());
            case final Reaction.OfBlock b when b.growing() -> line("growing", names.block(b.ref()), Reaction.LIGHT_TO_GROW);
            case final Reaction.OfBlock b -> b.state().isEmpty() ? names.block(b.ref()) : line("in_state", names.block(b.ref()), state(b.state()));
        };
    }

    private static String state(final Map<String, String> state) {
        return String.join(", ", state.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).sorted().toList());
    }
}
