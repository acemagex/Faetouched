package dev.acemagex.stint.client;

import net.minecraft.client.Minecraft;

/**
 * Whether the level being drawn is the one the player stands in (0.13.2). A mod that shows another dimension through a
 * portal (Immersive Portals) switches {@link Minecraft#level} to it and draws the whole level again within the same frame,
 * so every {@code RenderLevelStageEvent} runs once more with the player's own eye in a world they are not in. The player's
 * level is not switched, so the two differ for just that long. A handler that remembers what a frame found, or draws at a
 * place in the player's level, asks this first. A portal into the same dimension passes: the player's ray meets the same
 * blocks there. Client only.
 */
public final class OwnView {

    private OwnView() {
    }

    public static boolean drawn() {
        final Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.level == mc.player.level();
    }
}
