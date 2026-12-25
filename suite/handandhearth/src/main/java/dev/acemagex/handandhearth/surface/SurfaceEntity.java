package dev.acemagex.handandhearth.surface;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.SlotsEntity;
import dev.acemagex.handandhearth.host.SlotsParts;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Part;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What a surface keeps: things in places of their own, each worked by itself. All of it is drawn and worked as Helve's parts. */
public final class SurfaceEntity extends SlotsEntity {

    /** Who asks, in Heddle's touch questions; and the kind of Helve's surface. */
    public static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("handandhearth", "surface");
    private static final String SLOT = "slot_";
    /** How high a place reaches above the top, for the crosshair. */
    private static final double HIGH = 0.125;
    /** How much of its place a thing takes. */
    private static final double FILLS = 0.9;
    private static final double ARROW = 0.3;

    public SurfaceEntity(final BlockPos pos, final BlockState state) {
        super(HearthBlocks.SURFACE.get(), pos, state, ASKER, ((SurfaceBlock) state.getBlock()).grid().count());
    }

    private Grid grid() {
        return ((SurfaceBlock) getBlockState().getBlock()).grid();
    }

    private Direction front() {
        return getBlockState().getValue(SurfaceBlock.FACING);
    }

    @Override
    protected boolean opens(final int slot) {
        return true;
    }

    @Override
    protected boolean reaches(final int slot) {
        return true;
    }

    /** Its readings are taken above it: a full block would shade itself. */
    @Override
    protected BlockPos from() {
        return worldPosition.above();
    }

    @Override
    public String name(final int slot) {
        return key(slot);
    }

    // ---- its parts -----------------------------------------------------------------------------------------------------

    @Override
    protected boolean byParts() {
        return true;
    }

    @Override
    protected int[] worked() {
        return IntStream.range(0, count()).toArray();
    }

    @Override
    protected String key(final int slot) {
        return SLOT + slot;
    }

    @Override
    protected OptionalInt slot(final String part) {
        return IntStream.range(0, count()).filter(k -> key(k).equals(part)).findFirst();
    }

    @Override
    protected Part part(final int slot) {
        final Grid grid = grid();
        final PropModel model = model(slot).orElse(null);
        final double size = Math.min(grid.wide(), grid.back()) * FILLS;
        final Part bare = Part.at(key(slot), grid.at(slot, front()), size, HIGH);
        final Part part = new Part(bare.key(), grid.box(slot, front(), HIGH), bare.model(), pose(model, grid.at(slot, front()), size), bare.alpha(), false);
        return model == null ? part : part.showing(model);
    }

    /** A flat thing lies on its back with its top away from the front; a block and a model of its own stand on the surface. An empty place is posed as for a flat thing. */
    private PropPose pose(final PropModel model, final Vec3 at, final double size) {
        final float yaw = -front().toYRot();
        if (model instanceof PropModel.Item i && i.stack().getItem() instanceof BlockItem) return new PropPose(at.add(0, size / 4, 0), new Vector3f(0, yaw, 0), (float) size / 2, Vec3.ZERO);
        if (model == null || model instanceof PropModel.Item) return new PropPose(at.add(0, size / 32, 0), new Vector3f(-90, yaw, 0), (float) size, Vec3.ZERO);
        return PropPose.DEFAULT.withOffset(at).withTurn(new Vector3f(0, yaw, 0)).withScale((float) size);
    }

    /** On the free edge of the top before the first row, or before the block itself where there is none. */
    @Override
    protected Part arrow() {
        final Grid grid = grid();
        final double back = Math.max(grid.margin(), 0.1);
        final Vec3 middle = Grid.turned(0, grid.height(), 0.5 - grid.margin() + back / 2, front());
        final Part arrow = Part.at(SlotsParts.SEND, middle, ARROW, HIGH / 2).asArrow();
        return new Part(arrow.key(), Grid.box(middle, ARROW, back, HIGH / 2, front()), arrow.model(), arrow.pose(), arrow.alpha(), true);
    }

    /** A block that is turned has its places elsewhere. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(final BlockState state) {
        final Direction before = front();
        super.setBlockState(state);
        if (before != front()) moved();
    }
}
