package dev.acemagex.stint.work;

import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * How a client brings its copy of a workpiece's grid up to the server's (knowledge/archive/suite-api-sketches/stint/api-sketch-0.7.md, section 2.4),
 * pure: from the changes an update packet carries, the ones that follow on from the client's version, in order, when they reach the
 * server's version exactly; otherwise nothing (the caller takes the grid whole). Never half-applied.
 */
public final class Sync {

    private Sync() {
    }

    /**
     * Applies to {@code grid} the run of {@code changes} that starts at its version and ends at {@code toVersion}, all of
     * the grid {@code toId}. Returns the changes applied (empty when the grid already stands there), or null when no
     * such run is in the list (another grid, a gap, a version past the server's): then {@code grid} is untouched.
     */
    public static List<CellChanges> apply(final CellGrid grid, final List<CellChanges> changes, final long toId, final int toVersion) {
        if (grid.id() != toId) return null;
        if (grid.version() == toVersion) return List.of();
        final List<CellChanges> run = new ArrayList<>();
        int at = grid.version();
        for (final CellChanges c : changes) {
            if (c.grid() != toId || c.from() < at) continue;
            if (c.from() != at) return null;
            run.add(c);
            at = c.to();
            if (at == toVersion) break;
        }
        if (at != toVersion || run.isEmpty()) return null;
        final CellGrid trial = grid.copy();
        for (final CellChanges c : run) if (!trial.apply(c)) return null;
        for (final CellChanges c : run) grid.apply(c);
        return run;
    }
}
