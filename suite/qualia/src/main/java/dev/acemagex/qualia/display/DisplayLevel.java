package dev.acemagex.qualia.display;

import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The level the item tooltip reads in. NeoForge patches {@code Item.TooltipContext} to carry one
 * ({@code TooltipContext.of(level).level()}; read in NeoForge 21.1.265's client jar), which the game's screens and Jade
 * pass, so that comes first. A context with none (built from registries alone) falls back to the server's overworld on a
 * server thread, and to nothing on the client's: then the tooltip draws no lines, and without a world the client holds
 * no quale definitions to name them by anyway. No client class is named, so this needs no client entry point.
 */
public final class DisplayLevel {

    private DisplayLevel() {
    }

    /**
     * @param threadIsClient whether the calling thread is the client's (Qualia's own test, as for its reads)
     */
    public static Level of(final Item.TooltipContext context, final BooleanSupplier threadIsClient) {
        final Level given = context == null ? null : context.level();
        if (given != null) return given;
        if (threadIsClient.getAsBoolean()) return null;
        final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.overworld();
    }
}
