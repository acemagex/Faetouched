package dev.acemagex.effluvia.data;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One reaction, from {@code data/<namespace>/effluvia/reaction/<path>.json}.
 *
 * @param id            the file's id
 * @param order         reactions are tried from the lowest order up, and the first that fires ends the cell's update
 * @param gas           the reacting gas
 * @param with          what a neighbour must be, any one of these; empty if the rule needs no neighbour
 * @param when          what must hold at the reacting cell, all of these, cheapest first
 * @param minLayers     layers the reacting cell needs
 * @param chance        the chance a check fires, above 0 and up to 1
 * @param consume       layers of the reacting gas used up, or {@link #ALL}; 0 only with a result that changes a block
 * @param consumeOther  layers of a partner gas used up
 * @param result        what it makes, or null: the gas is only used up
 * @param burst         an explosion or particles, or null
 * @param skipUltrawarm whether it never fires in an ultrawarm dimension
 * @param vibration     the game event sculk hears; null for the one its result implies (none beside an explosion), {@link #SILENT} for none
 * @param bleachRadius  the radius of the sphere in which a firing bleaches blocks, never block entities, or 0
 * @param rig           how the test rig shows the rule, or null: the engine never reads it
 */
public record Reaction(String id, int order, String gas, List<Partner> with, List<Condition> when, int minLayers, double chance,
                       int consume, int consumeOther, Result result, Burst burst, boolean skipUltrawarm, String vibration,
                       int bleachRadius, Rig rig) {

    /** {@link #consume}: every layer in the cell. */
    public static final int ALL = -1;
    public static final String SILENT = "";
    /** Vanilla crops grow only in this much light, so a rule beside a darker one would tick it for nothing. */
    public static final int LIGHT_TO_GROW = 9;

    public Reaction {
        with = List.copyOf(with);
        when = List.copyOf(when);
    }

    /** A rule the test rig is told nothing about. */
    public Reaction(final String id, final int order, final String gas, final List<Partner> with, final List<Condition> when, final int minLayers,
                    final double chance, final int consume, final int consumeOther, final Result result, final Burst burst,
                    final boolean skipUltrawarm, final String vibration, final int bleachRadius) {
        this(id, order, gas, with, when, minLayers, chance, consume, consumeOther, result, burst, skipUltrawarm, vibration, bleachRadius, null);
    }

    /**
     * What stands in for the partner in the test rig, and what its sign says.
     *
     * @param partner a gas, or one block or fluid by its id; null where the rule needs none or its own first partner will do
     * @param floor   the block under the partner, or null for the rig's own
     * @param layers  the layers of a partner gas, or 0 for as many as lie still
     * @param cells   how many cells of the reacting gas come to the partner, one after another
     * @param expect  what should be seen, or null for a line made from the rule
     */
    public record Rig(Partner partner, String floor, int layers, int cells, String expect) {
    }

    /** Every gas the rule names. */
    public Set<String> gases() {
        final Set<String> named = new HashSet<>();
        named.add(gas);
        with.forEach(p -> {
            if (p instanceof final OfGas g) {
                named.add(g.gas);
            }
        });
        if (result instanceof final MakeGas g) {
            named.add(g.gas);
        }
        return named;
    }

    /** What a neighbour can be asked to be. A {@code ref} is an id, or a tag with its {@code #}. */
    public sealed interface Partner {
    }

    public record OfGas(String gas) implements Partner {
    }

    /** @param growing whether the block must be one that bone meal would still make grow, in raw light of 9 or more */
    public record OfBlock(String ref, Map<String, String> state, boolean growing) implements Partner {
        public OfBlock {
            state = Map.copyOf(state);
        }
    }

    /** @param source whether it must be the fluid's own source block, not a waterlogged one */
    public record OfFluid(String ref, boolean source) implements Partner {
    }

    public sealed interface Result {
        /** Whether it changes a block of the world rather than making gas. */
        default boolean changesBlock() {
            return !(this instanceof MakeGas);
        }
    }

    /**
     * Gas, in the reacting cell or from the partner's.
     *
     * @param layers    at most this many, never more than were used up; 0 for as many as were used up
     * @param ratio     layers made for each used up, rounded down; 0 if {@code layers} says it
     * @param atPartner whether it is placed from the partner gas's cell
     * @param flip      whether the whole reacting cell turns when the partner has no room; consumeOther and burst are then left out
     */
    public record MakeGas(String gas, int layers, double ratio, boolean atPartner, boolean flip) implements Result {
    }

    /** A block in place of the reacting cell or of the partner. */
    public record PutBlock(String block, boolean atPartner) implements Result {
    }

    /** A source of a fluid in place of the reacting cell or of the partner. Water put at the partner of an ultrawarm dimension is air. */
    public record PutFluid(String fluid, boolean atPartner) implements Result {
    }

    /** The partner keeps its block, with these properties changed. */
    public record SetState(Map<String, String> state) implements Result {
        public SetState {
            state = Map.copyOf(state);
        }
    }

    /** The partner is given random ticks, unless it holds lava. */
    public record Tick(int times) implements Result {
    }

    public sealed interface Burst {
    }

    /** An explosion: {@code powerPerLayer} for each layer used up, at most {@code maxPower}. A gas's first rule with
     * one is also what a blast sets off in it, whatever else that rule asks for. */
    public record Explosion(double powerPerLayer, double maxPower, boolean fire, boolean breaksBlocks) implements Burst {
    }

    public record Particles(String particle, int count) implements Burst {
    }
}
