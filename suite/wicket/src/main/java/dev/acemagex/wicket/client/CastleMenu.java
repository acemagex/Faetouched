package dev.acemagex.wicket.client;

import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.neoforged.neoforge.client.gui.ModListScreen;

/**
 * What Escape opens in the castle: the title's rows, each with the game's own screen behind it, and from there back to here. The
 * room stays in sight behind the night's mist, and the window beside a row lights up when the row is chosen.
 *
 * <p>What else the title offers is behind these: language, accessibility and credits in Options, a mod's own settings in Mods.
 */
public final class CastleMenu extends Screen {

    private static final int WIDE = 120, HIGH = 20, GAP = 24;
    /** How long the mist takes to come, and a window to light up, in seconds. */
    private static final double COMES = 0.35, LIGHTS = 0.16;

    private final Component back = Component.translatable("wicket.menu.escape");
    private double opened = -1;

    CastleMenu() {
        super(Component.translatable("wicket.menu.title"));
    }

    @Override
    protected void init() {
        int y = Math.max(44, (height - 5 * GAP) / 2 + 8);
        y = row(y, "wicket.menu.worlds", () -> new SelectWorldScreen(this), null);
        // the game's own warning comes first until the player has switched it off there
        y = row(y, "menu.multiplayer", () -> minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this), whyAlone());
        y = row(y, "menu.options", () -> new OptionsScreen(this, minecraft.options), null);
        y = row(y, "fml.menu.mods", () -> new ModListScreen(this), null);
        row(y, "menu.quit", null, null);
    }

    /** Why this player may play alone only, in the title's own words, or null. */
    private Component whyAlone() {
        if (minecraft.allowsMultiplayer()) return null;
        if (minecraft.isNameBanned()) return Component.translatable("title.multiplayer.disabled.banned.name");
        final var ban = minecraft.multiplayerBan();
        if (ban == null) return Component.translatable("title.multiplayer.disabled");
        return Component.translatable(ban.expires() != null ? "title.multiplayer.disabled.banned.temporary" : "title.multiplayer.disabled.banned.permanent");
    }

    private int row(final int y, final String name, final Supplier<Screen> leads, final Component closed) {
        final Row row = new Row((width - WIDE) / 2, y, Component.translatable(name), leads);
        if (closed != null) {
            row.active = false;
            row.setTooltip(Tooltip.create(closed));
        }
        addRenderableWidget(row);
        return y + GAP;
    }

    @Override
    public void renderBackground(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
        final Backdrop night = Backdrop.get();
        night.veil(g, minecraft.level != null, opened < 0 ? 0 : Math.min(1, (night.seconds() - opened) / COMES));
        // only now: the first picture after a pause counts for more time than has passed for the eye
        if (opened < 0) opened = night.seconds();
    }

    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        WakingScreen.heading(g, title, width, Math.max(14, (height - 5 * GAP) / 2 - 22));
        if (minecraft.level != null) g.drawCenteredString(font, back, width / 2, height - 16, WakingScreen.FOOT);
    }

    /** The mouse chooses a row by moving onto it, as the keys do, so that never two are lit. */
    @Override
    public void mouseMoved(final double x, final double y) {
        getChildAt(x, y).ifPresent(this::setFocused);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** One way out of the castle, with a window that lights up beside it. */
    private final class Row extends AbstractButton {

        private final Supplier<Screen> leads;
        private double lit, seen = -1;

        Row(final int x, final int y, final Component name, final Supplier<Screen> leads) {
            super(x, y, WIDE, HIGH, name);
            this.leads = leads;
        }

        @Override
        public void onPress() {
            if (leads == null) minecraft.stop();
            else minecraft.setScreen(leads.get());
        }

        @Override
        protected void renderWidget(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
            final double now = Backdrop.get().seconds(), step = seen < 0 ? 0 : (now - seen) / LIGHTS;
            seen = now;
            lit = Math.clamp(lit + (active && isFocused() ? step : -step), 0, 1);
            Backdrop.get().window(g, getX() + 16, getY() + HIGH / 2, lit);
            final int calm = active ? 0xFFC3C8EA : 0xFF6A6F92;
            g.drawString(font, getMessage(), getX() + 34 + (int) Math.round(3 * lit), getY() + (HIGH - 8) / 2, FastColor.ARGB32.lerp((float) lit, calm, 0xFFFFDFA8));
        }

        @Override
        protected void updateWidgetNarration(final NarrationElementOutput words) {
            defaultButtonNarrationText(words);
        }
    }
}
