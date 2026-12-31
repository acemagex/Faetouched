package dev.acemagex.instinct.client.show;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.instinct.client.tune.TuneClient;
import dev.acemagex.instinct.core.show.Choices;
import dev.acemagex.instinct.core.show.Layer;
import dev.acemagex.instinct.core.show.Pose;
import dev.acemagex.instinct.core.show.Rewind;
import dev.acemagex.instinct.core.show.Sheet;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.core.show.Stack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The words of the debug view: labels over the creatures, laid where the level's last picture has them, and the panel of
 * choices. Drawn with the interface, so nothing in the world hides them and no shader pack touches them.
 */
final class ShowText {
    private static final int BACK = 0xA0000000;
    /** Behind the panel: a label that lies there must not be read through it. */
    private static final int PANEL = 0xD8000000;
    /** How far it lies before the labels: in the pack their text otherwise shows through it, most likely since ImmediatelyFast gathers the interface's drawing. */
    private static final int BEFORE = 100;
    private static final int HEAD = 0xFFFFFFFF;
    private static final int PLAIN = 0xFFCCCCCC;
    private static final int GOOD = 0xFF66EE77;
    private static final int BAD = 0xFFFF7766;
    private static final int WAIT = 0xFFFFCC55;
    private static final int FAINT = 0xFF999999;

    /** Letters' sizes for the panel: the first with which all of it fits. */
    private static final float[] SIZES = {0.8f, 0.65f, 0.5f};
    private static final int LINE = 10;
    private static final int EDGE = 4;
    /** Left free under the panel, for the last lines of the chat. */
    private static final int FOOT = 64;
    private static final int LABEL = 200;
    /** The width of what stands over the hotbar while they look back, and how far over the lower edge it ends: over the hearts and the game's own words there. */
    private static final int BAR = 300;
    private static final int BAR_FOOT = 74;
    /** How far a label moves up out of the way of others, in heights of a line: one that would have to go farther is cut to its first line, and then left out. */
    private static final int CLIMBS = 6;
    /** What a minimap takes of the upper right corner, as shares of the screen's height: JourneyMap's, at the size it comes with, and its words under it. */
    private static final double MAP_WIDE = 0.36;
    private static final double MAP_HIGH = 0.46;
    /** How a reason names somebody. */
    private static final Pattern ID = Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");

    /** @param of the line of the choices that it belongs to, if it is one of theirs; @param lit whether the number that is being tuned is in that */
    private record Row(int x, FormattedCharSequence text, @Nullable Choices.Line of, boolean lit) {
    }

    /** A label's lines, where it would lie, the size of its letters and how far off its place is. */
    private record Label(Stack.Box box, float size, double far, List<FormattedCharSequence> lines) {
        /** Its first line alone, over the same place. */
        Label first(final Font font) {
            final double wide = (font.width(lines.get(0)) + 4) * size;
            final double high = (LINE + 2) * size;
            return new Label(new Stack.Box(box.x() + (box.wide() - wide) / 2, box.y() + box.high() - high, wide, high), size, far, lines.subList(0, 1));
        }
    }

    private final ShowClient view;
    private final ShowLines lines;
    /** Made anew each tick and not each frame. */
    private List<Row> panel = List.of();
    private float size = 1;
    private int wide;
    /** The lines while they look back, the changes of state along what is kept and where in it they are, from 0 to 1. */
    private List<FormattedCharSequence> bar = List.of();
    private final List<Double> marks = new ArrayList<>();
    private double cursor;
    /** Those of this frame. */
    private final List<Label> labels = new ArrayList<>();

    ShowText(final ShowClient view, final ShowLines lines) {
        this.view = view;
        this.lines = lines;
    }

    // ---- the panel ----

