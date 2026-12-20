package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Defs.PestType;
import dev.acemagex.trellis.core.rules.Kinds.Pattern;
import java.util.ArrayList;
import java.util.Optional;

/**
 * Stands in for the pest entities in plain tests, as the numbers check's model moves them: once a second each pest
 * steps straight towards the nearest plant at its speed, and reports {@code Eating} once beside it; a fleeing pest runs
 * from a player within 3 blocks first. Burrowing pests travel under ground and surface to eat. Plain movement through
 * rocks (the model's simplification; the entities path round them).
 */
final class PestWalker {

    private PestWalker() {
    }

    /** One second of movement. {@code px, pz}: the player's position (NaN: none). */
    static void step(final GardenSession s, final double px, final double pz) {
        for (final PestState p : new ArrayList<>(s.pests())) {
            final PestType pt = s.data.pests().get(p.type());
            if (pt.pattern() == Pattern.FLEE && !Double.isNaN(px) && Math.hypot(p.x() - px, p.z() - pz) <= 3) {
                final double dx = p.x() - px;
                final double dz = p.z() - pz;
                final double d = Math.max(1e-6, Math.hypot(dx, dz));
                final double nx = clamp(p.x() + dx / d * pt.speed(), 1, s.width() - 2);
                final double nz = clamp(p.z() + dz / d * pt.speed(), 1, s.depth() - 2);
                if (p.eating() != null) s.pestReport(p.id(), new PestState.Report.StoppedEating());
                s.pestReport(p.id(), new PestState.Report.At(nx, nz));
                continue;
            }
            final PestState now = s.pest(p.id()).orElse(null);
            if (now == null) continue;
            if (now.eating() != null && s.plantAt(now.eating()) != null) continue;
            final Optional<Tile> target = s.nearestPlant(now.x(), now.z());
            if (target.isEmpty()) continue;
            final Tile t = target.get();
            final double d = Math.hypot(t.x() - now.x(), t.z() - now.z());
            if (d > 1.01) {
                final double step = Math.min(pt.speed(), d - 1);
                final double nx = now.x() + (t.x() - now.x()) / d * step;
                final double nz = now.z() + (t.z() - now.z()) / d * step;
                s.pestReport(p.id(), new PestState.Report.At(nx, nz));
                if (d - step > 1.01) continue;
            }
            s.pestReport(p.id(), new PestState.Report.Eating(t));
        }
    }

    private static double clamp(final double v, final double lo, final double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
