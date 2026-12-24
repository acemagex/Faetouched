package net.faetouched.faults;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import java.util.ArrayList;
import java.util.List;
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

/** A packager unpacks wheat into a Bulk Fermenter two blocks high, through its controller or through its other block. */
final class FermenterLoss {

    static void run(ServerLevel world) {
        BlockPos bottom = world.getSharedSpawnPos().atY(200);
        unpack(world, bottom, true, 0, 64, 64, 64, 64);
        unpack(world, bottom, false, 0, 64, 64, 64, 64);
        unpack(world, bottom, false, 32, 64);
        unpack(world, bottom, false, 0, 64);
        // Ten slots: this one does not fit, so the package must stay whole.
        unpack(world, bottom, false, 64 * 8, 64, 64, 64);
    }

    private static void unpack(ServerLevel world, BlockPos bottom, boolean throughController, int inside, int... stacks) {
        for (BlockPos pos : BlockPos.betweenClosed(bottom.offset(-1, -1, -1), bottom.offset(1, 3, 1))) {
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockState fermenter = block("createdieselgenerators:bulk_fermenter");
        world.setBlock(bottom, fermenter, Block.UPDATE_ALL);
        world.setBlock(bottom.above(), fermenter, Block.UPDATE_ALL);
        form(world.getBlockEntity(bottom));
        boolean[] controllers = {isController(world, bottom), isController(world, bottom.above())};

        IItemHandler shared = world.getCapability(Capabilities.ItemHandler.BLOCK, bottom, null);
        for (int left = inside, slot = 0; left > 0; left -= 64, slot++) {
            ((net.neoforged.neoforge.items.IItemHandlerModifiable) shared).setStackInSlot(slot, new ItemStack(Items.WHEAT, Math.min(64, left)));
        }
        BlockPos faced = throughController ? bottom : bottom.above();
        BlockPos packagerPos = faced.relative(Direction.EAST);
        world.setBlock(packagerPos, block("create:packager").setValue(BlockStateProperties.FACING, Direction.EAST), Block.UPDATE_ALL);

        List<ItemStack> wheat = new ArrayList<>();
        int sent = 0;
        for (int count : stacks) {
            wheat.add(new ItemStack(Items.WHEAT, count));
            sent += count;
        }
        ItemStack box = PackageItem.containing(wheat);
        IItemHandler packager = world.getCapability(Capabilities.ItemHandler.BLOCK, packagerPos, null);
        boolean refused = !packager.insertItem(0, box, false).isEmpty();
        int stored = 0;
        IItemHandler after = world.getCapability(Capabilities.ItemHandler.BLOCK, bottom, null);
        for (int slot = 0; slot < after.getSlots(); slot++) {
            stored += after.getStackInSlot(slot).getCount();
        }
        Losses.report("fermenter (controllers " + controllers[0] + "/" + controllers[1] + ", through the "
                + (throughController ? "controller" : "other block") + ", " + inside + " inside, " + stacks.length
                + " stacks sent, package " + (refused ? "refused" : "taken") + ")", inside + sent, stored + (refused ? sent : 0));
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
