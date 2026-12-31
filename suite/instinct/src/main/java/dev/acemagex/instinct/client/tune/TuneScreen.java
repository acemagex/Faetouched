package dev.acemagex.instinct.client.tune;

import dev.acemagex.instinct.client.show.ShowClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Gives the tuning the mouse and the keys: over all of the screen, or at its side with the game going on beside it. The game never stops for it. */
final class TuneScreen extends Screen {
    private final TuneClient of;

    TuneScreen(final TuneClient of) {
        super(Component.translatable("instinct.tune.title"));
        this.of = of;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Nothing dims the game: what a number does is to be seen as it is turned. */
    @Override
    public void renderBackground(final GuiGraphics to, final int x, final int y, final float part) {
    }

    @Override
    public void render(final GuiGraphics to, final int x, final int y, final float part) {
        if (of.mode == TuneClient.Mode.FULL) of.board.full(to, x, y);
        else of.board.panel(to, x, y);
    }

    @Override
    public boolean mouseClicked(final double x, final double y, final int button) {
        if (of.board.press(x, y, button)) return true;
        final ShowClient.Door door = button == 0 && of.mode == TuneClient.Mode.PANEL ? ShowClient.door(x, y) : null;
        if (door == null) return false;
        of.door(door);
        return true;
    }

    @Override
    public boolean mouseDragged(final double x, final double y, final int button, final double byX, final double byY) {
        return of.board.drag(x);
    }

    @Override
    public boolean mouseReleased(final double x, final double y, final int button) {
        of.board.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(final double x, final double y, final double byX, final double byY) {
        of.board.scroll(byY);
        return true;
    }

    @Override
    public boolean charTyped(final char c, final int modifiers) {
        return of.board.type(c);
    }

    @Override
    public boolean keyPressed(final int key, final int scan, final int modifiers) {
        if (of.board.key(key)) return true;
        final boolean show = TuneClient.SHOW.matches(key, scan);
        if (show || TuneClient.MOUSE.matches(key, scan) && of.mode == TuneClient.Mode.PANEL) {
            if (!of.pressed()) return true; // held down, it comes again and again
            if (show) of.next();
            else onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean keyReleased(final int key, final int scan, final int modifiers) {
        if (TuneClient.SHOW.matches(key, scan) || TuneClient.MOUSE.matches(key, scan)) of.released();
        return super.keyReleased(key, scan, modifiers);
    }

    /** Back to the game: what lay at the side stays there, and what lay over all is put away. */
    @Override
    public void onClose() {
        of.board.release();
        if (of.mode == TuneClient.Mode.FULL) of.go(TuneClient.Mode.OFF);
        else super.onClose();
    }

    /** By whatever: another screen may have taken its place, as when they die. */
    @Override
    public void removed() {
        of.board.leave();
        if (of.mode == TuneClient.Mode.FULL) of.off();
    }
}
