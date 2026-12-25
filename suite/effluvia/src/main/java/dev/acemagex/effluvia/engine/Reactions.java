package dev.acemagex.effluvia.engine;

import static dev.acemagex.effluvia.engine.CellAccess.AIR;
import static dev.acemagex.effluvia.engine.CellAccess.MAX_LAYERS;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Reaction;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/** Tries a cell's reactions and carries out the one that fires. The order of every read, write and random number is part of the behaviour. */
final class Reactions {

    /** Explosions in one tick, all worlds together. A cell over it waits a tick. */
    static final int IGNITIONS_PER_TICK = 2;
    /** Ticks at least until a cell whose reaction missed its chance tries again. */
    static final int RETRY = 10;

    enum Outcome {
        NOTHING, FIRED,
        /** What a rule needs is in place, but its chance missed. */
        MISSED,
        /** An explosion over this tick's limit. */
        WAITS
    }

    private static final int NOBODY = -1;
    private static final int A_BLOCK = -2;

    /**
     * Where a rule fires.
     *
     * @param cell        the reacting cell
     * @param layers      what it holds
     * @param partner     the partner's place, if there is one
     * @param partnerCell what a partner gas's cell holds, or {@link #A_BLOCK} for a block or fluid, or {@link #NOBODY}
     */
    private record Site(long cell, int layers, long partner, int partnerCell) {
        static Site alone(final long cell, final int layers) {
            return new Site(cell, layers, cell, NOBODY);
        }
    }

    private final DoubleSupplier random;
    private int ignitions;

    Reactions(final DoubleSupplier random) {
        this.random = random;
    }

    void newTick() {
        ignitions = 0;
    }

    /** Sets off the gas of a cell a blast has reached. */
    Outcome ignite(final GasLevel level, final long p, final int gas, final int layers, final long now) {
        final Rule r = level.rules.ignition(gas);
        return r == null ? Outcome.NOTHING : fire(level, r, Site.alone(p, layers), now);
    }

    /** Tries the reactions of a cell in order, the ones it is the partner in too. */
    Outcome react(final GasLevel level, final long p, final int gas, final int layers, final long now) {
        final Weather here = new Weather(level, p);
        boolean missed = false;
        for (final Rules.Listed listed : level.rules.of(gas)) {
            final Rule r = listed.rule();
            final Reaction def = r.def();
            if (def.skipUltrawarm() && level.ultraWarm) {
                continue;
            }
            final Site site;
            if (listed.asPartner()) {
                site = findReacting(level, r, p, CellAccess.gas(gas, layers));
            } else {
                site = layers < def.minLayers() ? null : def.with().isEmpty() ? Site.alone(p, layers) : findPartner(level, r, p, layers);
                if (site != null && !here.holds(def.when())) {
                    continue;
                }
            }
            if (site == null) {
                continue;
            }
            if (def.chance() < 1 && random.getAsDouble() >= def.chance()) {
                missed = true;
                continue;
            }
            final Outcome out = fire(level, r, site, now);
            if (out == Outcome.FIRED && def.bleachRadius() > 0) {
                level.around.bleach(Pos.x(site.cell), Pos.y(site.cell), Pos.z(site.cell), def.bleachRadius());
            }
            if (out != Outcome.NOTHING) {
                return out;
            }
        }
        return missed ? Outcome.MISSED : Outcome.NOTHING;
    }

    /** What holds at one cell during one update: each condition is read once, and only when a rule asks. */
    private static final class Weather {
        private final GasLevel level;
        private final long at;
        private int known;
        private int holding;

        Weather(final GasLevel level, final long at) {
            this.level = level;
            this.at = at;
        }

        boolean holds(final List<Condition> when) {
            for (final Condition c : when) {
                final int bit = 1 << c.ordinal();
                if ((known & bit) == 0) {
                    known |= bit;
                    if (level.around.holds(Pos.x(at), Pos.y(at), Pos.z(at), c)) {
                        holding |= bit;
                    }
                }
                if ((holding & bit) == 0) {
                    return false;
                }
            }
            return true;
        }
    }