    void tick() {
        panel = List.of();
        final Minecraft mc = Minecraft.getInstance();
        final Moment is = view.moment();
        bar(mc);
        final Shot shot = is.shots().get(view.focus());
        if (shot == null || shot.now() == null || shot.now().state() == null || is.pose(view.focus(), 1) == null || !view.shows(Layer.CHOICES) || TuneClient.playing() && view.past.stopped() == null) return;
        final Sheet sheet = view.sheet(shot);
        if (sheet == null) return;
        final int t = (int) (is.time() - shot.now().clock());
        final List<MutableComponent> text = new ArrayList<>();
        final List<Integer> indents = new ArrayList<>();
        final List<Choices.Line> choices = new ArrayList<>();
        choices.add(null); // its state
        final String tuned = TuneClient.pointed(sheet.creature());
        text.add(coloured(name(mc.level, view.focus()) + ": " + I18n.get("instinct.show.state", shot.now().state(), many("ticks", Math.max(0, t - shot.now().since()))), HEAD).withStyle(ChatFormatting.BOLD));
        indents.add(0);
        for (final Choices.Line l : Choices.of(sheet, shot, t, new Words(mc.level, view.past))) {
            final MutableComponent c = Component.empty();
            for (final Choices.Span s : l.spans()) c.append(coloured(s.text(), colour(s.tone())).withStyle(st -> st.withUnderlined(s.names().contains(tuned))));
            text.add(c);
            choices.add(l);
            indents.add(l.indent());
        }
        if (!shot.changes().isEmpty()) {
            text.add(coloured(I18n.get("instinct.show.changes"), HEAD));
            indents.add(0);
            for (int i = shot.changes().size() - 1; i >= 0; i--) {
                text.add(coloured(named(mc.level, shot.changes().get(i)), FAINT));
                indents.add(1);
            }
        }
        lay(mc, text, indents, choices, tuned);
    }

    /** The line of the choices that is there. */
    @Nullable
    Choices.Line line(final double x, final double y) {
        final int row = (int) Math.floor(((y - EDGE) / size - 3) / LINE);
        return x < EDGE || x >= EDGE + wide * size || row < 0 || row >= panel.size() ? null : panel.get(row).of();
    }

    /** @param choices for the first of the lines what they say; those after them are none */
    private void lay(final Minecraft mc, final List<MutableComponent> text, final List<Integer> indents, final List<Choices.Line> choices, final String tuned) {
        final int across = Math.min(320, mc.getWindow().getGuiScaledWidth() * 2 / 5);
        for (final float s : SIZES) {
            size = s;
            wide = (int) (across / s);
            final int fits = (int) ((mc.getWindow().getGuiScaledHeight() - EDGE - FOOT) / s / LINE);
            final List<Row> rows = new ArrayList<>();
            for (int i = 0; i < text.size(); i++) {
                final int in = indents.get(i) * 8;
                boolean first = true;
                final Choices.Line its = i < choices.size() ? choices.get(i) : null;
                for (final FormattedCharSequence l : mc.font.split(text.get(i), wide - in - 14)) {
                    rows.add(new Row(first ? in : in + 8, l, its, its != null && its.names().contains(tuned)));
                    first = false;
                }
            }
            panel = rows.size() <= fits ? rows : rows.subList(0, Math.max(0, fits));
            if (rows.size() <= fits) return;
        }
    }

    private String named(final ClientLevel level, final String said) {
        return ID.matcher(said).replaceAll(m -> Matcher.quoteReplacement(new Words(level, view.past).who(m.group())));
    }

    private String name(final ClientLevel level, final int creature) {
        final Entity e = level.getEntity(creature);
        final String known = e == null ? view.past.name(creature) : e.getName().getString();
        return known == null ? I18n.get("instinct.show.someone") : known;
    }

    private static MutableComponent coloured(final String s, final int colour) {
        return Component.literal(s).withColor(colour & 0xFFFFFF);
    }

    private static int colour(final Choices.Tone tone) {
        return switch (tone) {
            case HEAD -> HEAD;
            case PLAIN -> PLAIN;
            case GOOD -> GOOD;
            case BAD -> BAD;
            case WAIT -> WAIT;
            case FAINT -> FAINT;
        };
    }

    private record Words(ClientLevel level, ShowPast past) implements Choices.Words {
        @Override
        public String say(final String key, final Object... with) {
            return I18n.get(key, with);
        }

        @Override
        public String who(final String id) {
            try {
                final UUID of = UUID.fromString(id);
                for (final Entity e : level.entitiesForRendering()) if (e.getUUID().equals(of)) return e.getName().getString();
            } catch (final IllegalArgumentException ex) {
                return id;
            }
            final String known = past.name(id); // one that is gone
            return known == null ? I18n.get("instinct.show.someone") : known;
        }
    }

    // ---- stopped ----

