package dev.acemagex.effluvia.client;

import dev.acemagex.effluvia.gear.CollectorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

/** A collector's screen, drawn plainly until it has art: the tank as a bar in the gas's colour, and the slots. */
final class CollectorScreen extends AbstractContainerScreen<CollectorMenu> {

    private static final int BACK = 0xFFC6C6C6;
    private static final int EDGE = 0xFF555555;
    private static final int HOLLOW = 0xFF8B8B8B;
    private static final int BAR_X = 8;
    private static final int BAR_Y = 30;
    private static final int BAR_WIDTH = 160;
    private static final int BAR_HEIGHT = 10;

    CollectorScreen(final CollectorMenu menu, final Inventory inventory, final Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(final GuiGraphics g, final float partial, final int mouseX, final int mouseY) {
        g.fill(leftPos - 1, topPos - 1, leftPos + imageWidth + 1, topPos + imageHeight + 1, EDGE);
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, BACK);
        for (final Slot slot : menu.slots) {
            g.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, HOLLOW);
        }
        final int x = leftPos + BAR_X;
        final int y = topPos + BAR_Y;
        g.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, HOLLOW);
        if (menu.amount() > 0) {
            final int tint = IClientFluidTypeExtensions.of(menu.fluid()).getTintColor();
            g.fill(x, y, x + Math.max(1, Math.round(BAR_WIDTH * menu.full())), y + BAR_HEIGHT, 0xFF000000 | tint);
        }
    }

    @Override
    protected void renderLabels(final GuiGraphics g, final int mouseX, final int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        g.drawString(font, menu.contents(), BAR_X, BAR_Y - 11, 0xFF404040, false);
    }
}
