package net.faetouched.fixes.fix.dieselgenerators;

import com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** Which block of a Bulk Fermenter takes a package for the whole (fix {@code fermenter_packages}). */
public final class FermenterPart {

    /**
     * The controller of the fermenter this block belongs to. None if a block of it is gone, as after a contraption took
     * part of it away: its inventory still has a slot for that block, and what goes in there is deleted. None either if a
     * block of another fermenter stands where the controller was.
     */
    @Nullable
    public static BlockEntity controllerOf(@Nullable BlockEntity block) {
        if (!(block instanceof BulkFermenterBlockEntity part)) {
            return block;
        }
        BulkFermenterBlockEntity controller = part.getControllerBE();
        return controller != null && controller.isController() && isWhole(controller) ? controller : null;
    }

    private static boolean isWhole(BulkFermenterBlockEntity controller) {
        BlockPos first = controller.getBlockPos();
        int across = controller.getWidth() - 1;
        for (BlockPos pos : BlockPos.betweenClosed(first, first.offset(across, controller.getHeight() - 1, across))) {
            if (!(controller.getLevel().getBlockEntity(pos) instanceof BulkFermenterBlockEntity)) {
                return false;
            }
        }
        return true;
    }

    private FermenterPart() {
    }
}
