package dev.acemagex.helve.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * Looking closer at a part: a key brings the view nearer and slows the mouse, until it is pressed again or the player has looked
 * elsewhere for a second. Meanwhile {@link Looking} asks for the part's page. Client thread only.
 */
final class Closer {

    /** Ticks with neither a part nor its page under the crosshair before it ends: from one part to the next there is often a gap. */
    private static final int LOST = 20;

    private final Looking looking;
    private final BooleanSupplier elsewhere;
    private final BooleanSupplier reading;
    private final Zoom zoom = new Zoom();
    private final KeyMapping key;
    private boolean on;
    private int presses;
    private int lost;
    private long lastFrame;

    /**
     * @param elsewhere whether the player is busy with something that hangs before all surfaces
     * @param reading   whether the crosshair lies on a page
     */
    Closer(final Looking looking, final BooleanSupplier elsewhere, final BooleanSupplier reading) {
        this.looking = looking;
        this.elsewhere = elsewhere;
        this.reading = reading;
        // Only while there is something to look at, so the same key is free for anything else. Stint's pattern editor zooms with it too.
        this.key = new KeyMapping("key.helve.closer", new IKeyConflictContext() {
            @Override
            public boolean isActive() {
                return (on || looking.surface() != null) && Minecraft.getInstance().screen == null;
            }

            @Override
            public boolean conflicts(final IKeyConflictContext other) {
                return other == this || other == KeyConflictContext.IN_GAME;
            }
        }, InputConstants.Type.KEYSYM, InputConstants.KEY_M, "key.categories.helve");
    }

    KeyMapping key() {
        return key;
    }

    /** Something went down on the keyboard or the mouse. The game counts each repeat of a held key as a click, so the presses are counted here. */
    void pressed(final InputConstants.Key what, final int action) {
        if (action == InputConstants.PRESS && key.isActiveAndMatches(what)) presses++;
    }

    /** After {@link Looking#tick}. */
    void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final boolean may = mc.player != null && mc.player.isAlive() && mc.screen == null && !elsewhere.getAsBoolean();
        for (; presses > 0; presses--) if (may) turn();
        lost = looking.surface() == null && !reading.getAsBoolean() ? lost + 1 : 0;
        if (!may || lost > LOST) on = false;
        looking.closer(on);
    }

    private void turn() {
        on = !on && looking.surface() != null;
    }

    void off() {
        on = false;
        looking.closer(false);
        zoom.go(1, 0, false);
    }

    /** Once for each frame, before the next one is seen. */
    void frame() {
        final long now = System.nanoTime();
        final double seconds = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        zoom.go(on ? ClientConfig.ZOOM.get() : 1, seconds, ClientConfig.EASE.get());
    }

    void fov(final ViewportEvent.ComputeFov e) {
        if (e.usedConfiguredFov()) e.setFOV(zoom.fov(e.getFOV()));   // not the hands' own
    }

    void turn(final CalculatePlayerTurnEvent e) {
        if (zoom.on()) e.setMouseSensitivity(zoom.sensitivity(e.getMouseSensitivity()));
    }
}
