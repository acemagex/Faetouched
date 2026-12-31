package dev.acemagex.handandhearth.surface;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.SlotsEntity;
import dev.acemagex.handandhearth.host.SlotsParts;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Part;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What a surface keeps: things in places of their own, each worked by itself. All of it is drawn and worked as Helve's parts. */
public class SurfaceEntity extends SlotsEntity {

    /** Who asks, in Heddle's touch questions; and the kind of Helve's surface. */
    public static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("handandhearth", "surface");
    private static final String SLOT = "slot_";
    /** How much of its place a thing takes. */
    private static final double FILLS = 0.9;

    /** How many there were to take when a comparator was last told; less than 0 before the first look. */
    private int told = -1;

    public SurfaceEntity(final BlockPos pos, final BlockState state) {
        this(HearthBlocks.SURFACE.get(), pos, state, ASKER);
    }

    protected SurfaceEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state, final ResourceLocation asker) {
        super(type, pos, state, asker, ((SurfaceBlock) state.getBlock()).spots().count());
    }

    private Spots spots() {
        return ((SurfaceBlock) getBlockState().getBlock()).spots();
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

    /** What starts by itself grows in every free place. */
    @Override
    protected final boolean begins(final int slot) {
        return true;
    }

    /** What has grown is there to take without a turn of its stage, so a comparator has to be told. */
    @Override
    protected void show() {
        super.show();
        final int now = lying();
        if (now != told && told >= 0) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        told = now;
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
    public Part part(final int slot) {
        final Spots spots = spots();
        final PropModel model = model(slot).orElse(null);
        final Part part = new Part(key(slot), spots.box(slot, front()), Optional.empty(), pose(model, spots.at(slot, front()), spots.size(slot) * FILLS), 1, false);
        return model == null ? part : part.showing(model);
    }

    /** A flat thing lies on its back with its top away from the front; a block and a model of its own stand on the surface. An empty place is posed as for a flat thing. */
    private PropPose pose(final PropModel model, final Vec3 at, final double size) {
        final float yaw = -front().toYRot();
        if (model instanceof PropModel.Item i && i.stack().getItem() instanceof BlockItem) return new PropPose(at.add(0, size / 4, 0), new Vector3f(0, yaw, 0), (float) size / 2, SlotsParts.MIDDLE);
        if (model == null || model instanceof PropModel.Item) return new PropPose(at.add(0, size / 32, 0), new Vector3f(-90, yaw, 0), (float) size, SlotsParts.MIDDLE);
        return PropPose.DEFAULT.withOffset(at).withTurn(new Vector3f(0, yaw, 0)).withScale((float) size);
    }

    @Override
    protected Part arrow() {
        final Spots spots = spots();
        return new Part(SlotsParts.SEND, spots.arrowBox(front()), Optional.empty(), new PropPose(spots.arrow(front()), new Vector3f(), 1, Vec3.ZERO), 1, true);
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