    /** What stands over the hotbar while they look back: when this was, all that is kept with each change of state in it, the last change before this, and the keys. */
    private void bar(final Minecraft mc) {
        bar = List.of();
        final Rewind r = view.past.stopped();
        if (r == null) return;
        final int creature = view.last();
        final int first = r.frames().get(0).tick();
        final double all = Math.max(1, r.frames().get(r.frames().size() - 1).tick() - first);
        marks.clear();
        int last = -1;
        for (final int c : r.changes(creature)) {
            marks.add((r.frames().get(c).tick() - first) / all);
            if (c <= r.at()) last++;
        }
        cursor = (r.frame().tick() - first) / all;
        final List<FormattedCharSequence> text = new ArrayList<>();
        text.add(coloured(I18n.get("instinct.show.ago", seconds(r.ago()), seconds(r.reaches())), WAIT).withStyle(ChatFormatting.BOLD).getVisualOrderText());
        text.add(FormattedCharSequence.EMPTY); // the line of time
        final String who = name(mc.level, creature);
        if (marks.isEmpty()) text.add(coloured(I18n.get("instinct.show.unchanged", who), PLAIN).getVisualOrderText());
        else if (last < 0) text.add(coloured(I18n.get("instinct.show.before_changes", who, marks.size()), PLAIN).getVisualOrderText());
        else {
            final Shot s = r.frames().get(r.changes(creature).get(last)).shots().get(creature);
            final Shot.Now n = s == null ? null : s.now();
            final String came = n == null ? I18n.get("instinct.show.is_gone") : n.still() != null ? I18n.get("instinct.show.stands_still", n.still()) : n.state() == null ? I18n.get("instinct.show.ended") : n.state();
            text.add(coloured(I18n.get("instinct.show.change", last + 1, marks.size(), who, came), HEAD).getVisualOrderText());
            if (n != null && n.still() == null && n.why() != null) {
                final List<FormattedCharSequence> why = mc.font.split(coloured(I18n.get("instinct.show.because", named(mc.level, n.why())), PLAIN), BAR - 8);
                text.addAll(why.subList(0, Math.min(2, why.size())));
            }
        }
        text.add(coloured(I18n.get("instinct.show.keys", key(ShowPast.STOP), key(ShowPast.BACK), key(ShowPast.ON), key(ShowPast.EARLIER), key(ShowPast.LATER)), FAINT).getVisualOrderText());
        bar = text;
    }

    private static String seconds(final double s) {
        return String.format(Locale.ROOT, "%.2f", s);
    }

    private static String key(final KeyMapping of) {
        final int code = of.getKey().getValue();
        return switch (code) {
            case InputConstants.KEY_LEFT -> "\u2190";
            case InputConstants.KEY_RIGHT -> "\u2192";
            case InputConstants.KEY_UP -> "\u2191";
            case InputConstants.KEY_DOWN -> "\u2193";
            default -> of.getTranslatedKeyMessage().getString();
        };
    }

    /** Where it lies, or null while nothing is stopped: over the hotbar, and beside the panel where that comes so far down. */
    private Stack.@Nullable Box barAt(final GuiGraphics to) {
        if (bar.isEmpty()) return null;
        final double s = SIZES[0];
        final double left = panel.isEmpty() ? 0 : 2 * EDGE + wide * size;
        final double x = Math.min(to.guiWidth() - BAR * s, Math.max((to.guiWidth() - BAR * s) / 2, left));
        final double high = (bar.size() * LINE + 4) * s;
        return new Stack.Box(x, TuneClient.aside() ? EDGE : to.guiHeight() - BAR_FOOT - high, BAR * s, high); // the numbers lie at the lower right then
    }

    private void bar(final GuiGraphics to, final Font font) {
        final Stack.Box at = barAt(to);
        if (at == null) return;
        final PoseStack pose = to.pose();
        pose.pushPose();
        pose.translate(at.x(), at.y(), BEFORE);
        pose.scale(SIZES[0], SIZES[0], 1);
        to.fill(0, 0, BAR, bar.size() * LINE + 4, PANEL);
        for (int i = 0; i < bar.size(); i++) to.drawString(font, bar.get(i), (BAR - font.width(bar.get(i))) / 2, 3 + i * LINE, HEAD, false);
        final int along = BAR - 16;
        final int y = 3 + LINE + 4;
        to.fill(8, y - 1, 8 + along, y, FAINT);
        for (final double m : marks) to.fill(8 + (int) Math.round(m * along), y - 3, 9 + (int) Math.round(m * along), y + 2, GOOD);
        to.fill(7 + (int) Math.round(cursor * along), y - 4, 10 + (int) Math.round(cursor * along), y + 3, WAIT);
        pose.popPose();
    }

    // ---- a frame ----

