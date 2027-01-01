package net.faetouched.fixes.fix.worldpreview;

import com.faboslav.structurify.common.api.StructurifyStructure;
import com.faboslav.structurify.common.events.common.UpdateRegistriesEvent;
import com.faboslav.structurify.common.registry.StructurifyRegistryManagerProvider;
import com.faboslav.structurify.common.registry.StructurifyRegistryUpdater;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.Structure;
import terrablender.util.LevelUtils;

/**
 * Fix {@code world_preview_quiet_server}: what World Preview's map needs of a server's start, done for the stand-in
 * alone. NeoForge's announcement does far more: it makes the stand-in the game's current server, reads every mod's
 * server settings anew and tells every mod, and at the end it takes all of that away again, from a running world too.
 *
 * <p>NeoForge's own biome and structure changes are left out. In this pack the first touch plants, creatures and
 * weather, which no map shows, and there are none of the second.
 */
public final class StandIn {

    private StandIn() {
    }

    /** Lays out TerraBlender's regions for the stand-in's seed, and names its structures for Structurify. */
    public static void prepare(MinecraftServer standIn) {
        LevelUtils.initializeOnServerStart(standIn);
        final RegistryAccess registries = standIn.registryAccess();
        StructurifyRegistryManagerProvider.setRegistryManager(registries);
        StructurifyRegistryUpdater.updateRegistries(new UpdateRegistriesEvent(registries));
    }

    /**
     * Structurify looks the biomes of a structure up in its record of the registries on first use, and then keeps them.
     * Beside a running world that record is the world's again once the stand-in is made, and a structure that matches none
     * of the map's own biomes would be missing there. So all of them are looked up now, after Lithostitched's changes.
     */
    public static void settle(MinecraftServer standIn) {
        for (Structure structure : standIn.registryAccess().registryOrThrow(Registries.STRUCTURE)) {
            structure.biomes();
            ((StructurifyStructure) structure).structurify$getStructureBlacklistedBiomes();
        }
    }
}
