package dev.acemagex.wicket.client;

import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * What a player sees from the end of the game's loading until they stand in the castle. It asks how far the castle is with every
 * picture and decides nothing by itself: whoever opened it opens what comes next.
 */
final class WakingScreen extends Screen {

    private final DoubleSupplier progress;
    private final Supplier<Component> line;
    private final Runnable skip;

    /**
     * @param progress how far the castle is, 0 to 1. It may stand still, jump or go back: what is drawn does none of that
     * @param line     what is being done, or an empty one
     * @param skip     what Escape does. It opens the next screen itself
     */
    WakingScreen(final DoubleSupplier progress, final Supplier<Component> line, final Runnable skip) {
        super(Component.translatable("wicket.waking.title"));
        this.progress = progress;
        this.line = line;
        this.skip = skip;
    }

    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
        paint(g, width, height);
        g.drawCenteredString(font, Component.translatable("wicket.waking.escape"), width / 2, height - 14, 0xFF7C86A6);
    }

    /** The picture and its words without the line at the foot: for a screen of the game's that stands between this one and the castle. */
    void paint(final GuiGraphics g, final int wide, final int high) {
        g.fill(0, 0, wide, high, 0xFF0A0D18);
        final int left = wide / 4, right = wide - left;
        g.fill(left, high / 2, right, high / 2 + 2, 0xFF1C2236);
        g.fill(left, high / 2, left + (int) ((right - left) * Math.clamp(progress.getAsDouble(), 0, 1)), high / 2 + 2, 0xFFFFC56B);
        g.drawCenteredString(font, getTitle(), wide / 2, high / 2 + 14, 0xFFE8E4F4);
        g.drawCenteredString(font, line.get(), wide / 2, high / 2 + 28, 0xFF9AA3C0);
    }

    @Override
    public void onClose() {
        skip.run();
    }
}