    void render(final GuiGraphics to, final DeltaTracker time) {
        final Minecraft mc = Minecraft.getInstance();
        final Moment is = view.moment();
        if (mc.level == null || is.shots().isEmpty() && bar.isEmpty() || mc.options.hideGui || TuneClient.full()) return;
        final long since = System.nanoTime();
        final float part = time.getGameTimeDeltaPartialTick(false);
        for (final Map.Entry<Integer, Shot> e : is.shots().entrySet()) {
            final Pose who = is.pose(e.getKey(), part);
            if (who != null) label(to, mc, is, e.getKey(), who, e.getValue(), part);
        }
        labels(to, mc.font);
        panel(to, mc.font);
        bar(to, mc.font);
        view.cost.add(since);
    }

    /** The nearest lies where it belongs, and others make way for it. */
    private void labels(final GuiGraphics to, final Font font) {
        labels.sort(Comparator.comparingDouble(Label::far));
        final List<Label> laid = new ArrayList<>();
        final List<Stack.Box> boxes = new ArrayList<>();
        final double high = to.guiHeight();
        final Stack.Corners by = new Stack.Corners(to.guiWidth(), panel.isEmpty() ? 0 : 2 * EDGE + wide * size, panel.isEmpty() ? 0 : 2 * EDGE + panel.size() * LINE * size, high * MAP_WIDE, high * MAP_HIGH);
        final Stack.Box bar = barAt(to);
        final int kept = bar == null ? 0 : 1;
        if (bar != null) boxes.add(bar);
        for (final Label l : labels) {
            Label is = l;
            Stack.Box box = lay(by, l, boxes);
            if (box == null && l.lines().size() > 1) {
                is = l.first(font);
                box = lay(by, is, boxes);
            }
            if (box == null) continue;
            laid.add(is);
            boxes.add(box);
        }
        labels.clear();
        labels.addAll(laid);
        final PoseStack pose = to.pose();
        for (int n = labels.size() - 1; n >= 0; n--) {
            final Stack.Box box = boxes.get(n + kept);
            final Label l = labels.get(n);
            pose.pushPose();
            pose.translate(box.x(), box.y(), 0);
            pose.scale(l.size(), l.size(), 1);
            final int across = (int) Math.round(box.wide() / l.size());
            to.fill(0, 0, across, l.lines().size() * LINE + 2, BACK);
            for (int i = 0; i < l.lines().size(); i++) to.drawString(font, l.lines().get(i), (across - font.width(l.lines().get(i))) / 2, 2 + i * LINE, HEAD, false);
            pose.popPose();
        }
        labels.clear();
    }

    /** Where a label can lie near its place, clear of those before it, of the panel and of a minimap; null where it can't. */
    private static Stack.@Nullable Box lay(final Stack.Corners by, final Label l, final List<Stack.Box> among) {
        final Stack.Box box = Stack.up(Stack.beside(l.box(), by), among, CLIMBS * LINE * l.size());
        if (box == null) return null;
        final Stack.Box clear = Stack.beside(box, by); // it may have come up beside one of them
        return clear == box ? box : Stack.up(clear, among, 0);
    }

    private void panel(final GuiGraphics to, final Font font) {
        if (panel.isEmpty()) return;
        final PoseStack pose = to.pose();
        pose.pushPose();
        pose.translate(EDGE, EDGE, BEFORE); // to the left: a minimap lies at the right
        pose.scale(size, size, 1);
        to.fill(0, 0, wide, panel.size() * LINE + 4, PANEL);
        for (int i = 0; i < panel.size(); i++) {
            if (panel.get(i).lit()) to.fill(0, 2 + i * LINE, 2, 2 + (i + 1) * LINE, TuneClient.TURNED);
            to.drawString(font, panel.get(i).text(), 4 + panel.get(i).x(), 3 + i * LINE, HEAD, false);
        }
        pose.popPose();
    }

