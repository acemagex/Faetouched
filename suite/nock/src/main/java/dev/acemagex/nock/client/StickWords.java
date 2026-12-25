package dev.acemagex.nock.client;

import dev.acemagex.nock.rules.BowShape;
import dev.acemagex.nock.rules.WordPlace;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.StickFrame;
import dev.acemagex.nock.stick.Word;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * The words beside the bows and the arrows. Each is drawn on the screen, over the place in the world it is about, and not in the world itself: there Heddle's
 * outline ran across the letters and a shader pack drew them in patches. Client thread only.
 */
final class StickWords {

    private static final double PIXEL = 1 / 16.0;
    /** Farther off a word is not told: on the screen it would be as large as one close by. */
    private static final double NEAR = 10;
    private static final int BACKING = 0x90000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFFF6A5A;

    private record Said(Component text, boolean warns, Vec3 at) { }

    /** How a frame was seen, and how far from the player's eye that was. */
    private record View(Matrix4f onScreen, Vec3 eye, double off) { }

    /** What the things drawn in this frame say, one word each. */
    private final Map<BlockPos, Said> said = new HashMap<>();
    private View view;

    /** A bow that is drawn in this frame has a word beside it. */
    void say(final StickEntity stick, final Word word, final double time) {
        double x = 0;
        double y = 4 * PIXEL;
        if (word.ofPart() && stick.bow().isPresent()) {
            final StickFrame.Place p = StickFrame.part(stick.shownLimbs(time), stick.wordPart(), stick.shownDraw(time));
            x = p.x();
            y = p.y() + 4 * PIXEL;
        } else if (!word.ofGrip()) {
            y = -BowShape.hook(stick.shownDraw(time)) - 2 * PIXEL;
        }
        say(stick.getBlockPos(), Component.translatable(word.key()), word.warns, StickFrame.world(stick.getBlockPos(), stick.facing(), x, y, -3 * PIXEL));
    }

    /** Whatever is drawn at a block in this frame has a word beside it. */
    void say(final BlockPos of, final Component text, final boolean warns, final Vec3 at) {
        said.put(of, new Said(text, warns, at));
    }

    /** Remembers how this frame was seen. A portal is a view of its own in the same frame: the one nearest the player's eye is their own. */
    void world(final RenderLevelStageEvent e) {
        if (said.isEmpty() || e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        final Vec3 eye = e.getCamera().getPosition();
        final LocalPlayer player = Minecraft.getInstance().player;
        final double off = player == null ? 0 : eye.distanceTo(player.getEyePosition(e.getPartialTick().getGameTimeDeltaPartialTick(true)));
        if (view == null || off <= view.off()) view = new View(new Matrix4f(e.getProjectionMatrix()).mul(e.getModelViewMatrix()), eye, off);
    }

    void screen(final GuiGraphics g) {
        if (said.isEmpty()) return;
        final Minecraft mc = Minecraft.getInstance();
        if (view != null && mc.screen == null) said.values().forEach(s -> draw(g, mc.font, s));
        clear();
    }

    /** What was said in a frame with no screen layers is not kept for a later one. */
    void clear() {
        said.clear();
        view = null;
    }

    private void draw(final GuiGraphics g, final Font font, final Said s) {
        final Vec3 d = s.at().subtract(view.eye());
        if (d.lengthSqr() > NEAR * NEAR) return;
        final Vector4f v = view.onScreen().transform(new Vector4f((float) d.x, (float) d.y, (float) d.z, 1));
        if (v.w <= 0.01F) return;
        final int wide = font.width(s.text());
        final int x = Math.round((v.x / v.w + 1) / 2 * g.guiWidth());
        if (WordPlace.aside(g.guiWidth(), x)) return;
        final int y = Math.round((1 - v.y / v.w) / 2 * g.guiHeight());
        final WordPlace p = WordPlace.of(g.guiWidth(), g.guiHeight(), wide, font.lineHeight, x, y);
        g.fill(p.x() - 3, p.y() - 2, p.x() + wide + 2, p.y() + font.lineHeight, BACKING);
        g.drawString(font, s.text(), p.x(), p.y(), s.warns() ? RED : WHITE);
    }
}
