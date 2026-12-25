package dev.acemagex.trellis.client;

import dev.acemagex.heddle.api.client.HudFrame;
import dev.acemagex.heddle.api.client.HudPiece;
import dev.acemagex.heddle.api.client.HudQuery;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.client.HudRow.Cell;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.LastPlanted;
import dev.acemagex.trellis.wiring.client.GardenViews;
import dev.acemagex.trellis.wiring.client.RingPress;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * {@link HudRow} in Heddle's row by the crosshair, for a gardener of the garden. A picture is the GUI sprite
 * {@code trellis:garden/<icon>} (9 x 9) where a resource pack has one, and a vanilla item at half size until then; a
 * species' seed is a chip in its placeholder plant's colour, ringed when it was bred here.
 */
final class GardenHud implements HudPiece {

    static final ResourceLocation ID = Trellis.id("garden");
    private static final int ICON = 9;
    private static final int GAP = 6;
    private static final int LINE = 11;
    private static final int PIP = 3;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int LIT = 0xFF8FE36B;
    private static final int SPENT = 0xFF4A4A4A;
    private static final int SPARE = 0xFFFFD75E;
    private static final int CHOSEN = 0xFFFFE9A8;
    private static final int DARK = 0xC0101010;

    /** Every picture there is, with the item that stands in for it until it is drawn. */
    static final Map<String, Supplier<Item>> STAND_INS = Map.of(
            "tier", () -> Items.FLOWER_POT,
            "mana", () -> Items.LAPIS_LAZULI,
            "mode/mattock", () -> Items.IRON_PICKAXE,
            "mode/watering_can", () -> Items.WATER_BUCKET,
            "mode/scythe", () -> Items.IRON_HOE,
            "mode/trowel", () -> Items.IRON_SHOVEL,
            "defence", () -> Items.SHIELD);

    /** The row as last made: asked for several times a frame, and it changes with a tick at most. */
    private HudRow row;
    private long madeAt = Long.MIN_VALUE;

    private Optional<HudRow> row(final LocalPlayer player) {
        final long now = player.level().getGameTime();
        if (now != madeAt) {
            madeAt = now;
            row = GardenViews.held(player.getUUID()).filter(s -> !s.view().over())
                    .map(s -> HudRow.of(s.view(), now - s.at(), mode(player), LastPlanted.here())).orElse(null);
        }
        return Optional.ofNullable(row);
    }

    private static Mode mode(final LocalPlayer player) {
        final ItemStack held = player.getMainHandItem();
        return held.getItem() instanceof GardeningTool ? GardeningTool.mode(held) : null;
    }

    @Override
    public boolean visible(final HudQuery q) {
        return !RingPress.ringOpen() && row(q.player()).isPresent();   // a ring is where this row would be
    }

    @Override
    public int width(final HudQuery q) {
        return row(q.player()).map(r -> Math.max(width(r.tools()), width(r.seeds()))).orElse(0);
    }

    @Override
    public int height(final HudQuery q) {
        return row(q.player()).map(r -> r.seeds().isEmpty() ? LINE : 2 * LINE).orElse(0);
    }

    @Override
    public void render(final HudFrame f) {
        final HudRow r = row(f.player()).orElse(null);
        if (r == null) return;
        final int wide = Math.max(width(r.tools()), width(r.seeds()));
        draw(f.graphics(), r.tools(), f.x() + (wide - width(r.tools())) / 2, f.y());
        draw(f.graphics(), r.seeds(), f.x() + (wide - width(r.seeds())) / 2, f.y() + LINE);
    }

    private static int width(final List<Cell> line) {
        int w = 0;
        for (final Cell c : line) w += width(c) + GAP;
        return Math.max(0, w - GAP);
    }

    private static int width(final Cell c) {
        final int pips = c.cap() + c.spares();
        final int text = Minecraft.getInstance().font.width(c.text());
        return (c.icon().equals("more") ? 0 : ICON + 1) + pips * (PIP + 1) + (text > 0 ? text + (pips > 0 ? 2 : 0) : 0);
    }

    private static void draw(final GuiGraphics g, final List<Cell> line, final int left, final int y) {
        final Font font = Minecraft.getInstance().font;
        int x = left;
        for (final Cell c : line) {
            final int end = x + width(c);
            if (c.chosen()) g.fill(x - 1, y + ICON, end, y + ICON + 1, CHOSEN);
            if (!c.icon().equals("more")) {
                icon(g, c.icon(), x, y);
                x += ICON + 1;
            }
            // a lit charge is tall and a spent one short, so the two are told apart without their colours
            for (int i = 0; i < c.cap(); i++, x += PIP + 1) g.fill(x, i < c.full() ? y + 1 : y + 5, x + PIP, y + 8, i < c.full() ? LIT : SPENT);
            for (int i = 0; i < c.spares(); i++, x += PIP + 1) g.fill(x, y + 1, x + PIP, y + 8, SPARE);
            if (c.cap() + c.spares() > 0) x += 2;
            g.drawString(font, c.text(), x, y + 1, c.chosen() ? CHOSEN : WHITE);
            x = end + GAP;
        }
    }

    private static void icon(final GuiGraphics g, final String icon, final int x, final int y) {
        final int kind = icon.indexOf('/');
        if (icon.startsWith("seed/") || icon.startsWith("bred/")) {
            final String species = icon.substring(kind + 1);
            g.fill(x, y, x + ICON - 1, y + ICON - 1, icon.startsWith("bred/") ? SPARE : DARK);
            g.fill(x + 1, y + 1, x + ICON - 2, y + ICON - 2, 0xFF000000 | TileModels.colour(species));
            return;
        }
        final ResourceLocation sprite = Trellis.id("garden/" + icon);
        if (has(sprite)) {
            g.blitSprite(sprite, x, y, ICON, ICON);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.5625f, 0.5625f, 1);
        g.renderItem(new ItemStack(STAND_INS.get(icon).get()), 0, 0);
        g.pose().popPose();
    }

    /** The GUI's own atlas answers a sprite it does not have with the missing one. */
    private static boolean has(final ResourceLocation sprite) {
        return Minecraft.getInstance().getGuiSprites().getSprite(sprite).contents().name().equals(sprite);
    }
}