    /** The first neighbour the cell can react with. */
    private static Site findPartner(final GasLevel level, final Rule r, final long p, final int layers) {
        final List<Reaction.Partner> with = r.def().with();
        for (int a = 0; a < 6; a++) {
            final long n = Pos.offset(p, Pos.DX[a], Pos.DY[a], Pos.DZ[a]);
            for (int k = 0; k < with.size(); k++) {
                final int gas = r.partners()[k];
                if (gas < 0) {
                    if (level.around.matches(Pos.x(n), Pos.y(n), Pos.z(n), with.get(k))) {
                        return new Site(p, layers, n, A_BLOCK);
                    }
                    continue;
                }
                final int cell = level.read(n);
                if (CellAccess.gasOf(cell) == gas) {
                    final Site site = new Site(p, layers, n, cell);
                    if (canPlace(level, r, site)) {
                        return site;
                    }
                }
            }
        }
        return null;
    }

    /** The first neighbour that can react with this cell, {@code p} being the partner. */
    private static Site findReacting(final GasLevel level, final Rule r, final long p, final int held) {
        for (int a = 0; a < 6; a++) {
            final long n = Pos.offset(p, Pos.DX[a], Pos.DY[a], Pos.DZ[a]);
            final int cell = level.read(n);
            if (CellAccess.gasOf(cell) == r.gas() && CellAccess.layersOf(cell) >= r.def().minLayers()) {
                final Site site = new Site(n, CellAccess.layersOf(cell), p, held);
                if (canPlace(level, r, site) && new Weather(level, n).holds(r.def().when())) {
                    return site;
                }
            }
        }
        return null;
    }

    /** Whether a product that belongs at the partner has room there. A partner without room is no partner, unless the rule then turns the reacting cell. */
    private static boolean canPlace(final GasLevel level, final Rule r, final Site s) {
        return !(r.def().result() instanceof final Reaction.MakeGas g) || !g.atPartner() || g.flip() || hasRoomAtPartner(level, r, s);
    }

    /** Counts the reacting cell as room when the rule empties it and the product can reach it. */
    private static boolean hasRoomAtPartner(final GasLevel level, final Rule r, final Site s) {
        final int taken = r.taken(s.layers);
        final LongArrayList cells = level.cellsToFill(s.partner, r.product());
        int room = 0;
        for (int i = 0; i < cells.size(); i++) {
            room += Math.max(0, GasLevel.room(level.read(cells.getLong(i)), r.product()));
        }
        if (taken == s.layers && cells.contains(s.cell)) {
            // Holding the product itself, it was counted above with what is free in it now.
            room += r.product() == r.gas() ? s.layers : MAX_LAYERS;
        }
        return room >= r.made(taken);
    }

    private Outcome fire(final GasLevel level, final Rule r, final Site s, final long now) {
        if (r.explodes()) {
            if (ignitions == IGNITIONS_PER_TICK) {
                return Outcome.WAITS;
            }
            ignitions++;
        }
        level.letGo();
        final Reaction def = r.def();
        final int had = CellAccess.gas(r.gas(), s.layers);
        final int taken = r.taken(s.layers);
        final int left = s.layers - taken;
        int made = r.made(taken);
        final Object own = level.gradeOf(s.cell);
        final Object grade = made == 0 ? null : gradeMade(level, def, s, taken);
        // Set off by a blast there may be no partner: then the product stays where the gas was.
        final boolean atPartner = made > 0 && s.partnerCell >= 0 && def.result() instanceof final Reaction.MakeGas g && g.atPartner();
        final long due = now + GasEngine.pace(level.gases.get(r.gas()));
        if (atPartner) {
            if (!hasRoomAtPartner(level, r, s)) {
                if (!((Reaction.MakeGas) def.result()).flip() || !level.write(s.cell, r.product(), s.layers, had, own)) {
                    return Outcome.NOTHING;
                }
                level.wakeWide(s.cell, due);
                vibrate(level, r, s.cell);
                return Outcome.FIRED;
            }
        }
        final boolean changesPartner = def.result() != null && def.result().changesBlock() && s.partnerCell == A_BLOCK && !isAtSelf(def.result());
        claim(level, r, s, atPartner, changesPartner);
        if (def.result() != null && def.result().changesBlock()) {
            if (!(changesPartner ? changePartner(level, r, s, left, had) : replace(level, def.result(), s, left))) {
                return Outcome.NOTHING;
            }
        } else if (!atPartner && left == 0 && made > 0) {
            final int inCell = Math.min(MAX_LAYERS, made);
            if (!level.write(s.cell, r.product(), inCell, had, grade)) {
                return Outcome.NOTHING;
            }
            made -= inCell;
        } else if (!level.write(s.cell, r.gas(), left, had)) {
            return Outcome.NOTHING;
        }

        boolean partnerChanged = changesPartner || atPartner;
        if (!atPartner) {
            level.letGo();
        }
        if (s.partnerCell >= 0 && def.consumeOther() > 0) {
            final int layers = CellAccess.layersOf(s.partnerCell);
            partnerChanged |= level.write(s.partner, CellAccess.gasOf(s.partnerCell), Math.max(0, layers - def.consumeOther()), s.partnerCell);
        }
        level.letGo();
        if (made > 0) {
            // What finds no room beside the reacting cell is lost.
            level.add(atPartner ? s.partner : s.cell, r.product(), made, grade, now);
        }
        burst(level, def.burst(), s.cell, taken);
        level.wakeWide(s.cell, due);
        if (partnerChanged) {
            level.wakeWide(s.partner, due);
        }
        vibrate(level, r, s.cell);
        return Outcome.FIRED;
    }

