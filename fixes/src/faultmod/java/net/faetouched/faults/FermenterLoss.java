package net.faetouched.faults;

import com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterBlockEntity;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A packager unpacks a package into a Bulk Fermenter, through its controller or another of its blocks, whole or after one
 * of its blocks was taken away as a contraption does it.
 */
final class FermenterLoss {

    private static final BlockPos TOP = new BlockPos(0, 1, 0);
    private static final String REBUILT = "controller's place taken by another fermenter";
    private static final BlockPos CORNER = new BlockPos(1, 0, 1);

    static void run(ServerLevel world) {
        ItemStack[] four = wheat(64, 64, 64, 64);
        ItemStack[] mixed = {new ItemStack(Items.WHEAT, 64), new ItemStack(Items.ENDER_PEARL, 16), new ItemStack(Items.ENDER_PEARL, 16),
            new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.WHEAT, 64)};
        unpack(world, "through the controller", TOP, BlockPos.ZERO, null, 0, true, four);
        unpack(world, "through another block", TOP, TOP, null, 0, true, four);
        unpack(world, "through another block, mixed", TOP, TOP, null, 0, true, mixed);
        unpack(world, "through the far corner of a wide one", CORNER, CORNER, null, 0, true, four);
        unpack(world, "over half a stack", TOP, TOP, null, 32, true, wheat(64));
        unpack(world, "one stack", TOP, TOP, null, 0, true, wheat(64));
        unpack(world, "too much for the space", TOP, TOP, null, 64 * 8, false, wheat(64, 64, 64));
        unpack(world, "other block taken away", TOP, BlockPos.ZERO, TOP, 0, false, wheat(64, 64, 64, 64, 64, 64));
        unpack(world, REBUILT, TOP, TOP, BlockPos.ZERO, 0, false, four);
        unpack(world, "controller taken away", TOP, TOP, BlockPos.ZERO, 0, false, four);
    }

    /** The fermenter fills the box from the bottom block to {@code size}. */
    private static void unpack(ServerLevel world, String what, BlockPos size, BlockPos faced, BlockPos taken, int inside,
            boolean fits, ItemStack... stacks) {
        BlockPos bottom = world.getSharedSpawnPos().atY(200);
        for (BlockPos pos : BlockPos.betweenClosed(bottom.offset(-1, -1, -1), bottom.offset(3, 3, 3))) {
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (BlockPos pos : BlockPos.betweenClosed(bottom, bottom.offset(size))) {
            world.setBlock(pos, block("createdieselgenerators:bulk_fermenter"), Block.UPDATE_ALL);
        }
        form(world.getBlockEntity(bottom));
        if (!isController(world, bottom) || isController(world, bottom.offset(size))) {
            throw new IllegalStateException(what + ": the blocks did not join into one fermenter");
        }
        if (taken != null) {
            // As Contraption.removeBlocksFromWorld does it, so the rest is not told.
            world.removeBlockEntity(bottom.offset(taken));
            world.setBlock(bottom.offset(taken), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (what.equals(REBUILT)) {
            BlockPos first = bottom.offset(-1, 0, -1);
            for (BlockPos pos : BlockPos.betweenClosed(first, bottom)) {
                world.setBlock(pos, block("createdieselgenerators:bulk_fermenter"), Block.UPDATE_ALL);
            }
            form(world.getBlockEntity(first));
            if (!isController(world, first) || isController(world, bottom)) {
                throw new IllegalStateException(what + ": the new blocks did not join into one fermenter");
            }
        }
        for (int left = inside; left > 0; left -= 64) {
            ItemStack stack = new ItemStack(Items.WHEAT, Math.min(64, left));
            for (BlockPos pos : BlockPos.betweenClosed(bottom, bottom.offset(size))) {
                stack = ItemHandlerHelper.insertItem(fermenter(world, pos).inventory, stack, false);
            }
        }
        int before = inside(world, bottom, size);

        BlockPos packagerPos = bottom.offset(faced).relative(Direction.EAST);
        world.setBlock(packagerPos, block("create:packager").setValue(BlockStateProperties.FACING, Direction.EAST), Block.UPDATE_ALL);
        int sent = 0;
        for (ItemStack stack : stacks) {
            sent += stack.getCount();
        }
        ItemStack box = PackageItem.containing(Arrays.stream(stacks).map(ItemStack::copy).toList());
        IItemHandler packager = world.getCapability(Capabilities.ItemHandler.BLOCK, packagerPos, null);
        boolean refused;
        try {
            refused = !packager.insertItem(0, box, false).isEmpty();
        } catch (RuntimeException e) {
            Losses.fail("fermenter " + what, "the game would have crashed: " + e);
            return;
        }
        if (refused && fits) {
            Losses.fail("fermenter " + what, "refused, though it fits");
            return;
        }
        Losses.report("fermenter " + what + " (package " + (refused ? "refused" : "taken") + ")", before + sent, inside(world, bottom, size) + (refused ? sent : 0));
    }

    /** What all fermenter blocks around there hold themselves. */
    private static int inside(ServerLevel world, BlockPos bottom, BlockPos size) {
        int items = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bottom.offset(-1, 0, -1), bottom.offset(size))) {
            BulkFermenterBlockEntity part = fermenter(world, pos);
            for (int slot = 0; part != null && slot < part.inventory.getSlots(); slot++) {
                items += part.inventory.getStackInSlot(slot).getCount();
            }
        }
        return items;
    }

    private static BulkFermenterBlockEntity fermenter(ServerLevel world, BlockPos pos) {
        return world.getBlockEntity(pos) instanceof BulkFermenterBlockEntity part ? part : null;
    }

    private static ItemStack[] wheat(int... counts) {
        return Arrays.stream(counts).mapToObj(count -> new ItemStack(Items.WHEAT, count)).toArray(ItemStack[]::new);
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity & IMultiBlockEntityContainer> void form(BlockEntity fermenter) {
        ConnectivityHandler.formMulti((T) fermenter);
    }

    private static boolean isController(ServerLevel world, BlockPos pos) {
        return ((IMultiBlockEntityContainer) world.getBlockEntity(pos)).isController();
    }

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name)).defaultBlockState();
    }

    private FermenterLoss() {
    }
}
