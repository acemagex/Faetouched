package dev.acemagex.trellis.client;

import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.Turned;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sneaking, the gardening tool in the main hand, the mouse wheel goes through the tool's modes and not through the hotbar:
 * down is the next one, as down is the next slot.
 */
final class WheelInput {

    /** What a smooth wheel has turned short of a whole step, as the game keeps it for the hotbar. */
    private double rest;

    static void register() {
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseScrollingEvent.class, new WheelInput()::scrolled);
    }

    private void scrolled(final InputEvent.MouseScrollingEvent e) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || mc.player.isSpectator() || !mc.player.isShiftKeyDown() || !GardeningTool.inHand(mc.player)) return;
        e.setCanceled(true);
        if (rest * e.getScrollDeltaY() < 0) rest = 0;
        rest += e.getScrollDeltaY();
        final int whole = (int) rest;
        rest -= whole;
        if (whole != 0) PacketDistributor.sendToServer(new Turned(-whole));
    }
}
