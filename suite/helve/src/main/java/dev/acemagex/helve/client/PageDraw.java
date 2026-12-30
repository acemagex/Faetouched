package dev.acemagex.helve.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneLook;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.surface.SurfaceMessages;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import org.joml.Vector3f;

/**
 * Shows a part's page while the player looks closer: a sheet that stands in the world left of the part, where the words don't, or the
 * same on the screen. Nothing in the world covers either. The mouse wheel turns a page with more lines than there is room for.
 */
final class PageDraw {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int SHEET = 0xE0101010;
    /** Pixels of a sheet beyond its letters on each side, as Heddle draws it. */
    private static final int MARGIN = 2;
    /** Blocks. Nearer than that a sheet would be cut off by the eye. */
    private static final double NEAREST = 0.6;
    private static final double FARTHEST = 4;
    /** Heddle takes no wider text. */
    private static final double WIDEST = 16;

    private static final PageText.Letters LETTERS = new PageText.Letters() {
        @Override
        public int width(final Component words) {
            return Minecraft.getInstance().font.width(words);
        }

        @Override
        public List<Component> split(final Component words, final int room) {
            return Minecraft.getInstance().font.getSplitter().splitLines(words, room, Style.EMPTY).stream().map(PageDraw::words).toList();
        }
    };

    private final ClientSurfaces surfaces;
    private final Looking looking;
    private SurfaceMessages.Pages of;
    private PageText text;
    private int screenWide;
    private int screenHigh;
    private int top;
    private int shown;
    /** What is read now: the heads, and the rows that fit. */
    private List<Component> lines = List.of();
    private PageStand stand;
    /** How far left of where the crosshair lay the part began when the sheet was set up. */
    private double part;
    /** The page is of another part since that part was last looked at. */
    private boolean another;
    private TargetIdentity placed;

    PageDraw(final ClientSurfaces surfaces, final Looking looking) {
        this.surfaces = surfaces;
        this.looking = looking;
    }

