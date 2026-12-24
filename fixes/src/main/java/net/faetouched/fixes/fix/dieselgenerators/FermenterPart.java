package net.faetouched.fixes.fix.dieselgenerators;

import com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Which block of a Bulk Fermenter holds the settings of the whole (fix {@code fermenter_packages}). */
public final class FermenterPart {

    /** The controller of the fermenter this block belongs to; the block itself if it has none, or is no fermenter. */
    public static BlockEntity controllerOf(BlockEntity block) {
        BlockEntity controller = block instanceof BulkFermenterBlockEntity part ? part.getControllerBE() : null;
        return controller == null ? block : controller;
    }

    private FermenterPart() {
    }
}
