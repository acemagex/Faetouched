package dev.acemagex.trellis.wiring.client;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Keeps the window of {@code :trellis:runRing} out of sight. Minecraft itself can't hide it, and a suite jar names no
 * class of GLFW, so this one is in no jar: only that run loads its folder.
 */
@EventBusSubscriber(modid = "trellis", value = Dist.CLIENT)
final class HiddenWindow {

    private HiddenWindow() {
    }

    @SubscribeEvent
    static void hide(final ClientTickEvent.Pre e) {
        final long window = Minecraft.getInstance().getWindow().getWindow();
        if (GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_VISIBLE) != 0) GLFW.glfwHideWindow(window);
    }
}