    private static Component words(final FormattedText row) {
        final MutableComponent out = Component.empty();
        row.visit((style, words) -> {
            out.append(Component.literal(words).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** After {@link Closer#tick}. */
    void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final Optional<SurfaceMessages.Pages> now = looking.page().filter(p -> !p.page().isEmpty());
        if (now.isEmpty() || mc.player == null || mc.level == null || mc.options.hideGui) {
            away();
            return;
        }
        final int wide = mc.getWindow().getGuiScaledWidth();
        final int high = mc.getWindow().getGuiScaledHeight();
        final boolean resized = wide != screenWide || high != screenHigh;
        final boolean other = of == null || !of.id().equals(now.get().id()) || !of.part().equals(now.get().part());
        final boolean changed = of == null || !of.page().equals(now.get().page());
        final boolean anew = other || resized || changed;
        if (changed && (other || !of.page().title().equals(now.get().page().title()))) top = 0;   // another page, not newer numbers on the same
        screenWide = wide;
        screenHigh = high;
        of = now.get();
        if (other) another = true;
        if (anew) {
            text = PageText.of(of.page(), PageBox.room(wide), LETTERS);
            read();
        }
        if (ClientConfig.PAGE.get() == ClientConfig.Sheet.SCREEN) {
            unplace();
            return;
        }
        final Optional<AABB> box = surfaces.box(of.id(), of.part());
        final boolean at = looking.at(of.id(), of.part());
        final boolean moved = stand == null || resized || at && !fits(mc.player, box);
        if (at) another = false;
        if (moved) {
            stand = stand(mc.player, box);
            part = box.map(b -> stand.left(mc.player.getEyePosition(), b)).orElse(0.0);
        }
        if (anew || moved || placed == null || HeddleClientApi.scenes().get(Helve.PAGE, placed).isEmpty()) place();
    }

    /** Which lines are read now. A text of Heddle's has at most so many. */
    private void read() {
        final int fits = Math.min(Drawing.Text.MAX_LINES, PageBox.lines(screenHigh)) - text.heads().size();
        final int all = text.rows().size();
        shown = all <= fits ? all : Math.max(1, fits - 1);
        top = PageBox.scrolled(top, 0, all, shown);
        lines = new ArrayList<>(text.heads());
        lines.addAll(text.rows().subList(top, top + shown));
        if (shown < all) lines.add(Component.translatable("helve.page.more", top + 1, top + shown, all).withStyle(ChatFormatting.GRAY));
    }

    private int wide() {
        return Math.max(text.wide(), shown < text.rows().size() ? LETTERS.width(lines.getLast()) : 0);
    }

    // ---- in the world ----------------------------------------------------------------------------------------------------------

    /** Whether the sheet may stay where it is for who looks at the part it is about. Another part than before must not lie behind it. */
    private boolean fits(final LocalPlayer p, final Optional<AABB> box) {
        final Vec3 eye = p.getEyePosition();
        return stand.keeps(eye, p.getViewVector(1), screenWide, screenHigh) && (!another || box.filter(b -> stand.left(eye, b) > beside()).isEmpty());
    }

    private PageStand stand(final LocalPlayer p, final Optional<AABB> box) {
        final Vec3 eye = p.getEyePosition();
        final double far = box.map(AABB::getCenter).map(eye::distanceTo).orElse(FanRing.REACH);
        return PageStand.before(eye, p.getViewVector(1), p.getYRot(), Mth.clamp(far, NEAREST, FARTHEST), Zoom.fov(Minecraft.getInstance().options.fov().get(), ClientConfig.ZOOM.get()), screenHigh);
    }

    /** Whether the crosshair lies on the sheet: its reader looks at no part, and is not done. */
    boolean aimed() {
        final LocalPlayer p = Minecraft.getInstance().player;
        return placed != null && p != null && stand.on(p.getEyePosition(), p.getViewVector(1), beside(), wide() + 2 * MARGIN, high());
    }

    private double beside() {
        return PageBox.beside(part, wide() + 2 * MARGIN, screenWide);
    }

    private int high() {
        return lines.size() * WordBox.ROW + 2 * MARGIN;
    }

    private void place() {
        final double wide = wide() + 2 * MARGIN + 1;   // one to spare, so that no rounding breaks the widest line
        final Vec3 at = stand.at(-beside() - wide / 2, high() / 2.0);
        final Vector3f turn = new FanScene.Facing(stand.ahead(), stand.right(), stand.up()).turn();
        final Drawing.Text sheet = Drawing.Text.of("page", new Anchor.Point(Minecraft.getInstance().level.dimension(), at), lines, (float) Math.min(WIDEST, wide * stand.pixel()), (float) (WordBox.ROW * stand.pixel()))
                .withPose(PropPose.DEFAULT.withTurn(new Vector3f(turn.x + 90, turn.y, 0))).withBacking(SHEET);   // a text lies on its back until it is turned up
        final TargetIdentity target = TargetIdentity.of(Helve.PAGE, Minecraft.getInstance().level.dimension(), new TargetId.AtBlock(BlockPos.containing(at)));
        if (!target.equals(placed)) unplace();
        HeddleClientApi.scenes().put(Helve.PAGE, Scene.of(target).withDrawings(List.of(sheet)), SceneLook.FRONT);
        placed = target;
    }

    private void unplace() {
        if (placed != null) HeddleClientApi.scenes().remove(Helve.PAGE, placed);
        placed = null;
    }

    void away() {
        unplace();
        of = null;
        text = null;
        stand = null;
        lines = List.of();
        top = 0;
    }

    // ---- on the screen ---------------------------------------------------------------------------------------------------------

    void screen(final GuiGraphics g) {
        final Minecraft mc = Minecraft.getInstance();
        if (text == null || placed != null || ClientConfig.PAGE.get() != ClientConfig.Sheet.SCREEN || mc.options.hideGui || mc.screen != null) return;   // hidden since the last tick
        final Font font = mc.font;
        final int x = Math.max(PageBox.EDGE, g.guiWidth() / 2 - PageBox.BESIDE - wide());
        final int y = Math.max(PageBox.EDGE, (g.guiHeight() - high()) / 2);
        g.fill(x - MARGIN, y - MARGIN, x + wide() + MARGIN, y + lines.size() * WordBox.ROW, SHEET);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x, y + i * WordBox.ROW, WHITE);
    }

    /** Before the hotbar has it. */
    void scrolled(final InputEvent.MouseScrollingEvent e) {
        if (text == null || Minecraft.getInstance().screen != null || shown >= text.rows().size() || e.getScrollDeltaY() == 0) return;
        e.setCanceled(true);
        top = PageBox.scrolled(top, e.getScrollDeltaY() > 0 ? -2 : 2, text.rows().size(), shown);
        read();
        if (placed != null) place();
    }
}
