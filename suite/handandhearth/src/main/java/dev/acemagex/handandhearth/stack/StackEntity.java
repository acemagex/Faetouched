package dev.acemagex.handandhearth.stack;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.SlotsEntity;
import dev.acemagex.handandhearth.host.SlotsParts;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Part;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What a stack keeps. A layer is a slot, the lowest first, with no gaps: only the top one is reached, and the next goes on it. What a player sees is in the block state. */
public final class StackEntity extends SlotsEntity {

    /** Who asks, in Heddle's touch questions. */
    public static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("handandhearth", "stack");
    /** The one part: what is sent here goes on top. */
    private static final String TOP = "top";
    /** Deep inside the block, whose own shape the crosshair always meets first. */
    private static final Vec3 INSIDE = new Vec3(0, 1 / 32.0, 0);
    private static final double SMALL = 1 / 64.0;
    private static final double LAYER = 2 / 16.0;
    private static final double ARROW = 0.25;
    /** From the middle of the top to the middle of the arrow, both ways: a stack has no front, and its middle is where one clicks. */
    private static final double CORNER = 0.5 - ARROW / 2;

    public StackEntity(final BlockPos pos, final BlockState state) {
        super(HearthBlocks.STACK.get(), pos, state, ASKER, StackBlock.MOST);
    }

    public int layers() {
        int n = 0;
        while (n < count() && !free(n)) n++;
        return n;
    }

    @Override
    protected StackBlock block() {
        return (StackBlock) getBlockState().getBlock();
    }

    @Override
    protected boolean opens(final int slot) {
        return slot == layers();
    }

    @Override
    protected boolean reaches(final int slot) {
        return slot == layers() - 1;
    }

    @Override
    public String name(final int slot) {
        return "layer_" + slot;
    }

    /** Its readings are taken above it: a full stack would shade itself. */
    @Override
    protected BlockPos from() {
        return worldPosition.above();
    }

    /** Puts into the block state what can be seen: how many layers, and how the top one stands. A heap with none is gone. */
    @Override
    protected void show() {
        final BlockState is = getBlockState();
        final int layers = layers();
        if (layers == 0 && !block().stays()) {
            level.removeBlock(worldPosition, false);
            return;
        }
        final BlockState now = is.setValue(StackBlock.LAYERS, layers).setValue(StackBlock.STANDS, Stands.of(stands(layers - 1)));
        // whoever stands on it would sink into a new layer
        if (now != is) level.setBlock(worldPosition, Block.pushEntitiesUp(is, now, level, worldPosition), Block.UPDATE_ALL);
        super.show();
    }

    // ---- its parts: for sending alone, since its shape shows and takes everything else -----------------------------------

    @Override
    protected boolean byParts() {
        return false;
    }

    @Override
    protected int[] worked() {
        return new int[] {Math.max(0, layers() - 1)};
    }

    @Override
    protected String key(final int slot) {
        return TOP;
    }

    @Override
    protected OptionalInt slot(final String part) {
        return part.equals(TOP) && layers() < count() ? OptionalInt.of(layers()) : OptionalInt.empty();
    }

    /** What is about to be sent here is shown lying on top. */
    @Override
    protected Part part(final int slot) {
        return Part.at(TOP, INSIDE, SMALL, SMALL).posed(new PropPose(new Vec3(0, height() + 1 / 32.0, 0), new Vector3f(-90, 0, 0), 0.75F, SlotsParts.MIDDLE));
    }

    @Override
    protected Part arrow() {
        return Part.at(SlotsParts.SEND, new Vec3(CORNER, height(), CORNER), ARROW, LAYER / 2).asArrow();
    }

    private double height() {
        return Math.max(LAYER / 2, layers() * LAYER);
    }

    // ---- by the top ----------------------------------------------------------------------------------------------------

    /** Whether one more of this would be laid on top. */
    public boolean takes(final ItemStack stack) {
        return takes(layers(), stack);
    }

    /** Lays one of these on top (server); only what {@link #takes} says yes to. */
    public void lay(final ItemStack stack) {
        lay(layers(), stack);
    }
}
