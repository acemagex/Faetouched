package dev.acemagex.stint.client.pattern;

import dev.acemagex.stint.pattern.PatternShapes.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * The pattern editor's palette (knowledge/archive/suite-api-sketches/stint/api-sketch-patterns.md, section 4.4): rows of the game's own buttons along
 * the bottom of the screen, the log still seen above them. It pauses nothing. Choosing a tool closes it; a turn, a mirror, an undo or
 * anything else that may be wanted again leaves it open. Turns and mirrors are named as the player sees the log.
 */
final class EditorPalette extends Screen {

    private static final int WIDE = 56;
    private static final int HIGH = 20;
    private static final int LABEL = 56;
    private static final int GAP = 2;
    private static final int MOST = 7;

    private record Tool(Button button, BooleanSupplier can) { }

    private record Row(Component label, int y) { }

    private final List<Tool> tools = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private int row;
    private int column;

    EditorPalette() {
        super(Component.translatable("stint.pattern.palette"));
    }

    @Override
    protected void init() {
        tools.clear();
        rows.clear();
        row = 0;
        final EditorClient ed = EditorClient.INSTANCE;
        final BooleanSupplier always = () -> true;
        final BooleanSupplier piece = () -> ed.floating().isPresent() || !ed.selection().isEmpty();
        final BooleanSupplier chosen = () -> ed.floating().isEmpty() && !ed.selection().isEmpty();

        row("shape");
        for (final Shape s : Shape.values()) tool("stint.pattern.shape." + s.name().toLowerCase(Locale.ROOT), () -> ed.shape() != s, true, () -> ed.shape(s));
        row("mode");
        tool("stint.pattern.mode.edit", ed::selecting, true, () -> ed.selecting(false));
        tool("stint.pattern.mode.select", () -> !ed.selecting(), true, () -> ed.selecting(true));
        tool("stint.pattern.palette.layer", always, false, ed::toggleLayer);
        row("selection");
        tool("stint.pattern.palette.all", () -> ed.floating().isEmpty() && ed.cells().count() > 0, false, ed::selectAll);
        tool("stint.pattern.palette.none", chosen, false, ed::selectNone);
        tool("stint.pattern.palette.delete", chosen, false, ed::delete);
        tool("stint.pattern.palette.copy", chosen, false, ed::copy);
        tool("stint.pattern.palette.paste", ed::hasCopy, true, ed::paste);
        tool("stint.pattern.palette.move", chosen, true, ed::lift);
        row("turn");
        tool("stint.pattern.palette.spin_left", piece, false, () -> ed.rotate(Direction.UP, -1));
        tool("stint.pattern.palette.spin_right", piece, false, () -> ed.rotate(Direction.UP, 1));
        // about the way the player faces, whose tip is away from them: a positive quarter goes clockwise as they see it
        tool("stint.pattern.palette.roll_left", piece, false, () -> ed.rotate(EditorClient.facing(), -1));
        tool("stint.pattern.palette.roll_right", piece, false, () -> ed.rotate(EditorClient.facing(), 1));
        tool("stint.pattern.palette.tip_away", piece, false, () -> ed.rotate(EditorClient.right(), -1));
        tool("stint.pattern.palette.tip_toward", piece, false, () -> ed.rotate(EditorClient.right(), 1));
        row("mirror");
        tool("stint.pattern.palette.mirror_side", piece, false, () -> ed.mirror(EditorClient.right()));
        tool("stint.pattern.palette.mirror_up", piece, false, () -> ed.mirror(Direction.UP));
        tool("stint.pattern.palette.mirror_deep", piece, false, () -> ed.mirror(EditorClient.facing()));
        row("editor");
        tool("stint.pattern.palette.undo", () -> ed.can(false), false, () -> ed.step(false));
        tool("stint.pattern.palette.redo", () -> ed.can(true), false, () -> ed.step(true));
        tool("stint.pattern.palette.leave", always, true, ed::leave);
        refresh();
    }

    private int top() {
        return height - 6 * (HIGH + GAP) - 8;
    }

    private int leftmost() {
        return (width - LABEL - MOST * (WIDE + GAP)) / 2;
    }

    private void row(final String name) {
        rows.add(new Row(Component.translatable("stint.pattern.palette.row." + name), top() + row * (HIGH + GAP)));
        row++;
        column = 0;
    }

    private void tool(final String key, final BooleanSupplier can, final boolean closes, final Runnable what) {
        final Button b = Button.builder(Component.translatable(key), x -> {
            what.run();
            if (closes) onClose();
            else refresh();
        }).bounds(leftmost() + LABEL + column * (WIDE + GAP), top() + (row - 1) * (HIGH + GAP), WIDE, HIGH).build();
        column++;
        tools.add(new Tool(b, can));
        addRenderableWidget(b);
    }

    /** Buttons that can do nothing now are greyed. */
    private void refresh() {
        for (final Tool t : tools) t.button().active = t.can().getAsBoolean();
    }

    @Override
    public void tick() {
        if (!EditorClient.INSTANCE.editing()) onClose();
        else refresh();
    }

    @Override
    public void renderBackground(final GuiGraphics g, final int mouseX, final int mouseY, final float partial) {
        // no blur and no dimming of the world: the log is what is being looked at
        g.fill(leftmost() - 6, top() - 6, leftmost() + LABEL + MOST * (WIDE + GAP) + 4, height, 0xA0101010);
    }

    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partial) {
        super.render(g, mouseX, mouseY, partial);
        for (final Row r : rows) g.drawString(Minecraft.getInstance().font, r.label(), leftmost(), r.y() + 6, 0xFFE0E0E0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
