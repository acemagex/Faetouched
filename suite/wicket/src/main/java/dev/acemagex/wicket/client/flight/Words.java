package dev.acemagex.wicket.client.flight;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The first words in the hall, when the player can see them. */
public final class Words {

    private Words() {
    }

    public static void greet() {
        final Minecraft mc = Minecraft.getInstance();
        final Component words = Component.translatable("wicket.castle.way_back");
        mc.gui.setOverlayMessage(words, false);
        mc.getNarrator().sayNow(words);
    }
}
