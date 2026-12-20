package dev.acemagex.heddle.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.CellAim;
import dev.acemagex.heddle.api.client.ChipOutline;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.scene.CarveCube;
import dev.acemagex.heddle.scene.ScenePayloads;
import dev.acemagex.heddle.scene.TestCarve;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The carving test round's client half (0.13.0, api-sketch-0.13.md, section 10.2), only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}):
 * Heddle's stand-in for Stint's client step. It shows each workpiece the server sends ({@code heddle:test_carve}), applies
 * its changes (asking for it whole again when one does not apply), outlines the chip under the crosshair each frame, and
 * while the attack button is held on a workpiece decides each chip by the author's drag rule ({@link DragRule}), hands it
 * to the picker ({@code Picks.chip}) and predicts it. Sneak and scroll the wheel while aiming at a workpiece to change the
 * chip's size (1, 2x2x2, 3x3x3) or to plane (0.14.0, B-183: the whole layer through the aimed cell, one layer a click;
 * holding the button takes no more), or {@code /heddle test chip 1|2|3|plane}. Client thread only. Internal.
 */
final class TestCarveClient {

    /** The ray counts as moved past this angle (radians, about 0.05 degrees) or this distance (blocks). */
    private static final double TURN = Math.toRadians(0.05);
    private static final double SHIFT = 1e-4;

    private final SceneService scenes;
    private final Picker picker;
    private final DragRule rule = new DragRule();
    /** The size setting's value that means a plane, after the cubes' 1 to 3. */
    static final int PLANE_SIZE = 4;
    /** 1 to 3, a cube's size; {@link #PLANE_SIZE}, a plane. */
    private int size = 1;
    /** The held stroke's workpiece, or null. */
    private TargetIdentity held;
    private Vec3 lastEye;
    private Vec3 lastLook;
    /** The workpiece and the aim under the crosshair at the last frame with no screen open, for /heddle test chip. */
    private BodyState lastBody;
    private CellAim lastAim;

    TestCarveClient(final SceneService scenes, final Picker picker) {
        this.scenes = scenes;
        this.picker = picker;
    }

    SceneListener listener() {
        return new SceneListener() {
            @Override
            public void picked(final ClientPick p) {
                if (!p.volume().equals(TestCarve.KEY)) return;
                if (p.phase() == PickPhase.PRESS) {
                    held = p.target();
                    final Optional<BodyState> b = body(p.target());
                    if (b.isPresent() && rule.press(pair(b.get().aim))) chip(b.get(), 1F);
                } else if (p.phase() == PickPhase.RELEASE || p.phase() == PickPhase.CANCEL) {
                    held = null;
                }
            }
        };
    }

    /** A message from the server: a workpiece whole, a change to it, or its removal. */
    void receive(final ScenePayloads.TestCarve m) {
        if (m.scene().isPresent()) {
            scenes.put(TestCarve.SCENE, m.scene().get());
        } else if (m.change().isPresent()) {
            final Optional<BodyState> b = body(m.target());
            if (b.isEmpty() || !b.get().apply(m.change().get())) ask(m.target());
        } else {
            scenes.remove(TestCarve.SCENE, m.target());
            if (m.target().equals(held)) held = null;
        }
    }

