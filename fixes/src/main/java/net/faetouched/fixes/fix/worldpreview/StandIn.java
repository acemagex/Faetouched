package net.faetouched.fixes.fix.worldpreview;

import com.faboslav.structurify.common.events.common.UpdateRegistriesEvent;
import com.faboslav.structurify.common.registry.StructurifyRegistryManagerProvider;
import com.faboslav.structurify.common.registry.StructurifyRegistryUpdater;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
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
        // Structurify asks this record while structures are placed. A running world's stays.
        if (ServerLifecycleHooks.getCurrentServer() == null) {
            StructurifyRegistryManagerProvider.setRegistryManager(registries);
        }
        StructurifyRegistryUpdater.updateRegistries(new UpdateRegistriesEvent(registries));
    }
}
