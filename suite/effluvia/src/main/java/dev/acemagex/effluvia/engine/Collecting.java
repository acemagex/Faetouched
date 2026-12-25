package dev.acemagex.effluvia.engine;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.Reaction;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

/** What a gas collector does at each of its turns: it draws from the clouds against it, then from blocks that give gas. */
public final class Collecting {

    /** Ticks between two turns of one collector. */
    public static final int EVERY = 10;
    /** Takes any gas. */
    public static final int ANY = -1;
    /** Takes no gas at all, as a filter for one that is not run. */
    public static final int NONE = -2;

    /** The collector's tank, in layers. */
    public interface Tank {
        /** How many of so many layers of this gas and this grade would go in now. */
        int room(int gas, Object grade, int layers);

        void add(int gas, Object grade, int layers);
    }

    /**
     * A block that gives gas to a collector touching it.
     *
     * @param chance that one face gives a layer at one turn
     * @param when   what must hold at the block, the cheapest to read first
     */
    public record Source(int gas, Reaction.Partner block, double chance, List<Condition> when) {
    }

    private Collecting() {
    }

    /** The intakes of these definitions, but for those of a gas they do not have. */
    public static List<Source> sources(final Definitions d) {
        final List<Source> sources = new ArrayList<>();
        for (final Definitions.Intake i : d.intakes()) {
            if (d.gasIndex(i.gas()) < 0) {
                continue;
            }
            sources.add(new Source(d.gasIndex(i.gas()), new Reaction.OfBlock(i.block(), Map.of(), false), Math.min(1, (double) EVERY / i.every()),
                    i.when().stream().sorted(Comparator.comparingInt(c -> c.cost)).toList()));
        }
        return List.copyOf(sources);
    }

    /**
     * One turn. Every face draws at most one layer from a cloud, and at most one from a block.
     *
     * @param only the one gas it may take, or {@link #ANY}
     */
    public static void turn(final GasLevel level, final int x, final int y, final int z, final Tank tank, final int only, final List<Source> sources,
                            final DoubleSupplier random, final long now) {
        for (int a = 0; a < 6; a++) {
            final int atX = x + Pos.DX[a];
            final int atY = y + Pos.DY[a];
            final int atZ = z + Pos.DZ[a];
            final int cell = level.cellAt(atX, atY, atZ);
            // Asked before the layer is taken: with the last one the cell forgets it.
            final Object grade = level.gradeAt(atX, atY, atZ);
            if (cell >= 0 && wants(tank, only, CellAccess.gasOf(cell), grade) && level.take(atX, atY, atZ, 1, now) == 1) {
                tank.add(CellAccess.gasOf(cell), grade, 1);
            }
        }
        for (int a = 0; a < 6; a++) {
            drawFromBlock(level, x + Pos.DX[a], y + Pos.DY[a], z + Pos.DZ[a], tank, only, sources, random);
        }
    }

    private static void drawFromBlock(final GasLevel level, final int x, final int y, final int z, final Tank tank, final int only,
                                      final List<Source> sources, final DoubleSupplier random) {
        for (final Source s : sources) {
            if (wants(tank, only, s.gas, null) && level.around.matches(x, y, z, s.block) && random.getAsDouble() < s.chance
                    && s.when.stream().allMatch(c -> level.around.holds(x, y, z, c))) {
                tank.add(s.gas, null, 1);
                return;
            }
        }
    }

    private static boolean wants(final Tank tank, final int only, final int gas, final Object grade) {
        return room(tank, only, gas, grade, 1) == 1;
    }

    private static int room(final Tank tank, final int only, final int gas, final Object grade, final int layers) {
        return only == ANY || only == gas ? tank.room(gas, grade, layers) : 0;
    }

    /**
     * Fills the tank out of one cell, which need not touch the collector: another mod's fan brings the gas there.
     *
     * @return the layers that went in
     */
    public static int draw(final GasLevel level, final long from, final Tank tank, final int only, final int layers, final long now) {
        final int x = Pos.x(from);
        final int y = Pos.y(from);
        final int z = Pos.z(from);
        final int cell = level.cellAt(x, y, z);
        if (cell < 0 || layers <= 0) {
            return 0;
        }
        final Object grade = level.gradeAt(x, y, z);
        final int fits = room(tank, only, CellAccess.gasOf(cell), grade, Math.min(layers, CellAccess.layersOf(cell)));
        final int drawn = level.take(x, y, z, fits, now);
        if (drawn > 0) {
            tank.add(CellAccess.gasOf(cell), grade, drawn);
        }
        return drawn;
    }
}
