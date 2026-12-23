package net.faetouched.fixes.fix.immersiveportals;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.visualization.VisualizationHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Who draws a machine that Flywheel can draw. Flywheel serves one level and one view of it, so it keeps the player's
 * own view and Create's ordinary renderers take every view through a portal.
 *
 * <p>The approach is Immersive Portals CE's; Apache License 2.0, see META-INF/licenses/immersive_portals.txt.
 */
public final class PortalVisuals {

    private PortalVisuals() {
    }

    /**
     * The level Flywheel should take for the player's. Immersive Portals swaps {@code Minecraft.level} on the render
     * thread for each view, and a chunk being built on another thread must not see that.
     */
    public static ClientLevel playersLevel(ClientLevel current) {
        if (RenderSystem.isOnRenderThread()) {
            return current;
        }
        final LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.level() instanceof ClientLevel level ? level : current;
    }

    /**
     * Whether Flywheel draws this block entity in the current view, so its ordinary renderer must not. One that
     * Flywheel never heard of (its chunk was built while the player was in another dimension) is handed to it here.
     */
    public static boolean drawnByFlywheel(BlockEntity blockEntity) {
        if (!(blockEntity.getLevel() instanceof ClientLevel level)) {
            return false;
        }
        final VisualizationManager manager = VisualizationManager.get(level);
        if (manager == null || !VisualizationHelper.skipVanillaRender(blockEntity)) {
            return false;
        }
        if (((VisualizedDuck) blockEntity).faetouched_fixes$visualizedBy(manager)) {
            manager.blockEntities().queueAdd(blockEntity); // does nothing for one it already has
        }
        return true;
    }
}
