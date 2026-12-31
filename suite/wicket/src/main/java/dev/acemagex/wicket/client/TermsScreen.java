package dev.acemagex.wicket.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonLinks;

/**
 * Shown before the castle's very first start: Minecraft lets nobody run its server who hasn't accepted its terms. Only the
 * player's click on "accept" says yes. Leaving the page with Escape says nothing, so it comes again with the next start of the game.
 */
final class TermsScreen extends Screen {

    private final Runnable yes;
    private final Runnable without;

    TermsScreen(final Runnable yes, final Runnable without) {
        super(Component.translatable("wicket.terms.title"));
        this.yes = yes;
        this.without = without;
    }

    @Override
    protected void init() {
        final int wide = Math.min(310, width - 20), left = (width - wide) / 2;
        final StringWidget head = new StringWidget(left, 0, wide, 9, getTitle(), font);
        final MultiLineTextWidget text = new MultiLineTextWidget(left, 0, Component.translatable("wicket.terms.text"), font).setMaxWidth(wide);
        int y = Math.max(10, (height - (9 + 12 + text.getHeight() + 14 + 20 + 14 + 20)) / 2);
        head.setY(y);
        y += 9 + 12;
        text.setY(y);
        y += text.getHeight() + 14;
        addRenderableWidget(head);
        addRenderableWidget(text);
        addRenderableWidget(Button.builder(Component.translatable("wicket.terms.read"), b -> ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.EULA)).bounds(left, y, wide, 20).build());
        y += 20 + 14;
        addRenderableWidget(Button.builder(Component.translatable("wicket.terms.accept"), b -> go(yes)).bounds(left, y, wide / 2 - 4, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("wicket.terms.without"), b -> go(without)).bounds(left + wide / 2 + 4, y, wide - wide / 2 - 4, 20).build());
    }

    private void go(final Runnable said) {
        said.run();
        onClose();
    }

    @Override
    public void onClose() {
        // after a yes the castle takes the title's place
        minecraft.setScreen(new TitleScreen());
    }
}
