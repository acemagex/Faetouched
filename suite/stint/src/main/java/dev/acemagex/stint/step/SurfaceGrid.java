package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.stint.api.TraceSurface;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A {@link TraceSurface} as something to pick (0.23.0): one layer of cells, {@link #RESOLUTION} to a block, its front on the
 * surface. Heddle's pick reports a point of a face volume only within that face's block, but the cell hit whatever its size,
 * so the server works the point out from the cell alone. The same on both sides. A narrow surface (0.31.0) has finer cells: the
 * same grid, of more cells, shown smaller. Internal.
 */
public final class SurfaceGrid {

    public static final int RESOLUTION = 32;
    /** The volume's key. */
    public static final String KEY = "surface";
    /** A surface less wide or less high than this has finer cells, as many along a side as {@link #MOST}. */
    private static final double NARROW = 0.5;
    private static final int MOST = 128;

    private SurfaceGrid() {
    }

    /** Cells to a block on this surface. */
    static int fineness(final TraceSurface s) {
        int fine = RESOLUTION;
        while (Math.min(s.width(), s.height()) < NARROW && fine < 8 * RESOLUTION && Math.max(s.width(), s.height()) * fine * 2 <= MOST) fine *= 2;
        return fine;
    }

    private static int cells(final double blocks, final int fine) {
        return Math.max(1, (int) Math.round(blocks * fine));
    }

    /** The surface's corner where u and v are least. */
    private static Vec3 corner(final TraceSurface s) {
        final int fine = fineness(s);
        return s.point(-cells(s.width(), fine) / 2.0 / fine, -cells(s.height(), fine) / 2.0 / fine);
    }

    /** Where a cell's front lies in the world; empty for no cell of this surface. */
    public static Optional<Vec3> at(final TraceSurface s, final int cell) {
        final int fine = fineness(s);
        final int wide = cells(s.width(), fine);
        final int high = cells(s.height(), fine);
        if (cell < 0 || cell >= wide * high) return Optional.empty();
        final CellGrid layout = CellGrid.empty(RESOLUTION, wide, 1, high);
        return Optional.of(world(s, new Vec3((layout.x(cell) + 0.5) / RESOLUTION, 0, (layout.z(cell) + 0.5) / RESOLUTION)));
    }

    /** A point of the volume's own frame (x along u, z along v from the corner) on the surface, in the world. */
    public static Vec3 world(final TraceSurface s, final Vec3 local) {
        final double scale = (double) RESOLUTION / fineness(s);
        return corner(s).add(AnchorFrames.uAxis(s.side()).scale(local.x * scale)).add(AnchorFrames.vAxis(s.side()).scale(local.z * scale));
    }

    /** What the holder picks. Its anchor is only what the reach is measured to: the face of the block the surface's middle is in. */
    public static PickVolume volume(final TraceSurface s, final PickInput input) {
        final int fine = fineness(s);
        final Vec3 in = new Vec3(s.side().getStepX(), s.side().getStepY(), s.side().getStepZ()).scale(-1.0 / fine);
        final Anchor.Face at = new Anchor.Face(BlockPos.containing(s.centre().add(in)), s.side(), 0.5F, 0.5F);
        // the layer lies behind the surface, so its front is on it
        final Vec3 offset = AnchorFrames.toLocal(AnchorFrames.of(at), corner(s).add(in));
        return new PickVolume(KEY, at, new PropPose(offset, new Vector3f(), (float) RESOLUTION / fine, Vec3.ZERO),
                new PickShape.Cells(CellGrid.full(RESOLUTION, cells(s.width(), fine), 1, cells(s.height(), fine)).snapshot()), input);
    }
}
