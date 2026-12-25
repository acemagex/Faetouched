package dev.acemagex.effluvia.engine;

import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What a block reads of the gas against it.
 *
 * @param met    whether there was enough of it, and what was asked for could be taken
 * @param faces  the faces that counted
 * @param layers the layers in the cells of those faces, before any were taken
 * @param spent  the layers taken
 */
public record Reading(boolean met, int faces, int layers, int spent) {

    private static final List<String> FACES = List.of("up", "down", "north", "east", "south", "west");

    /**
     * What a reading asks for.
     *
     * @param gases     any of these counts
     * @param faces     the faces read, by name
     * @param minLayers layers a face's cell needs to count
     * @param minFaces  faces that must count
     * @param spend     layers a reading that is met takes, fullest cell first; with fewer there it is not met
     */
    public record Ask(IntSet gases, List<String> faces, int minLayers, int minFaces, int spend) {
    }

    private record Hit(int x, int y, int z, int layers) {
    }

    public static Reading take(final GasLevel level, final int x, final int y, final int z, final Ask ask, final long now) {
        final List<Hit> hits = new ArrayList<>();
        int layers = 0;
        for (final String face : ask.faces) {
            final int a = FACES.indexOf(face);
            final Hit hit = new Hit(x + Pos.DX[a], y + Pos.DY[a], z + Pos.DZ[a], layersFor(level, x + Pos.DX[a], y + Pos.DY[a], z + Pos.DZ[a], ask));
            if (hit.layers >= ask.minLayers) {
                hits.add(hit);
                layers += hit.layers;
            }
        }
        if (hits.isEmpty() || hits.size() < ask.minFaces || layers < ask.spend) {
            return new Reading(false, hits.size(), layers, 0);
        }
        hits.sort(Comparator.comparingInt(Hit::layers).reversed());
        int spent = 0;
        for (final Hit hit : hits) {
            if (spent < ask.spend) {
                spent += level.take(hit.x, hit.y, hit.z, ask.spend - spent, now);
            }
        }
        // Less only if the world refused a write.
        return new Reading(spent == ask.spend, hits.size(), layers, spent);
    }

    private static int layersFor(final GasLevel level, final int x, final int y, final int z, final Ask ask) {
        final int cell = level.cellAt(x, y, z);
        return cell >= 0 && ask.gases.contains(CellAccess.gasOf(cell)) ? CellAccess.layersOf(cell) : 0;
    }
}
