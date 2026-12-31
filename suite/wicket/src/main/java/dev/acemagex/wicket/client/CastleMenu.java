package dev.acemagex.wicket.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.gui.ModListScreen;

/** What Escape opens in the castle: the title's rows, each with the game's own screen behind it, and from there back to here. */
final class CastleMenu extends Screen {

    private static final int WIDE = 200;

    CastleMenu() {
        super(Component.translatable("wicket.menu.title"));
    }

    @Override
    protected void init() {
        int y = Math.max(20, height / 2 - 62);
        y = row(y, "wicket.menu.worlds", () -> minecraft.setScreen(new SelectWorldScreen(this)));
        // the game's own warning comes first until the player has switched it off there
        y = row(y, "menu.multiplayer", () -> minecraft.setScreen(minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this)));
        y = row(y, "menu.options", () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)));
        y = row(y, "fml.menu.mods", () -> minecraft.setScreen(new ModListScreen(this)));
        row(y, "menu.quit", minecraft::stop);
    }

    private int row(final int y, final String name, final Runnable opens) {
        addRenderableWidget(Button.builder(Component.translatable(name), b -> opens.run()).bounds((width - WIDE) / 2, y, WIDE, 20).build());
        return y + 24;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
