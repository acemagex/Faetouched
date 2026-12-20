package dev.acemagex.cantrip.client.station;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.DoubleConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.slf4j.Logger;

/** The root of a screen of Cantrip's on LDLib2: it draws itself with a {@link Pen}, behind its children (the slots), and hands the
 *  mouse to what it drew. */
final class Board extends UIElement {

    private static final Logger LOG = LogUtils.getLogger();

    private final BiConsumer<Pen, Board> draw;
    /** The frame the player sees. */
    private Pen last;
    private boolean broken;

    Board(final int width, final int height, final BiConsumer<Pen, Board> draw, final DoubleConsumer wheel) {
        this.draw = draw;
        layout(l -> l.width(width).height(height));
        addEventListener(UIEvents.MOUSE_DOWN, e -> {
            if (e.button != 0 || e.target != this || last == null || !last.clicked(e.x, e.y)) return;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        });
        addEventListener(UIEvents.MOUSE_WHEEL, e -> wheel.accept(e.deltaY));
        addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
            final List<net.minecraft.network.chat.Component> tip = last == null ? List.of() : last.tipUnderMouse();
            if (!tip.isEmpty()) e.hoverTooltips = new HoverTooltips(tip, null, null, null);
        });
    }

    @Override
    public void drawBackgroundAdditional(final GUIContext c) {
        if (broken) return;
        final Pen pen = new Pen(c.graphics, Math.round(getPositionX()), Math.round(getPositionY()), c.mouseX, c.mouseY);
        c.graphics.flush();
        c.graphics.pose().pushPose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            draw.accept(pen, this);
            last = pen;
        } catch (final RuntimeException | LinkageError e) {
            broken = true;                                                                // the slots go on working; a screen opened anew tries again
            LOG.error("Cantrip: drawing its screen failed; its slots still work", e);
        } finally {
            c.graphics.flush();
            c.graphics.pose().popPose();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }
}
