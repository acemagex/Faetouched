package dev.acemagex.instinct.client.tune;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.instinct.client.show.ShowClient;
import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.tune.Changes;
import dev.acemagex.instinct.core.tune.Desk;
import dev.acemagex.instinct.core.tune.Dial;
import dev.acemagex.instinct.world.TuneNet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/**
 * Draws the tuning, at the side or over all of the screen, and knows from its last picture what lies under the mouse. Without
 * a mouse it is only looked at.
 */
final class Board {
    /** Smaller than the game's letters, as the debug view's. */
    private static final float SIZE = 0.8f;
    private static final int LINE = 10;
    private static final int EDGE = 4;
    /** How far it lies before the interface, as the debug view's panel does, and behind it so dark that nothing is read through it. */
    private static final int BEFORE = 100;
    private static final int BACK = 0xE0101014;
    /** Over all there is far more to read, and the minimap lies under it. */
    private static final int BACK_FULL = 0xF4101014;
    private static final int FIELD = 0xFF26262E;
    private static final int LIT = 0xFF3A3A46;
    private static final int TRACK = 0xFF4A4A55;
    private static final int HEAD = 0xFFFFFFFF;
    private static final int PLAIN = 0xFFCCCCCC;
    private static final int FAINT = 0xFF999999;
    private static final int GOOD = 0xFF66EE77;
    private static final int BAD = 0xFFFF7766;
    private static final int CHANGED = TuneClient.TURNED;

    /** At the side: as wide as what is left beside the hotbar, and below what a minimap takes of the right side (ShowText's MAP_HIGH). */
    private static final int HOTBAR = 182;
    private static final double MAP_HIGH = 0.46;

    /** A text, and how wide its lines may be. Over all of the screen there are many, so their lines are kept from frame to frame. */
    private record Wrapped(String s, int wide) {
    }

    private static final int KEPT = 600;
    private final Map<Wrapped, List<FormattedCharSequence>> split = new HashMap<>();

    /** Something under the mouse, in the board's own measure. */
    private record Zone(double x, double y, double wide, double high, @Nullable Dial dial, @Nullable DoubleConsumer press) {
        boolean holds(final double px, final double py) {
            return px >= x && px < x + wide && py >= y && py < y + high;
        }
    }

    private final TuneClient of;
    private List<Zone> zones = new ArrayList<>();
    private GuiGraphics to;
    private Font font;
    private double left;
    private double top;
    private double mouseX;
    private double mouseY;
    /** Nothing is pressed or pointed at outside of this, while a list is drawn. */
    private double clipFrom;
    private double clipTo;

    /** What the debug view knows of one of the kind, for this picture. */
    private ShowClient.@Nullable Known known;
    /** The state or door under the mouse, in this picture. */
    private Desk.@Nullable Does under;
    /** The slider that is held, and where it lies. */
    @Nullable private Dial held;
    private double heldAt;
    private double heldWide;
    /** The number that is typed, or the search; and whether the first letter takes the place of what is there. */
    @Nullable private Dial.Key typed;
    private boolean searching;
    private String text = "";
    private boolean fresh;
    private double scrolled;
    private double most;

    Board(final TuneClient of) {
        this.of = of;
    }

    // ---- the two pictures ----

    void panel(final GuiGraphics g, final double mx, final double my) {
        final double x = (g.guiWidth() + HOTBAR) / 2.0 + EDGE;
        final double y = Math.ceil(g.guiHeight() * MAP_HIGH);
        begin(g, x, y, mx, my);
        final int w = (int) ((g.guiWidth() - EDGE - x) / SIZE);
        final int h = (int) ((g.guiHeight() - EDGE - y) / SIZE);
        g.fill(0, 0, w, h, BACK);
        final int in = w - 2 * EDGE;
        int at = EDGE;
        choose(EDGE, at, in, creature(of.desk.creature()), HEAD, by -> creature((int) by));
        at += LINE + 2;
        choose(EDGE, at, in, title(), PLAIN, by -> of.topic((int) by));
        at += LINE + 4;
        final int foot = h - LINE - 5;
        final int words = foot - 4 * LINE - 2;
        list(of.does(), of.shown(), at, words - 3, in, false);
        words(EDGE, words, in, 4);
        if (mx < 0) line(I18n.get("instinct.tune.keys", TuneClient.MOUSE.getTranslatedKeyMessage().getString(), TuneClient.SHOW.getTranslatedKeyMessage().getString()), EDGE, foot + 2, FAINT);
        else buttons(EDGE, foot, in, true);
        end();
    }