    private void label(final GuiGraphics to, final Minecraft mc, final Moment is, final int creature, final Pose who, final Shot shot, final float part) {
        final Vec3 at = ShowLines.feet(who);
        final boolean pinned = is.pinned(creature);
        final Shot.Now now = shot.now();
        final List<FormattedCharSequence> head = new ArrayList<>();
        if (now != null && (!pinned || view.shows(Layer.MIND))) head.addAll(mind(mc, is, now, pinned));
        if (shot.search() != null) head.add(search(shot.search()));
        over(to, mc.font, at.add(0, who.high() + 0.5, 0), head);
        for (final Shot.Mate m : shot.pack()) {
            final Pose mate = is.pose(m.entity(), part);
            if (mate == null) continue;
            final String part1 = m.part().equals("none") ? I18n.get("instinct.show.no_part") : m.part();
            final String turn = m.turn() == Shot.STRIKES ? I18n.get("instinct.show.strikes") : m.turn() == Shot.GIVEN ? I18n.get("instinct.show.turn") : "";
            final String all = (m.leads() ? I18n.get("instinct.show.leads") + ", " : "") + part1 + (turn.isEmpty() ? "" : ", " + turn);
            // at its feet, clear of its state over its head
            over(to, mc.font, ShowLines.feet(mate), List.of(coloured(all, ShowLines.turn(m.turn())).getVisualOrderText()));
            if (m.to() != null) over(to, mc.font, ShowLines.vec(m.to()).add(0, 1.3, 0), List.of(coloured(m.part(), ShowLines.turn(m.turn())).getVisualOrderText()));
        }
        for (final Shot.Track t : shot.route()) {
            if ((t.kind() == Shot.OWN || t.kind() == Shot.GUESS) && t.at() < t.points().size() && !t.word().equals("walk")) { // how it goes there, over the middle of that stretch
                final Vec3 from = ShowLines.vec(t.points().get(0));
                over(to, mc.font, from.lerp(ShowLines.vec(t.points().get(t.points().size() - 1)), 0.5).add(0, 0.6, 0), List.of(coloured(t.word(), ShowLines.way(t.word())).getVisualOrderText()));
            }
            if (t.kind() != Shot.CROSSING || t.points().isEmpty()) continue;
            final String said = I18n.get(t.reaches() ? "instinct.show.crosses" : "instinct.show.offered", t.word());
            over(to, mc.font, ShowLines.vec(t.points().get(t.points().size() - 1)).add(0, 1, 0), List.of(coloured(said, 0xFF99FF).getVisualOrderText()));
        }
        if (shot.sight() != null && shot.sight().home() != null && creature == view.focus()) {
            over(to, mc.font, ShowLines.vec(shot.sight().home()).add(0, 3.3, 0), List.of(coloured(I18n.get("instinct.show.home"), 0xFFCC00).getVisualOrderText()));
        }
    }

    /** What its last search came to: how many places, what of the server's time, over how many ticks, and why it ended. */
    private static FormattedCharSequence search(final Shot.Search s) {
        final boolean looks = s.why().equals("looking");
        final String said = I18n.get("instinct.show.searched", many("places", s.looked()), String.format(Locale.ROOT, "%.1f", s.micros() / 1000.0), many("ticks", s.ticks()), I18n.get("instinct.show.why." + s.why()));
        return coloured(s.told() ? said + ", " + I18n.get("instinct.show.told") : said, looks ? WAIT : s.why().equals("none") ? GOOD : BAD).getVisualOrderText();
    }

    private static String many(final String of, final int n) {
        return n == 1 ? I18n.get("instinct.show." + of + ".one") : I18n.get("instinct.show." + of, n);
    }

    private List<FormattedCharSequence> mind(final Minecraft mc, final Moment is, final Shot.Now now, final boolean pinned) {
        final List<FormattedCharSequence> out = new ArrayList<>();
        if (now.still() != null) out.add(coloured(now.still().equals(Shot.RISES) ? I18n.get("instinct.show.rises") : I18n.get("instinct.show.stands_still", now.still()), BAD).getVisualOrderText());
        if (now.state() != null) out.add(coloured(I18n.get("instinct.show.state", now.state(), many("ticks", (int) Math.max(0, is.time() - now.clock() - now.since()))), HEAD).getVisualOrderText());
        if (pinned && now.why() != null) {
            final List<FormattedCharSequence> why = mc.font.split(coloured(I18n.get("instinct.show.because", named(mc.level, now.why())), PLAIN), LABEL);
            out.addAll(why.subList(0, Math.min(3, why.size())));
        }
        return out;
    }

    /** Lays lines over a place, the last of them just above it. */
    private void over(final GuiGraphics to, final Font font, final Vec3 place, final List<FormattedCharSequence> text) {
        final double @Nullable [] at = lines.at(place);
        if (at == null || text.isEmpty() || at[0] < -0.2 || at[0] > 1.2 || at[1] < -0.2 || at[1] > 1.2) return;
        final float s = (float) Mth.clamp(14 / Math.max(1, at[2]), 0.5, 0.9);
        int across = 4;
        for (final FormattedCharSequence l : text) across = Math.max(across, font.width(l) + 4);
        final double high = (text.size() * LINE + 2) * s;
        labels.add(new Label(new Stack.Box(at[0] * to.guiWidth() - across * s / 2, at[1] * to.guiHeight() - high, across * s, high), s, at[2], text));
    }
}
