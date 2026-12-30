package dev.acemagex.cantrip.api.block;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * The staff stand: it holds one staff upright, for everybody to see. There a player reads each part of it, sets gems on its faces and
 * takes them off, turns it, and compares it with the staff in their hand or on another stand nearby. Its {@code facing} is where the
 * staff's first face points, and changes when the staff is turned.
 */
public class StaffStandBlock extends WorkshopBlock {

    public StaffStandBlock(final Properties properties) {
        super(properties, 4);
    }

    /**
     * For a pack that gives its {@link WorkstationBlock} up: from now on the workstation's name is one more name of a stand, in worlds,
     * chests and commands alike, for the block and for its item. What lay in a workstation stays: one staff stands on the stand, and the
     * rest lies at its foot until somebody takes it. Called while blocks are registered, and instead of registering the workstation.
     */
    public static void takesOver(final ResourceLocation workstation, final ResourceLocation stand) {
        BuiltInRegistries.BLOCK.addAlias(workstation, stand);
        BuiltInRegistries.ITEM.addAlias(workstation, stand);
    }
}
