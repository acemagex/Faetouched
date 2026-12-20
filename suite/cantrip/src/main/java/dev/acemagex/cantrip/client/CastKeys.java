package dev.acemagex.cantrip.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** The five keys and the wheel [contract 3.3]. Read where the window's own event comes in, once a frame, not at the client's
 *  next tick: that is half a tick less between a press and its cast. */
final class CastKeys {

    private static final String CATEGORY = "key.categories.cantrip";
    private static final KeyMapping CYCLE = new KeyMapping("key.cantrip.cycle", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.KEY_GRAVE, CATEGORY);
    /** One for each face; unbound until the player binds them. */
    private static final List<KeyMapping> FACES = new ArrayList<>();

    static {
        for (int i = 1; i <= 4; i++) FACES.add(new KeyMapping("key.cantrip.cast_" + i, KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY));
    }

    private CastKeys() {
    }

    /** Whether a face's key is held down. */
    static boolean down(final int face) {
        return FACES.get(face).isDown();
    }

    static void register(final RegisterKeyMappingsEvent e) {
        e.register(CYCLE);
        FACES.forEach(e::register);
    }

    static void key(final InputEvent.Key e) {
        if (e.getAction() == InputConstants.PRESS) pressed(InputConstants.getKey(e.getKey(), e.getScanCode()));
        else if (e.getAction() == InputConstants.REPEAT) useUp();
        else HeldSpell.look();
    }

    static void button(final InputEvent.MouseButton.Post e) {
        if (e.getAction() == InputConstants.PRESS) pressed(InputConstants.Type.MOUSE.getOrCreate(e.getButton()));
        else HeldSpell.look();
    }

    private static void pressed(final InputConstants.Key key) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && mc.getOverlay() == null && mc.player != null && mc.level != null) {
            if (!mc.options.keyUse.isUnbound() && mc.options.keyUse.isActiveAndMatches(key)) CastClient.usePressed();
            // The game has counted this click already, for the one mapping it is for: with a modifier held that one alone, and for
            // none where it is part of a debug key.
            if (CYCLE.consumeClick()) CastClient.cycle(1);
            for (int i = 0; i < FACES.size(); i++) if (FACES.get(i).consumeClick()) CastClient.key(i);
        }
        useUp();
    }

    /** The clicks the game has counted for our keys: they have been acted on. */
    private static void useUp() {
        while (CYCLE.consumeClick()) { }
        for (final KeyMapping m : FACES) while (m.consumeClick()) { }
    }

    /** Sneaking with the staff in hand, the wheel turns the staff and not the hotbar. */
    static void wheel(final InputEvent.MouseScrollingEvent e) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || mc.player.isSpectator() || !mc.player.isShiftKeyDown() || e.getScrollDeltaY() == 0 || CastClient.held().isEmpty()) return;
        CastClient.cycle(e.getScrollDeltaY() > 0 ? -1 : 1);
        e.setCanceled(true);
    }
}
