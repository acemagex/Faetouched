package dev.acemagex.stint.client.pattern;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The pattern editor's keys, mouse and zoom (docs/api-sketch-patterns.md, 4.1). Presses come from the mouse itself, ahead
 * of every key mapping: one that lands on the log is the editor's until its button comes up, wherever the crosshair goes,
 * so nothing behind the log is mined or placed; one begun elsewhere never becomes the editor's. While a box's depth is
 * looked for or a face is being moved every press is the editor's, on the log or off it. Client thread only.
 */
public final class EditorInput {

    private static final String CATEGORY = "key.categories.stint.pattern";
    private static final double[] ZOOM_STEPS = {2, 4, 8};

    /** Active only while a pattern is edited and no screen is open, so these keys are free for anything else. */
    private static final IKeyConflictContext EDITING = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return EditorClient.INSTANCE.editing() && Minecraft.getInstance().screen == null;
        }

        /** With the game's own keys too, so that sneak or sprint held beside one of these does not stop it. */
        @Override
        public boolean conflicts(final IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    };

    /** Below {@link #EDITING}, never above it: making this makes the keys, which would take a context not yet there. */
    public static final EditorInput INSTANCE = new EditorInput();

    private final KeyMapping select = key("select", InputConstants.KEY_SEMICOLON);
    private final KeyMapping undo = key("undo", InputConstants.KEY_COMMA);
    private final KeyMapping redo = key("redo", InputConstants.KEY_PERIOD);
    private final KeyMapping left = key("left", InputConstants.KEY_LEFT);
    private final KeyMapping right = key("right", InputConstants.KEY_RIGHT);
    private final KeyMapping up = key("up", InputConstants.KEY_UP);
    private final KeyMapping down = key("down", InputConstants.KEY_DOWN);
    private final KeyMapping zoom = key("zoom", InputConstants.KEY_M);

    /** The mouse buttons whose press the editor took, until each comes up. */
    private final Set<Integer> taken = new HashSet<>();
    private boolean zoomOn;
    private double strength = 4;
    private double zoomNow = 1;
    private long lastFrame;

    private EditorInput() {
    }

    private static KeyMapping key(final String name, final int code) {
        return new KeyMapping("key.stint.pattern." + name, EDITING, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    /** The one line {@code StintClient} calls, beside the scene's registration. */
    public static void register(final IEventBus modBus) {
        final EditorInput in = INSTANCE;
        final EditorClient ed = EditorClient.INSTANCE;
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> in.keys().forEach(e::register));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(EditorClient.SCENE, EditorDraw.INSTANCE::status));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, InputEvent.MouseButton.Pre.class, in::mouse);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, InputEvent.InteractionKeyMappingTriggered.class, in::interaction);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, InputEvent.MouseScrollingEvent.class, in::scroll);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            in.tick();
            ed.tick();
        });
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, in::fov);
        NeoForge.EVENT_BUS.addListener(CalculatePlayerTurnEvent.class, in::turn);
        NeoForge.EVENT_BUS.addListener(RenderHighlightEvent.Block.class, e -> {
            // the block behind the log too: a press there is the editor's, so nothing else is to look aimed at
            if (ed.editing() && (e.getTarget().getBlockPos().equals(ed.pos()) || ed.ray(e.getDeltaTracker().getGameTimeDeltaPartialTick(false)).isPresent())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> {
            if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
            in.easeZoom();
            ed.frame(e.getPartialTick().getGameTimeDeltaPartialTick(false));
        });
        // ahead of Heddle's see-through drawings of the same stage, so the selection lies over these lines
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, RenderLevelStageEvent.class, EditorDraw.INSTANCE::lines);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            in.zoomOff();
            in.taken.clear();
            ed.clear();
        });
    }

    List<KeyMapping> keys() {
        return List.of(select, undo, redo, left, right, up, down, zoom);
    }

    // ---- the mouse -------------------------------------------------------------------------------------------------

    private void mouse(final InputEvent.MouseButton.Pre e) {
        final EditorClient ed = EditorClient.INSTANCE;
        final Minecraft mc = Minecraft.getInstance();
        if (e.getAction() == InputConstants.RELEASE) {
            // the release goes on to the game: it never saw the press, so for it nothing is held
            if (taken.remove(e.getButton())) ed.release(e.getButton());
            return;
        }
        if (e.getAction() != InputConstants.PRESS || !ed.editing() || mc.screen != null || !mc.mouseHandler.isMouseGrabbed()) return;
        final boolean attack = mc.options.keyAttack.matchesMouse(e.getButton());
        final boolean use = mc.options.keyUse.matchesMouse(e.getButton());
        final boolean pick = mc.options.keyPickItem.matchesMouse(e.getButton());
        // a box's depth, or a face's, is looked for beside the log too, so a press then is the editor's wherever it lands
        if (!attack && !use && !pick || !ed.deepening() && ed.ray(1F).isEmpty()) return;
        e.setCanceled(true);
        taken.add(e.getButton());
        if (pick) mc.setScreen(new EditorPalette());
        else ed.press(attack, e.getButton());
    }

    /** Attack, use or pick bound to a key of the keyboard: kept from acting on what is behind the log. */
    private void interaction(final InputEvent.InteractionKeyMappingTriggered e) {
        final EditorClient ed = EditorClient.INSTANCE;
        if (!ed.editing() || ed.ray(1F).isEmpty()) return;
        // a press the game was already working on when the crosshair came onto the log (mining beside it) is let go on
        if (e.getKeyMapping().getKey().getType() == InputConstants.Type.MOUSE) return;
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    private void scroll(final InputEvent.MouseScrollingEvent e) {
        final EditorClient ed = EditorClient.INSTANCE;
        final Minecraft mc = Minecraft.getInstance();
        if (!ed.editing() || mc.screen != null || mc.player == null || e.getScrollDeltaY() == 0) return;
        final int by = e.getScrollDeltaY() > 0 ? 1 : -1;
        if (ed.deepening()) {
            ed.deeper(by);
        } else if (mc.player.isShiftKeyDown()) {
            if (ed.floating().isPresent()) ed.nudge(EditorClient.ahead(), by);
            else if (ed.ray(1F).isPresent()) ed.shape(ed.shape().next(by));
            else return;
        } else if (Screen.hasControlDown() && ed.layer().isPresent()) {
            ed.moveLayer(by);
        } else if (zoomOn) {
            step(by);
        } else {
            return;
        }
        e.setCanceled(true);
    }

    // ---- the keys --------------------------------------------------------------------------------------------------

    private void tick() {
        final EditorClient ed = EditorClient.INSTANCE;
        if (!ed.editing() || Minecraft.getInstance().player == null) {
            // a press made while nothing is edited belongs to nothing
            for (final KeyMapping k : keys()) while (k.consumeClick()) { }
            zoomOn = false;
            return;
        }
        while (select.consumeClick()) ed.selecting(!ed.selecting());
        while (undo.consumeClick()) ed.step(false);
        while (redo.consumeClick()) ed.step(true);
        while (left.consumeClick()) arrow(EditorClient.right(), -1, Direction.UP, -1);
        while (right.consumeClick()) arrow(EditorClient.right(), 1, Direction.UP, 1);
        // up brings the top toward the player, as the third trial's did
        while (up.consumeClick()) arrow(EditorClient.up(), 1, EditorClient.right(), 1);
        while (down.consumeClick()) arrow(EditorClient.up(), -1, EditorClient.right(), -1);
        while (zoom.consumeClick()) zoomOn = !zoomOn;
    }

    /** An arrow moves the floating piece; with none, or with Ctrl held, it turns the log. */
    private static void arrow(final Direction move, final int by, final Direction about, final int quarters) {
        final EditorClient ed = EditorClient.INSTANCE;
        if (ed.floating().isPresent() && !Screen.hasControlDown()) ed.nudge(move, by);
        else ed.turnView(about, quarters);
    }

    // ---- the zoom: the third trial's -------------------------------------------------------------------------------

    /** The strength now, or 0 with the zoom off. */
    double zoom() {
        return zoomOn ? strength : 0;
    }

    /** How many times larger the world looks this moment, 1 with no zoom. */
    double magnified() {
        return zoomNow;
    }

    void zoomOff() {
        zoomOn = false;
    }

    private void step(final int by) {
        int i = 0;
        while (i < ZOOM_STEPS.length - 1 && ZOOM_STEPS[i] < strength) i++;
        strength = ZOOM_STEPS[Math.max(0, Math.min(ZOOM_STEPS.length - 1, i + by))];
    }

    private void easeZoom() {
        final long now = System.nanoTime();
        final double dt = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        final double target = zoomOn && EditorClient.INSTANCE.editing() ? strength : 1;
        // eased in log space, a time constant of 0.08 s, so every strength takes the same time to reach
        zoomNow = Math.exp(Math.log(zoomNow) + (Math.log(target) - Math.log(zoomNow)) * (1 - Math.exp(-dt / 0.08)));
        if (Math.abs(zoomNow - target) < 0.001) zoomNow = target;
    }

    private void fov(final ViewportEvent.ComputeFov e) {
        if (zoomNow <= 1.0001 || !e.usedConfiguredFov()) return;
        e.setFOV(Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(e.getFOV()) / 2) / zoomNow)));
    }

    /** While zoomed the mouse turns slower by the same factor, so a hand's move carries the crosshair as far on the screen. */
    private void turn(final CalculatePlayerTurnEvent e) {
        if (zoomNow <= 1.0001) return;
        // the game turns by (s * 0.6 + 0.2)^3 * 8 for each unit of mouse movement
        final double base = e.getMouseSensitivity() * 0.6 + 0.2;
        e.setMouseSensitivity((Math.cbrt(1 / zoomNow) * base - 0.2) / 0.6);
    }
}
