package dev.acemagex.heddle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.HudFrame;
import dev.acemagex.heddle.api.client.HudPiece;
import dev.acemagex.heddle.api.client.HudQuery;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * Heddle's one GUI layer, {@code heddle:pieces}, above the crosshair (suite/heddle/docs/client-cues-and-hud.md): the visible
 * HUD pieces in one row near the crosshair (above it at the default offset since 0.7.1), centred, in registration
 * order. Nothing is drawn while the GUI is hidden
 * (F1), the debug screen is open, or the player's setting hides the row. Render thread. Internal.
 */
final class HudLayer implements LayeredDraw.Layer {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<ResourceLocation, HudPiece> pieces = new LinkedHashMap<>();
    private final Set<ResourceLocation> failed = new HashSet<>();

    void register(final ResourceLocation id, final HudPiece piece) {
        if (pieces.putIfAbsent(id, piece) != null) throw new IllegalStateException("Heddle: a second HUD piece " + id);
    }

    @Override
    public void render(final GuiGraphics graphics, final DeltaTracker delta) {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        if (player == null || pieces.isEmpty() || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || ClientConfig.hudHidden()) return;
        final HudQuery query = new HudQuery(player);
        final List<Map.Entry<ResourceLocation, HudPiece>> shown = new ArrayList<>();
        final List<int[]> sizes = new ArrayList<>();
        for (final Map.Entry<ResourceLocation, HudPiece> e : pieces.entrySet()) {
            if (failed.contains(e.getKey())) continue;
            try {
                if (!e.getValue().visible(query)) continue;
                sizes.add(new int[] {e.getValue().width(query), e.getValue().height(query)});
                shown.add(e);
            } catch (final RuntimeException ex) {
                fail(e.getKey(), ex);
            }
        }
        if (shown.isEmpty()) return;
        final int[] widths = new int[sizes.size()];
        int rowHeight = 0;
        for (int i = 0; i < widths.length; i++) {
            widths[i] = sizes.get(i)[0];
            rowHeight = Math.max(rowHeight, sizes.get(i)[1]);
        }
        final float scale = ClientConfig.hudScale();
        final int[][] at = HudLayout.place(widths, rowHeight, graphics.guiWidth(), graphics.guiHeight(), ClientConfig.hudOffset(), scale);
        // the entry the layer was handed (NeoForge's GuiLayerManager pushes one for all layers): never popped here
        final PoseStack.Pose outer = graphics.pose().last();
        graphics.pose().pushPose();
        // the layer's own entry (scale changes it in place)
        final PoseStack.Pose layer = graphics.pose().last();
        try {
            graphics.pose().scale(scale, scale, 1);
            for (int i = 0; i < shown.size(); i++) {
                final Map.Entry<ResourceLocation, HudPiece> e = shown.get(i);
                graphics.pose().pushPose();
                final PoseStack.Pose ours = graphics.pose().last();
                try {
                    e.getValue().render(new HudFrame(player, graphics, delta, at[i][0], at[i][1]));
                } catch (final RuntimeException ex) {
                    fail(e.getKey(), ex);
                } finally {
                    // a piece that pushed and did not pop (it threw midway) leaves its entries: drop them down to the
                    // first of ours, the layer's or the one the layer was handed, whichever is still there, and no further
                    while (graphics.pose().last() != ours && graphics.pose().last() != layer && graphics.pose().last() != outer && !graphics.pose().clear()) {
                        graphics.pose().popPose();
                    }
                    if (graphics.pose().last() == ours) graphics.pose().popPose();
                }
                // a piece that popped two or more beyond its pushes took the layer's entry (one extra takes only ours,
                // which the clean-up above already accounts for): draw no more this frame
                if (graphics.pose().last() != layer) {
                    fail(e.getKey(), new IllegalStateException("it popped more poses than it pushed"));
                    break;
                }
            }
        } finally {
            if (graphics.pose().last() == layer) graphics.pose().popPose();
        }
    }

    private void fail(final ResourceLocation id, final RuntimeException ex) {
        if (failed.add(id)) LOG.error("Heddle: the HUD piece {} failed; it is left out until the game restarts", id, ex);
    }
}
