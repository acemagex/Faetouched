package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.BlockFace;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The x-ray guide's wireframe (0.16.1, B-192, the author: "it would be helpful for it to also have a wireframe outline,
 * so it's easier to discern the structure of the staff"): the guide's own shell faces, read as faces of cells in the
 * body's cell units, outlined by 0.15.0's {@link FaceEdges} with flat joins left out, so the staff's shape shows with
 * its corners. Kept for one mesh: a new mesh (the guide's cells changed) works them out again. Pure. Internal.
 */
final class GuideWireframe {

    /** A lighter shade of the guide's colour for its lines: halfway to white. */
    static int lineRgb(final int rgb) {
        final int r = rgb >> 16 & 255;
        final int g = rgb >> 8 & 255;
        final int b = rgb & 255;
        return (r + 255) / 2 << 16 | (g + 255) / 2 << 8 | (b + 255) / 2;
    }

    private int[] forFaces;
    private List<FaceEdges.Edge> edges = List.of();

    /** The edges of a guide shell's faces (as {@link CellMesher} packs them), worked out once per mesh. */
    List<FaceEdges.Edge> edges(final int[] guideFaces) {
        if (guideFaces != forFaces) {
            edges = of(guideFaces);
            forFaces = guideFaces;
        }
        return edges;
    }

    /** The edges of a guide shell's faces, flat joins left out. */
    static List<FaceEdges.Edge> of(final int[] guideFaces) {
        final Set<BlockFace> faces = new LinkedHashSet<>();
        for (final int f : guideFaces) {
            faces.add(new BlockFace(new BlockPos(CellMesher.x(f), CellMesher.y(f), CellMesher.z(f)), Direction.from3DDataValue(CellMesher.dir(f))));
        }
        return FaceEdges.edges(faces, false);
    }
}