    /** What is made has the grade of the gas used up for it: of both gases, where the partner loses some too, mixed as any two are. */
    private static Object gradeMade(final GasLevel level, final Reaction def, final Site s, final int taken) {
        final Object own = level.gradeOf(s.cell);
        if (s.partnerCell < 0 || def.consumeOther() == 0) {
            return own;
        }
        final Object other = level.gradeOf(s.partner);
        return own == null && other == null ? null : level.grading.merge(own, taken, other, Math.min(def.consumeOther(), CellAccess.layersOf(s.partnerCell)));
    }

    /** The reacting cell is written first. Closed meanwhile is what may be written after it, and all the room a product at the partner counts on. */
    private static void claim(final GasLevel level, final Rule r, final Site s, final boolean atPartner, final boolean changesPartner) {
        if (atPartner) {
            level.cellsToFill(s.partner, r.product()).forEach(level::claim);
        } else if (s.partnerCell >= 0) {
            level.claim(s.partner);
        }
        if (changesPartner) {
            level.claim(s.cell);
        }
    }

    private static boolean isAtSelf(final Reaction.Result result) {
        return result instanceof final Reaction.PutBlock b && !b.atPartner() || result instanceof final Reaction.PutFluid f && !f.atPartner();
    }

    /** The whole reacting cell becomes a block or a fluid. */
    private static boolean replace(final GasLevel level, final Reaction.Result result, final Site s, final int left) {
        if (left > 0 || !isAtSelf(result)) {
            return false;
        }
        level.forgetStill(s.cell);
        if (!level.around.put(Pos.x(s.cell), Pos.y(s.cell), Pos.z(s.cell), result)) {
            return false;
        }
        level.grade(s.cell, null);
        return true;
    }

    /** Uses the gas up first, and gives it back if the world refuses the block. */
    private static boolean changePartner(final GasLevel level, final Rule r, final Site s, final int left, final int had) {
        final Reaction.Result result = r.def().result();
        final int x = Pos.x(s.partner);
        final int y = Pos.y(s.partner);
        final int z = Pos.z(s.partner);
        final Object grade = level.gradeOf(s.cell);
        if (!level.around.canPut(x, y, z, result) || left < s.layers && !level.write(s.cell, r.gas(), left, had)) {
            return false;
        }
        if (level.around.put(x, y, z, result)) {
            return true;
        }
        if (left < s.layers) {
            level.write(s.cell, r.gas(), s.layers, left == 0 ? AIR : CellAccess.gas(r.gas(), left), grade);
        }
        return false;
    }

    private static void burst(final GasLevel level, final Reaction.Burst burst, final long at, final int taken) {
        switch (burst) {
            case null -> {
            }
            case final Reaction.Explosion e -> level.around.explode(Pos.x(at), Pos.y(at), Pos.z(at),
                    Math.min(e.maxPower(), e.powerPerLayer() * taken), e.fire(), e.breaksBlocks());
            case final Reaction.Particles p -> level.around.particles(Pos.x(at), Pos.y(at), Pos.z(at), p.particle(), p.count());
        }
    }

    private static void vibrate(final GasLevel level, final Rule r, final long at) {
        if (!r.event().equals(Reaction.SILENT)) {
            level.vibrate(at, r.event());
        }
    }
}
