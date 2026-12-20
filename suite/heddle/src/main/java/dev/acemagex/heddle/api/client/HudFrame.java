package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/**
 * One frame of a {@link HudPiece}: the player, the graphics to draw with (already scaled by the player's HUD scale),
 * the frame's time, and the piece's top-left corner in GUI pixels. Since 0.7.0.
 */
public record HudFrame(LocalPlayer player, GuiGraphics graphics, DeltaTracker delta, int x, int y) {

    public HudFrame {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(delta, "delta");
    }
}
