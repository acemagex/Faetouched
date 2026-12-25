package net.faetouched.fixes.fix.biomesoplenty;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;

/** The two calls the game's own chest boat makes when it is saved and loaded (fix {@code bop_chest_boat_contents}). */
public final class ChestBoatContents {

    public static void save(Entity boat, CompoundTag saved) {
        ((ContainerEntity) boat).addChestVehicleSaveData(saved, boat.registryAccess());
    }

    public static void load(Entity boat, CompoundTag saved) {
        ((ContainerEntity) boat).readChestVehicleSaveData(saved, boat.registryAccess());
    }

    private ChestBoatContents() {
    }
}
