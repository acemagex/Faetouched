package dev.acemagex.helve.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector2i;
import org.joml.Vector4f;

/** Draws the words about a part, at the place the player chose, and the bar of a hold. */
final class WordsDraw {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BACKING = 0x90000000;

    private final ClientSurfaces surfaces;
    private final Looking looking;
    private final ClientFan fan;
    private View view;
    /** Whether the view is of a frame that is done: then the next one is taken whatever it is. */
    private boolean drawn;

    WordsDraw(final ClientSurfaces surfaces, final Looking looking, final ClientFan fan) {
        this.surfaces = surfaces;
        this.looking = looking;
        this.fan = fan;
    }

    /** Each line, broken where it is too long; colours and marks stay. */
    private static List<FormattedCharSequence> rows(final Font font, final List<Component> words, final int room) {
        final List<FormattedCharSequence> out = new ArrayList<>();
        for (final Component line : words) out.addAll(font.split(line, room));
        return out;
    }

    private static int widest(final Font font, final List<FormattedCharSequence> rows) {
        return rows.stream().mapToInt(font::width).max().orElse(0);
    }

    void screen(final GuiGraphics g, final DeltaTracker delta) {
        final Minecraft mc = Minecraft.getInstance();
        drawn = true;
        if (mc.options.hideGui || mc.screen != null) return;
        final int x = g.guiWidth() / 2;
        final int y = g.guiHeight() / 2;
        final float partial = delta.getGameTimeDeltaPartialTick(false);
        final float bar = fan.isOpen() ? fan.bar(partial) : looking.bar(partial);
        fan.screen(g);
        if (bar >= 0) {
            g.fill(x - 16, y + 10, x + 16, y + 13, 0xA0000000);
            g.fill(x - 15, y + 11, x - 15 + Math.round(30 * bar), y + 12, WHITE);
        }
        if (fan.isOpen()) {
            final int from = fan.beside(g.guiHeight());
            final List<FormattedCharSequence> rows = rows(mc.font, fan.words(), WordBox.room(g.guiWidth(), from));
            write(g, mc.font, rows, WordBox.beside(g.guiWidth(), g.guiHeight(), widest(mc.font, rows), rows.size(), from, fan.left()));
            return;
        }
        final Optional<Looking.Said> said = looking.said();
        if (said.isEmpty()) return;
        final boolean at = looking.at(said.get().of(), said.get().part());
        if (ClientConfig.WORDS.get() == ClientConfig.Place.PART) {
            besidePart(g, mc.font, said.get(), at);
            return;
        }
        if (!at) return;   // at the crosshair they would seem to be about what is there now
        final List<FormattedCharSequence> rows = rows(mc.font, said.get().words(), WordBox.room(g.guiWidth()));
        write(g, mc.font, rows, WordBox.of(g.guiWidth(), g.guiHeight(), widest(mc.font, rows), rows.size()));
    }

    private static void write(final GuiGraphics g, final Font font, final List<FormattedCharSequence> rows, final WordBox b) {
        if (rows.isEmpty()) return;
        g.fill(b.x() - 3, b.y() - 2, b.x() + b.wide() + 3, b.y() + b.high(), BACKING);
        for (int i = 0; i < rows.size(); i++) g.drawString(font, rows.get(i), b.x(), b.y() + i * WordBox.ROW, WHITE);
    }

    /** How the frame was seen: what turns a place in the world into one on the screen. */
    private record View(Matrix4f onScreen, Vec3 eye, Vec3 right, double off) {
    }

    /** The GUI pixel where a place in the world is seen, or empty behind the player. */
    private Optional<Vector2i> seen(final GuiGraphics g, final Vec3 at) {
        final Vec3 d = at.subtract(view.eye());
        final Vector4f v = view.onScreen().transform(new Vector4f((float) d.x, (float) d.y, (float) d.z, 1));
        if (v.w <= 0.01F) return Optional.empty();
        return Optional.of(new Vector2i(Math.round((v.x / v.w + 1) / 2 * g.guiWidth()), Math.round((1 - v.y / v.w) / 2 * g.guiHeight())));
    }

    /**
     * Beside the part, where it is seen. Drawn on the screen and not in the world, so nothing there covers them: no ghost, no glass, and no shader pack's order of things.
     *
     * @param looked whether the player looks at the part; else its words stand on for a moment, and go with it off the screen
     */
    private void besidePart(final GuiGraphics g, final Font font, final Looking.Said said, final boolean looked) {
        final Optional<AABB> box = surfaces.box(said.of(), said.part());
        if (box.isEmpty() || view == null) return;
        final Vec3 middle = box.get().getCenter();
        // A tall part's words hang at the player's eye rather than at its middle.
        final double y = box.get().getYsize() < 0.5 ? middle.y : Mth.clamp(view.eye().y - 0.1, box.get().minY, box.get().maxY);
        final double half = Math.max(box.get().getXsize(), box.get().getZsize()) / 2 + 0.06;
        seen(g, new Vec3(middle.x, y, middle.z).add(view.right().scale(half))).ifPresent(at -> {
            if (!looked && (at.x < 0 || at.x > g.guiWidth() || at.y < 0 || at.y > g.guiHeight())) return;
            if (!looked && at.x < g.guiWidth() / 2) {
                final List<FormattedCharSequence> rows = rows(font, said.words(), WordBox.room(g.guiWidth()));
                write(g, font, rows, WordBox.left(g.guiWidth(), g.guiHeight(), widest(font, rows), rows.size(), at.x + 4, at.y));
                return;
            }
            final int x = Math.max(at.x + 4, g.guiWidth() / 2 + 8);   // never on the crosshair
            final List<FormattedCharSequence> rows = rows(font, said.words(), WordBox.roomAt(g.guiWidth(), x));
            write(g, font, rows, WordBox.at(g.guiWidth(), g.guiHeight(), widest(font, rows), rows.size(), x, at.y));
        });
    }

    /** Marks the place an arrow points at, and remembers how this frame was seen. */
    void world(final RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || looking.surface() == null && looking.said().isEmpty()) return;
        final Minecraft mc = Minecraft.getInstance();
        final Vec3 eye = e.getCamera().getPosition();
        // A portal is a view of its own, drawn in the same frame from elsewhere: the player's own is the one from their eye.
        final double off = mc.player == null ? 0 : eye.distanceTo(mc.player.getEyePosition(e.getPartialTick().getGameTimeDeltaPartialTick(true)));
        if (view == null || drawn || off <= view.off()) view = new View(new Matrix4f(e.getProjectionMatrix()).mul(e.getModelViewMatrix()), eye, new Vec3(e.getCamera().getLeftVector()).reverse(), off);
        drawn = false;
        // Heddle outlines what is looked at; the place an arrow points at is looked at by nobody.
        looking.aim().flatMap(a -> surfaces.box(a.to(), a.part())).ifPresent(b -> {
            final MultiBufferSource.BufferSource lines = mc.renderBuffers().bufferSource();
            LevelRenderer.renderLineBox(new PoseStack(), lines.getBuffer(RenderType.lines()), b.move(eye.reverse()), 0.4F, 1, 0.5F, 1);
            lines.endBatch(RenderType.lines());
        });
    }
}