    /** What the numbers at the side are of: a search made over all of the screen holds there too. */
    private String title() {
        if (of.door != null) return I18n.get("instinct.tune.in_door");
        if (!of.search.isEmpty()) return I18n.get("instinct.tune.found", of.search);
        final Desk.Topic topic = topic();
        return topic == null ? I18n.get("instinct.tune.nothing") : name(topic.id());
    }

    void full(final GuiGraphics g, final double mx, final double my) {
        begin(g, 0, 0, mx, my);
        final int w = (int) Math.ceil(g.guiWidth() / SIZE);
        final int h = (int) Math.ceil(g.guiHeight() / SIZE);
        g.fill(0, 0, w, h, BACK_FULL);
        final int side = Math.min(170, w / 5);
        final int right = Math.min(230, w * 3 / 10);
        sidebar(EDGE, side, h);
        final int x = side + 3 * EDGE;
        final int in = w - right - 3 * EDGE - x;
        final boolean open = searching;
        field(x, EDGE, in, open ? text + "_" : of.search.isEmpty() ? I18n.get("instinct.tune.search") : of.search, of.search.isEmpty() && !open ? FAINT : HEAD, () -> {
            finish();
            searching = true;
            text = of.search;
        });
        left += x * SIZE;
        g.pose().translate(x, 0, 0);
        list(of.does(), of.shown(), EDGE + LINE + 8, h - EDGE, in, true);
        left -= x * SIZE;
        g.pose().translate(-x, 0, 0);
        changes(w - right - EDGE, right, h);
        end();
    }

