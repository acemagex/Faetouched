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
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Draws the words about a part, at the place the player chose, and the bar of a hold. */
final class WordsDraw {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BACKING = 0x90000000;
    /** Blocks to a GUI pixel for words in the world. */
    private static final float SCALE = 0.009F;
    private static final int WORLD_ROOM = 130;
    /** Words in the world are drawn this share of the way to their part and as much smaller: they look the same, and the part next to it can't hide them. */
    private static final float NEARER = 0.5F;

    private final ClientSurfaces surfaces;
    private final Looking looking;
    private final ClientFan fan;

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
        if (looking.surface() == null && !fan.isOpen() || mc.options.hideGui || mc.screen != null) return;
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
        if (ClientConfig.WORDS.get() != ClientConfig.Place.CROSSHAIR) return;
        final List<FormattedCharSequence> rows = rows(mc.font, looking.words(), WordBox.room(g.guiWidth()));
        write(g, mc.font, rows, WordBox.of(g.guiWidth(), g.guiHeight(), widest(mc.font, rows), rows.size()));
    }

    private static void write(final GuiGraphics g, final Font font, final List<FormattedCharSequence> rows, final WordBox b) {
        if (rows.isEmpty()) return;
        g.fill(b.x() - 3, b.y() - 2, b.x() + b.wide() + 3, b.y() + b.high(), BACKING);
        for (int i = 0; i < rows.size(); i++) g.drawString(font, rows.get(i), b.x(), b.y() + i * WordBox.ROW, WHITE);
    }

    /** In the world, beside the part, turned to the player. Drawn along with the block entities, so a shader pack treats it as it treats a name over a creature. */
    void world(final RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || looking.surface() == null) return;
        final Minecraft mc = Minecraft.getInstance();
        // Heddle outlines what is looked at; the place an arrow points at is looked at by nobody.
        looking.aim().flatMap(a -> surfaces.box(a.to(), a.part())).ifPresent(b -> {
            final Vec3 eye = e.getCamera().getPosition();
            final MultiBufferSource.BufferSource lines = mc.renderBuffers().bufferSource();
            LevelRenderer.renderLineBox(new PoseStack(), lines.getBuffer(RenderType.lines()), b.move(eye.reverse()), 0.4F, 1, 0.5F, 1);
            lines.endBatch(RenderType.lines());
        });
        if (ClientConfig.WORDS.get() != ClientConfig.Place.PART) return;
        final Optional<AABB> box = surfaces.box(looking.surface(), looking.part());
        final List<FormattedCharSequence> rows = rows(mc.font, looking.words(), WORLD_ROOM);
        if (box.isEmpty() || rows.isEmpty() || mc.options.hideGui) return;
        final Vec3 eye = e.getCamera().getPosition();
        final Vec3 middle = box.get().getCenter();
        // A tall part's words hang at the player's eye rather than at its middle.
        final double y = box.get().getYsize() < 0.5 ? middle.y : Mth.clamp(eye.y - 0.1, box.get().minY, box.get().maxY);
        final PoseStack poses = new PoseStack();
        poses.scale(NEARER, NEARER, NEARER);
        poses.translate(middle.x - eye.x, y - eye.y, middle.z - eye.z);
        poses.mulPose(e.getCamera().rotation());
        poses.translate(Math.max(box.get().getXsize(), box.get().getZsize()) / 2 + 0.12, 0, 0.1);
        poses.scale(SCALE, -SCALE, SCALE);
        final MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        final int top = -rows.size() * WordBox.ROW / 2;
        final String blank = " ".repeat(Mth.positiveCeilDiv(widest(mc.font, rows), mc.font.width(" ")));
        // The backing first, then the words a little nearer: at one depth a shader pack lets the backing eat letters.
        for (int i = 0; i < rows.size(); i++) mc.font.drawInBatch(blank, 0, top + i * WordBox.ROW, WHITE, false, poses.last().pose(), buffers, Font.DisplayMode.NORMAL, 0xA0000000, LightTexture.FULL_BRIGHT);
        buffers.endBatch();
        poses.translate(0, 0, 1);
        for (int i = 0; i < rows.size(); i++) mc.font.drawInBatch(rows.get(i), 0, top + i * WordBox.ROW, WHITE, false, poses.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        buffers.endBatch();
    }
}
