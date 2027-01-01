package dev.acemagex.wicket.client;

import dev.acemagex.wicket.client.door.Sessions;
import dev.acemagex.wicket.client.flight.Cover;
import dev.acemagex.wicket.client.flight.Passage;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ToastAddEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The castle without hearts, hotbar, chat, notices and inventory, whichever mod shows them. No setting of the player's is
 * touched, so a world looks as it always did.
 */
final class Bare {

    /** What is still drawn in the castle: what a hand needs to aim, what the castle itself says, and what a player asks for by a setting or a key. */
    private static final List<ResourceLocation> STAYS = List.of(
            VanillaGuiLayers.CAMERA_OVERLAYS, VanillaGuiLayers.CROSSHAIR, VanillaGuiLayers.DEBUG_OVERLAY,
            VanillaGuiLayers.OVERLAY_MESSAGE, VanillaGuiLayers.SUBTITLE_OVERLAY,
            // the words beside a thing one works by hand
            ResourceLocation.fromNamespaceAndPath("helve", "words"));

    private final Map<ResourceLocation, LayeredDraw.Layer> layers = new LinkedHashMap<>();
    private final Cover cover = new Cover();
    private final Ferry ferry;

    Bare(final IEventBus modBus, final BooleanSupplier visiting) {
        ferry = new Ferry(visiting);
        // last, so that the layers of other mods are there already
        modBus.addListener(EventPriority.LOWEST, RegisterGuiLayersEvent.class, this::find);
        // the whole drawing and not layer by layer: many mods draw before or after the layers
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderGuiEvent.Pre.class, e -> {
            if (!visiting.getAsBoolean()) {
                cover.free();
                return;
            }
            e.setCanceled(true);
            // on the way in there is no hand yet that could aim
            if (Minecraft.getInstance().screen instanceof Arrival a) border(e, a.border());
            else if (Passage.goesBack()) border(e, Passage.border());
            else draw(e);
            if (Minecraft.getInstance().screen != null) cover.keep(e.getGuiGraphics());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ScreenEvent.Render.Pre.class, e -> cover.lay(e.getGuiGraphics()));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ToastAddEvent.class, e -> {
            if (visiting.getAsBoolean()) e.setCanceled(true);
        });
        // unseen it would still be read aloud by the narrator. What a mod writes into the chat by itself goes with the chat on leaving
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientChatReceivedEvent.class, e -> {
            // what a world beside the castle says is for later
            if (visiting.getAsBoolean() && !Sessions.inBack() && !(e instanceof ClientChatReceivedEvent.System s && s.isOverlay())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ScreenEvent.Opening.class, e -> {
            if (visiting.getAsBoolean() && isOff(e.getNewScreen())) e.setCanceled(true);
        });
    }

    /** The player's own bag, a mod's in its place too. A chest or a workbench isn't one of these. */
    private static boolean isOff(final Screen s) {
        return s instanceof EffectRenderingInventoryScreen<?> || s instanceof ChatScreen || s instanceof AdvancementsScreen;
    }

    private void find(final RegisterGuiLayersEvent e) {
        for (final ResourceLocation id : STAYS) {
            try {
                e.wrapLayer(id, l -> {
                    layers.put(id, l);
                    return l;
                });
            } catch (final IllegalArgumentException x) {
                // its mod isn't there: the event has no way to ask
            }
        }
    }

    /** The game's dark border alone, and only so much of it: all at once it would be a step in the picture as the flight ends. A shader pack may leave it out. */
    private void border(final RenderGuiEvent.Pre e, final double much) {
        final LayeredDraw.Layer l = layers.get(VanillaGuiLayers.CAMERA_OVERLAYS);
        if (l == null || much <= 0) return;
        final Gui gui = Minecraft.getInstance().gui;
        final float whole = gui.vignetteBrightness;
        gui.vignetteBrightness = (float) (whole * much);
        try {
            l.render(e.getGuiGraphics(), e.getPartialTick());
        } finally {
            gui.vignetteBrightness = whole;
        }
    }

    private void draw(final RenderGuiEvent.Pre e) {
        final GuiGraphics g = e.getGuiGraphics();
        g.pose().pushPose();
        // both belong to the place where the body is, and on that way the eye is somewhere else
        if (!Passage.isPulling()) {
            Outside.paint(g, e.getPartialTick().getGameTimeDeltaPartialTick(false));
            ferry.paint(g, e.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
        layers.forEach((id, l) -> {
            g.pose().translate(0, 0, LayeredDraw.Z_SEPARATION);
            // there is nothing to aim at in the dark
            if (!ferry.isLeaving() || !id.equals(VanillaGuiLayers.CROSSHAIR)) l.render(g, e.getPartialTick());
        });
        g.pose().popPose();
    }
}