    private static void ask(final TargetIdentity t) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null && mc.getConnection().hasChannel(ScenePayloads.TestCarveAsk.TYPE)) PacketDistributor.sendToServer(new ScenePayloads.TestCarveAsk(t));
    }

    private Optional<BodyState> body(final TargetIdentity t) {
        return scenes.get(TestCarve.SCENE, t).map(h -> ((SceneService.Shown) h).bodies.get(TestCarve.KEY));
    }

    /** Each frame, after the picker: every workpiece's outline, and the held stroke's drag. */
    void frame(final RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        final float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        final Vec3 eye = mc.player.getEyePosition(partial);
        final Vec3 look = mc.player.getViewVector(partial);
        final boolean moved = lastEye != null && (eye.distanceTo(lastEye) > SHIFT || Math.acos(Math.max(-1, Math.min(1, look.dot(lastLook)))) > TURN);
        lastEye = eye;
        lastLook = look;
        if (held != null) {
            final Optional<BodyState> b = body(held);
            // a plane is one click a layer: the drag rule still watches the pairs, but a held button takes no more
            if (b.isPresent() && rule.frame(pair(b.get().aim), moved) && size != PLANE_SIZE) chip(b.get(), partial);
        }
        BodyState aimed = null;
        for (final SceneService.Shown s : scenes.live()) {
            if (!s.id.equals(TestCarve.SCENE)) continue;
            final BodyState b = s.bodies.get(TestCarve.KEY);
            if (b == null) continue;
            b.outline(Optional.ofNullable(outline(b)));
            if (b.aim != null) aimed = b;
        }
        // remembered while no screen is open: typing /heddle test chip opens the chat, and the picker aims at nothing under a screen
        if (mc.screen == null) {
            lastBody = aimed;
            lastAim = aimed == null ? null : aimed.aim;
        }
    }

    /** The chip the crosshair would take on a workpiece now, or null when it is not aimed at. */
    private ChipOutline outline(final BodyState b) {
        final CellAim a = b.aim;
        if (a == null) return null;
        final CellGrid drawn = drawnGrid(b);
        final CellChip chip = chipAt(a);
        // a plane's outline has no cells: drawn as the box round the layer's wood, whatever chip_outline says
        return new ChipOutline(size == PLANE_SIZE ? IntList.of() : CarveCube.cells(drawn, chip), CarveCube.box(drawn, chip));
    }

    private static CellGrid drawnGrid(final BodyState b) {
        final CellSnapshot c = b.confirmed();
        return CellGrid.of(new CellSnapshot(c.id(), c.version(), b.drawn()));
    }

    /** Takes a chip at the aimed cell: handed to the picker's next sample, predicted, and the pair now under the ray remembered. */
    private void chip(final BodyState b, final float partial) {
        final CellAim a = b.aim;
        if (a == null) return;
        final CellChip chip = chipAt(a);
        if (!picker.chip(chip)) return;
        final IntList cells = CarveCube.cells(drawnGrid(b), chip);
        b.predict(cells);
        picker.pick(partial);   // the ray again, against the predicted cells
        rule.chipped(pair(b.aim));
    }

    /** The chip the size setting makes at an aim: a cube of that size, or a plane. */
    private CellChip chipAt(final CellAim a) {
        return new CellChip(a.cell(), a.face(), size == PLANE_SIZE ? CarveCube.PLANE : CarveCube.tag(size, a.face(), a.point()));
    }

    /**
     * What {@code /heddle test chip} with no word prints (0.14.0, the author's rule that a miss must not be silent): the
     * setting, and on the workpiece aimed at the cell, the face and what the chip or plane would take as drawn now.
     */
    private String report() {
        final BodyState b = lastBody;
        final CellAim a = lastAim;
        if (b != null && a != null && b.live) {
            final CellGrid drawn = drawnGrid(b);
            final CellChip chip = chipAt(a);
            return String.format(java.util.Locale.ROOT, "%s; aimed at cell (%d, %d, %d), its %s face: it would take %d cells, outlined %s; the workpiece has %d of %d left",
                    sizeName(size), drawn.x(a.cell()), drawn.y(a.cell()), drawn.z(a.cell()), a.face().getName(), CarveCube.cells(drawn, chip).size(),
                    CarveCube.box(drawn, chip), drawn.solidCount(), drawn.size());
        }
        return sizeName(size) + "; no workpiece under the crosshair";
    }

    static String sizeName(final int size) {
        return size == PLANE_SIZE ? "Plane: a whole layer, one a click" : "Chip " + size + "x" + size + "x" + size;
    }

    private static DragRule.Pair pair(final CellAim a) {
        return a == null ? null : new DragRule.Pair(a.cell(), a.face());
    }

    /** Sneak and scroll on a workpiece: the chip's size, before the hotbar moves. */
    void scroll(final InputEvent.MouseScrollingEvent e) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isShiftKeyDown() || mc.screen != null) return;
        final boolean aimed = scenes.live().stream().anyMatch(s -> s.id.equals(TestCarve.SCENE) && s.bodies.get(TestCarve.KEY) != null
                && s.bodies.get(TestCarve.KEY).aim != null);
        if (!aimed) return;
        e.setCanceled(true);
        size = Math.floorMod(size - 1 + (e.getScrollDeltaY() > 0 ? 1 : -1), PLANE_SIZE) + 1;
        mc.player.displayClientMessage(Component.literal(sizeName(size)), true);
    }

    void register(final CommandDispatcher<CommandSourceStack> d) {
        dev.acemagex.heddle.command.CommandPaths.underTest(d, 0, "heddlechip", Commands.literal("chip").executes(c -> {
            c.getSource().sendSystemMessage(Component.literal("[heddlechip] " + report()));
            return 1;
        }).then(Commands.argument("size", IntegerArgumentType.integer(1, 3)).executes(c -> {
            size = IntegerArgumentType.getInteger(c, "size");
            c.getSource().sendSystemMessage(Component.literal("[heddlechip] " + sizeName(size)));
            return 1;
        })).then(Commands.literal("plane").executes(c -> {
            size = PLANE_SIZE;
            c.getSource().sendSystemMessage(Component.literal("[heddlechip] " + sizeName(size)));
            return 1;
        })));
    }
}