    private void begin(final GuiGraphics g, final double x, final double y, final double mx, final double my) {
        to = g;
        font = Minecraft.getInstance().font;
        known = ShowClient.known(of.desk.creature());
        zones = new ArrayList<>();
        under = null;
        left = x;
        top = y;
        mouseX = mx < 0 ? -1e6 : mx;
        mouseY = my < 0 ? -1e6 : my;
        clipFrom = -1e9;
        clipTo = 1e9;
        final PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, BEFORE);
        pose.scale(SIZE, SIZE, 1);
    }

    private void end() {
        to.pose().popPose();
    }

    // ---- its parts ----

    private void line(final String s, final double x, final double y, final int colour) {
        to.drawString(font, s, (int) x, (int) y, colour, false);
    }

    /** As much of a text as fits. */
    private String cut(final String s, final int wide) {
        return font.width(s) <= wide ? s : font.plainSubstrByWidth(s, Math.max(0, wide - font.width("\u2026"))) + "\u2026";
    }

    /** Marks a place that something is done with; gives whether the mouse is over it. */
    private boolean zone(final double x, final double y, final double wide, final double high, @Nullable final Dial dial, @Nullable final DoubleConsumer press) {
        final double from = Math.max(y, clipFrom);
        final double until = Math.min(y + high, clipTo);
        if (until <= from) return false;
        final Zone z = new Zone(left + x * SIZE, top + from * SIZE, wide * SIZE, (until - from) * SIZE, dial, press);
        zones.add(z);
        return z.holds(mouseX, mouseY);
    }

    private int button(final int x, final int y, final String s, final int colour, final Runnable press) {
        final int wide = font.width(s) + 8;
        final boolean over = zone(x, y, wide, LINE + 3, null, at -> press.run());
        to.fill(x, y, x + wide, y + LINE + 3, over ? LIT : FIELD);
        line(s, x + 4, y + 2, colour);
        return x + wide + 3;
    }

    /** One of several, with the one before and the one after it to either side. */
    private void choose(final int x, final int y, final int wide, final String s, final int colour, final DoubleConsumer by) {
        final boolean back = zone(x, y - 1, 12, LINE + 1, null, at -> by.accept(-1));
        final boolean on = zone(x + wide - 12, y - 1, 12, LINE + 1, null, at -> by.accept(1));
        line("<", x + 3, y, back ? HEAD : FAINT);
        line(">", x + wide - 9, y, on ? HEAD : FAINT);
        final String shown = cut(s, wide - 28);
        line(shown, x + (wide - font.width(shown)) / 2.0, y, colour);
    }

    private void field(final int x, final int y, final int wide, final String s, final int colour, final Runnable press) {
        final boolean over = zone(x, y, wide, LINE + 3, null, at -> press.run());
        to.fill(x, y, x + wide, y + LINE + 3, over ? LIT : FIELD);
        line(cut(s, wide - 8), x + 4, y + 2, colour);
    }

    private void buttons(final int x, final int y, final int wide, final boolean panel) {
        final int n = of.changes.size();
        final int all = n + of.switched();
        final String back = I18n.get("instinct.tune.all_back", all);
        final String full = I18n.get("instinct.tune.full");
        int at = button(x, y, I18n.get("instinct.tune.save", n), n > 0 ? GOOD : FAINT, () -> act(n, TuneNet.Act.SAVE));
        final boolean slim = panel && at + font.width(back) + font.width(full) + 19 > x + wide; // a small window
        at = button(at, y, slim ? "\u21A9 " + all : back, all > 0 ? PLAIN : FAINT, () -> act(all, TuneNet.Act.ALL_BACK));
        if (panel && at + font.width(full) + 8 <= x + wide) button(x + wide - font.width(full) - 8, y, full, PLAIN, () -> of.go(TuneClient.Mode.FULL));
        else if (panel) return; // its key does it too
        else button(at, y, I18n.get("instinct.tune.panel"), PLAIN, () -> of.go(TuneClient.Mode.PANEL));
    }

    private void act(final int n, final String what) {
        finish();
        if (n > 0) of.all(what);
    }

    /** What was said of the last act, or else what the number pointed at does. */
    private void words(final int x, final int y, final int wide, final int lines) {
        final Dial d = of.dial(of.at);
        final boolean said = !of.says.isEmpty();
        final boolean door = !said && ShowClient.door(mouseX, mouseY) != null;
        final String s = said ? of.says : door ? I18n.get("instinct.tune.door") : under != null ? words(under) : d == null ? topic() == null ? "" : topic().says() : d.says();
        int at = y;
        final String is = d == null || said || door || under != null ? "" : moment(d);
        if (!is.isEmpty()) {
            line(cut(is, wide), x, at, GOOD);
            at += LINE;
        }
        for (final FormattedCharSequence l : split(s, wide, is.isEmpty() ? lines : lines - 1)) {
            to.drawString(font, l, x, at, said ? of.good ? GOOD : BAD : PLAIN, false);
            at += LINE;
        }
    }

    /** What the facts are that a condition holds it against, and what it was itself in a moment they look back at. */
    private String moment(final Dial d) {
        if (d.ring().equals(Dial.HOME) && (known == null || known.shot().sight() == null || known.shot().sight().land() == null)) return I18n.get("instinct.tune.no_home");
        if (known == null) return "";
        final List<String> out = new ArrayList<>();
        final Double then = known.stopped() && d.place().get(0).equals("numbers") ? known.sheet().numbers().get(d.place().get(1)) : null;
        if (then != null && then != of.value(d)) out.add(I18n.get("instinct.tune.then", Json.number(then)));
        for (final String a : d.against()) if (known.is(a) != null) out.add(I18n.get("instinct.tune.is", a, Expr.say(known.is(a))));
        return String.join(", ", out);
    }

    /** What a state is or when a door opens, and what becomes of it switched off. */
    private String words(final Desk.Does d) {
        final String says = d.state() ? d.says() : d.says().isEmpty() ? I18n.get("instinct.tune.always") : d.says();
        return of.on(d) || d.still().isEmpty() ? says : I18n.get("instinct.tune.still", String.join(", ", d.still())) + " " + says;
    }

    private List<FormattedCharSequence> split(final String s, final int wide, final int lines) {
        if (split.size() > KEPT) split.clear();
        final List<FormattedCharSequence> all = split.computeIfAbsent(new Wrapped(s, wide), w -> font.split(Component.literal(w.s()), w.wide()));
        return all.size() <= lines ? all : all.subList(0, lines);
    }

    // ---- the numbers ----

    /** What it does and then its numbers from one height to another, with the words of each where there is room for them. */
    private void list(final List<Desk.Does> does, final List<Dial> dials, final int from, final int until, final int wide, final boolean full) {
        clipFrom = from;
        clipTo = until;
        to.enableScissor((int) left, (int) (top + from * SIZE), (int) Math.ceil(left + (wide + 2 * EDGE) * SIZE), (int) (top + until * SIZE));
        double y = from - scrolled;
        for (final Desk.Does d : does) {
            final List<FormattedCharSequence> words = full ? split(words(d), wide - 30, d.state() ? 2 : 3) : List.of();
            final int high = LINE + 3 + words.size() * LINE;
            if (y + high > from && y < until) does(d, y, wide, high, words);
            y += high;
        }
        if (!does.isEmpty()) y += 4;
        String topic = null;
        for (final Dial d : dials) {
            if (full && !d.topic().equals(topic)) {
                topic = d.topic();
                if (y + LINE > from && y < until) {
                    line(name(topic), EDGE, y + 2, HEAD);
                    final String says = says(topic);
                    line(cut(says, wide - font.width(name(topic)) - 10), EDGE + font.width(name(topic)) + 8, y + 2, FAINT);
                }
                y += LINE + 6;
            }
            final List<FormattedCharSequence> words = full ? split(d.says(), wide - 8, 3) : List.of();
            final int high = full ? LINE + 5 + words.size() * LINE : LINE + 7;
            if (y + high > from && y < until) {
                if (full) wide(d, y, wide, high, words);
                else slim(d, y, wide, high);
            }
            y += high;
        }
        to.disableScissor();
        clipFrom = -1e9;
        clipTo = 1e9;
        most = Math.max(0, y + scrolled - until);
        scrolled = Math.min(scrolled, most);
        if (dials.isEmpty() && does.isEmpty()) line(I18n.get("instinct.tune.nothing"), EDGE, from, FAINT);
        if (most <= 0) return;
        final double all = most + until - from;
        final int bar = (int) Math.max(8, (until - from) * (until - from) / all);
        final int at = (int) (from + (until - from - bar) * scrolled / most);
        to.fill(wide + EDGE + 2, at, wide + EDGE + 4, at + bar, TRACK);
    }

    /** A state with its switch and what sends one there, or one of its doors with its switch. */
    private void does(final Desk.Does d, final double y, final int wide, final int high, final List<FormattedCharSequence> words) {
        final boolean fold = d.state() && of.topic.equals(Desk.DOES);
        final boolean over = zone(0, y, wide + 2 * EDGE, high, null, fold ? at -> of.unfolded = d.id().equals(of.unfolded) ? "" : d.id() : null);
        if (over) {
            under = d;
            to.fill(0, (int) y, wide + 2 * EDGE, (int) y + high, FIELD);
        }
        final boolean on = of.on(d);
        final int x = EDGE + (d.state() ? 0 : 10);
        zone(x - 2, y, 13, LINE + 2, null, at -> of.turn(d, !on));
        to.fill(x, (int) y + 1, x + 9, (int) y + 10, on ? GOOD : BAD);
        if (!on) to.fill(x + 1, (int) y + 2, x + 8, (int) y + 9, BACK | 0xFF000000);
        int room = wide - (x - EDGE) - 13;
        if (d.state()) {
            final String now = I18n.get("instinct.tune.now");
            final int across = font.width(now) + 8;
            final boolean by = zone(EDGE + wide - across, y, across, LINE + 2, null, at -> of.send(d));
            to.fill(EDGE + wide - across, (int) y, EDGE + wide, (int) y + LINE + 2, by ? LIT : TRACK);
            line(now, EDGE + wide - across + 4, y + 2, HEAD);
            room -= across + 4;
        }
        line(cut(name(d, false), room), x + 13, y + 2, !on ? FAINT : over ? HEAD : PLAIN);
        for (int i = 0; i < words.size(); i++) to.drawString(font, words.get(i), x + 13, (int) y + LINE + 2 + i * LINE, FAINT, false);
    }

    /** Whether the mouse is over a number, which is then the one pointed at: not while another is dragged or typed. */
    private boolean over(final Dial d, final double y, final int wide, final int high) {
        final boolean over = zone(0, y, wide + 2 * EDGE, high, d, null);
        if (over && held == null && typed == null) of.point(d);
        return over;
    }

    /** At the side: its name and what it is, and the slider under both. */
    private void slim(final Dial d, final double y, final int wide, final int high) {
        final boolean over = over(d, y, wide, high);
        if (over || d.key().equals(of.at)) to.fill(0, (int) y, wide + 2 * EDGE, (int) y + high, FIELD);
        final String is = value(d);
        final int across = font.width(is);
        zone(EDGE + wide - across - 4, y, across + 8, LINE, d, at -> begin(d));
        line(is, EDGE + wide - across, y + 1, colour(d));
        line(cut(d.name(), wide - across - 6), EDGE, y + 1, over ? HEAD : PLAIN);
        slider(d, EDGE, y + LINE + 1, wide);
    }

    /** Over all: name, slider and value in one line, and what it does under them. */
    private void wide(final Dial d, final double y, final int wide, final int high, final List<FormattedCharSequence> words) {
        final boolean over = over(d, y, wide, high);
        if (over || d.key().equals(of.at)) to.fill(0, (int) y, wide + 2 * EDGE, (int) y + high - 1, FIELD);
        final int name = wide / 3;
        final int across = wide * 2 / 9;
        line(cut(d.name(), name - 6), EDGE, y + 2, over ? HEAD : PLAIN);
        slider(d, EDGE + name, y + 5, across);
        final int from = EDGE + name + across + 8;
        zone(from - 4, y, wide - from + 4, LINE + 3, d, at -> begin(d));
        final boolean changed = of.changes.containsKey(d.key());
        line(cut(value(d), wide - from - (changed ? 10 : 0)), from, y + 2, colour(d));
        if (changed) back(d.key(), wide - 4, y + 1);
        for (int i = 0; i < words.size(); i++) to.drawString(font, words.get(i), EDGE + 6, (int) y + LINE + 3 + i * LINE, FAINT, false);
    }

    private void back(final Dial.Key k, final int x, final double y) {
        final boolean over = zone(x - 2, y - 1, 11, LINE + 2, of.dial(k), at -> of.back(k));
        line("\u21A9", x, y, over ? HEAD : CHANGED);
    }

    private int colour(final Dial d) {
        return d.key().equals(typed) ? HEAD : of.value(d) != d.value() ? CHANGED : HEAD;
    }

    /** What it is, what it was where that is another, and what that comes to in seconds. */
    private String value(final Dial d) {
        if (d.key().equals(typed)) return text + "_";
        final double v = of.value(d);
        final String is = v == d.value() ? Json.number(v) : Json.number(d.value()) + " \u2192 " + Json.number(v);
        return switch (d.unit()) {
            case "" -> is;
            case "ticks" -> is + " " + I18n.get("instinct.tune.ticks", seconds(v / 20));
            case "blocks a tick" -> is + " " + I18n.get("instinct.tune.blocks_a_tick", seconds(v * 20));
            default -> is + " " + d.unit();
        };
    }

    private static String seconds(final double s) {
        return Json.number(Math.round(s * 100) / 100.0);
    }

    private void slider(final Dial d, final int x, final double y, final int wide) {
        zone(x - 3, y - 2, wide + 6, 8, d, at -> {
            finish();
            held = d;
            heldAt = left + x * SIZE;
            heldWide = wide * SIZE;
            drag(at);
        });
        final int line = (int) y + 1;
        to.fill(x, line, x + wide, line + 2, TRACK);
        final int own = x + (int) Math.round(d.share(d.value()) * wide);
        final int now = x + (int) Math.round(d.share(of.value(d)) * wide);
        final boolean changed = of.value(d) != d.value();
        if (changed) to.fill(Math.min(own, now), line, Math.max(own, now), line + 2, CHANGED);
        to.fill(own, line - 1, own + 1, line + 3, FAINT);
        to.fill(now - 1, line - 2, now + 2, line + 4, changed ? CHANGED : HEAD);
        if (known == null) return;
        for (final String a : d.against()) {
            if (!(known.is(a) instanceof Double v) || v < d.least() || v > d.most()) continue;
            final int is = x + (int) Math.round(d.share(v) * wide);
            to.fill(is, line - 2, is + 1, line + 4, GOOD);
        }
    }

    // ---- over all: what there is, and what is changed ----

    private void sidebar(final int x, final int wide, final int h) {
        int y = EDGE;
        for (final String c : of.creatures) {
            final boolean is = c.equals(of.desk.creature());
            final boolean over = zone(x, y, wide, LINE + 3, null, at -> {
                finish();
                of.open(c);
            });
            if (is || over) to.fill(x, y, x + wide, y + LINE + 3, is ? LIT : FIELD);
            line(cut(creature(c), wide - 8), x + 4, y + 2, is ? HEAD : PLAIN);
            y += LINE + 4;
        }
        y += 6;
        final List<Desk.Topic> all = new ArrayList<>(List.of(new Desk.Topic("", "")));
        all.addAll(of.desk.topics());
        for (final Desk.Topic t : all) {
            if (y + LINE > h) break;
            final boolean is = of.search.isEmpty() && t.id().equals(of.topic);
            final boolean over = zone(x, y, wide, LINE + 1, null, at -> {
                finish();
                of.topic(t.id());
            });
            if (is || over) to.fill(x, y, x + wide, y + LINE + 1, is ? LIT : FIELD);
            final long changed = of.desk.dials().stream().filter(d -> (t.id().isEmpty() || d.topic().equals(t.id())) && of.changes.containsKey(d.key())).count();
            line(cut(t.id().isEmpty() ? I18n.get("instinct.tune.all") : name(t.id()), wide - 20), x + 4, y + 1, is ? HEAD : PLAIN);
            if (changed > 0) line(String.valueOf(changed), x + wide - 4 - font.width(String.valueOf(changed)), y + 1, CHANGED);
            y += LINE + 1;
        }
    }

    private void changes(final int x, final int wide, final int h) {
        buttons(x, EDGE, wide, false);
        int y = EDGE + LINE + 8;
        if (!of.says.isEmpty()) {
            for (final FormattedCharSequence l : split(of.says, wide, 12)) {
                to.drawString(font, l, x, y, of.good ? GOOD : BAD, false);
                y += LINE;
            }
            y += 4;
        }
        if (of.switched() > 0) {
            line(I18n.get("instinct.tune.off"), x, y, FAINT);
            y += LINE + 3;
            for (final Desk.Does d : of.desk.does()) {
                if (of.on(d) || y + LINE > h / 2) continue;
                line(cut(name(d, true), wide - 14), x, y, BAD);
                final boolean over = zone(x + wide - 12, y - 1, 11, LINE + 2, null, at -> of.turn(d, true));
                line("\u21A9", x + wide - 10, y, over ? HEAD : CHANGED);
                y += LINE + 2;
            }
            y += 4;
        }
        line(I18n.get(of.changes.isEmpty() ? "instinct.tune.unchanged" : "instinct.tune.changed"), x, y, FAINT);
        y += LINE + 3;
        for (final Map.Entry<Dial.Key, Changes.Change> e : of.changes.entrySet()) {
            if (y + 2 * LINE > h) {
                line("\u2026", x, y, FAINT);
                break;
            }
            final Dial d = of.dial(e.getKey());
            final Changes.Change c = e.getValue();
            final String file = e.getKey().file().substring(e.getKey().file().lastIndexOf('/') + 1);
            line(cut(d == null ? e.getKey().toString() : d.name(), wide - 14), x, y, PLAIN);
            back(e.getKey(), x + wide - 10, y);
            line(cut(Json.number(c.from()) + " \u2192 " + Json.number(c.to()), wide), x + 6, y + LINE, CHANGED);
            final String by = file.replaceFirst("\\.json$", "") + ", " + c.by();
            line(cut(by, wide / 2), x + wide - Math.min(wide / 2, font.width(by)), y + LINE, FAINT);
            y += 2 * LINE + 3;
        }
    }

    // ---- names ----

    /** A state by its name, and a door by where it leads: by itself, away from its state, by where it leads from too. */
    private static String name(final Desk.Does d, final boolean alone) {
        if (d.state()) return d.id();
        final String from = d.of().equals("anytime") ? I18n.get("instinct.tune.anytime") + " " : alone ? d.of() + " " : "";
        return from + "\u2192 " + d.to();
    }

    @Nullable
    private Desk.Topic topic() {
        for (final Desk.Topic t : of.desk.topics()) if (t.id().equals(of.topic)) return t;
        return null;
    }

    /** One of the engine's own topics has a name, and a state is called as its file calls it. */
    private static String name(final String topic) {
        return topic.startsWith("#") ? I18n.get("instinct.tune.topic." + topic.substring(1)) : topic;
    }

    private String says(final String topic) {
        for (final Desk.Topic t : of.desk.topics()) if (t.id().equals(topic)) return t.says();
        return "";
    }

    private static String creature(final String id) {
        final ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null || id.isEmpty() ? I18n.get("instinct.tune.nobody") : BuiltInRegistries.ENTITY_TYPE.getOptional(key).map(t -> t.getDescription().getString()).orElse(id);
    }

    private void creature(final int by) {
        final int i = of.creatures.indexOf(of.desk.creature());
        if (of.creatures.size() > 1) of.open(of.creatures.get(Math.floorMod(i + by, of.creatures.size())));
    }

    // ---- the mouse ----

    void top() {
        scrolled = 0;
    }

    boolean holds() {
        return held != null;
    }

    boolean press(final double x, final double y, final int button) {
        if (button != 0) return false;
        for (int i = zones.size() - 1; i >= 0; i--) {
            final Zone z = zones.get(i);
            if (!z.holds(x, y)) continue;
            if (z.dial != null) of.point(z.dial);
            if (z.press == null) continue;
            finish();
            z.press.accept(x);
            return true;
        }
        finish();
        return false;
    }

    boolean drag(final double x) {
        if (held == null) return false;
        of.turn(held, held.at((x - heldAt) / heldWide));
        return true;
    }

    void release() {
        held = null;
    }

    void scroll(final double by) {
        scrolled = Math.max(0, Math.min(most, scrolled - by * 2 * LINE));
    }

    // ---- the keys ----

    /** The mouse goes back to the game: what was typed at the side holds, and nothing is typed or held any more. */
    void leave() {
        if (of.mode == TuneClient.Mode.PANEL) finish();
        typed = null;
        searching = false;
        held = null;
    }

    private void begin(final Dial d) {
        finish();
        of.point(d);
        typed = d.key();
        text = Json.number(of.value(d));
        fresh = true;
    }

    /** What was typed holds, if it is a number. */
    private void finish() {
        final Dial d = of.dial(typed);
        typed = null;
        searching = false;
        if (d == null || fresh) return;
        try {
            of.turn(d, Double.parseDouble(text.replace(',', '.')));
        } catch (final NumberFormatException ex) {
            of.say(I18n.get("instinct.tune.no_number", text), false);
        }
    }

    boolean type(final char c) {
        if (typed == null && !searching) return false;
        if (typed != null && "0123456789.,-".indexOf(c) < 0) return true;
        text = (fresh ? "" : text) + c;
        fresh = false;
        find();
        return true;
    }

    private void find() {
        if (!searching) return;
        of.search = text;
        scrolled = 0;
    }

    /** Whether the key was the board's: while something is typed all of them are, and else the arrows turn the number last pointed at. */
    boolean key(final int key) {
        if (typed != null || searching) {
            if (key == InputConstants.KEY_BACKSPACE) {
                text = fresh || text.isEmpty() ? "" : text.substring(0, text.length() - 1);
                fresh = false;
                find();
            } else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) finish();
            else if (key == InputConstants.KEY_ESCAPE) {
                if (searching) of.search = "";
                typed = null;
                searching = false;
            } else return key < InputConstants.KEY_F1 || key > InputConstants.KEY_F12;
            return true;
        }
        final Dial d = of.dial(of.at);
        final int by = key == InputConstants.KEY_RIGHT ? 1 : key == InputConstants.KEY_LEFT ? -1 : 0;
        if (d == null || by == 0) return false;
        of.step(d, Screen.hasShiftDown() ? 10 * by : by);
        return true;
    }
}
