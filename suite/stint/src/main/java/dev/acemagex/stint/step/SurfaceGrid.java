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
 * A {@link TraceSurface} as something to pick (0.17.0): one layer of cells, {@link #RESOLUTION} to a block, its front on the
 * surface. Heddle's pick reports a point of a face volume only within that face's block, but the cell hit whatever its size,
 * so the server works the point out from the cell alone. The same on both sides. Internal.
 */
public final class SurfaceGrid {

    public static final int RESOLUTION = 32;
    /** The volume's key. */
    public static final String KEY = "surface";

    private SurfaceGrid() {
    }

    private static int cells(final double blocks) {
        return Math.max(1, (int) Math.round(blocks * RESOLUTION));
    }

    /** The surface's corner where u and v are least. */
    private static Vec3 corner(final TraceSurface s) {
        return s.point(-cells(s.width()) / 2.0 / RESOLUTION, -cells(s.height()) / 2.0 / RESOLUTION);
    }

    /** Where a cell's front lies in the world; empty for no cell of this surface. */
    public static Optional<Vec3> at(final TraceSurface s, final int cell) {
        final int wide = cells(s.width());
        final int high = cells(s.height());
        if (cell < 0 || cell >= wide * high) return Optional.empty();
        final CellGrid layout = CellGrid.empty(RESOLUTION, wide, 1, high);
        return Optional.of(world(s, new Vec3((layout.x(cell) + 0.5) / RESOLUTION, 0, (layout.z(cell) + 0.5) / RESOLUTION)));
    }

    /** A point of the volume's own frame (x along u, z along v from the corner) on the surface, in the world. */
    public static Vec3 world(final TraceSurface s, final Vec3 local) {
        return corner(s).add(AnchorFrames.uAxis(s.side()).scale(local.x)).add(AnchorFrames.vAxis(s.side()).scale(local.z));
    }

    /** What the holder picks. Its anchor is only what the reach is measured to: the face of the block the surface's middle is in. */
    public static PickVolume volume(final TraceSurface s, final PickInput input) {
        final Vec3 in = new Vec3(s.side().getStepX(), s.side().getStepY(), s.side().getStepZ()).scale(-1.0 / RESOLUTION);
        final Anchor.Face at = new Anchor.Face(BlockPos.containing(s.centre().add(in)), s.side(), 0.5F, 0.5F);
        // the layer lies behind the surface, so its front is on it
        final Vec3 offset = AnchorFrames.toLocal(AnchorFrames.of(at), corner(s).add(in));
        return new PickVolume(KEY, at, new PropPose(offset, new Vector3f(), 1F, Vec3.ZERO),
                new PickShape.Cells(CellGrid.full(RESOLUTION, cells(s.width()), 1, cells(s.height())).snapshot()), input);
    }
}
