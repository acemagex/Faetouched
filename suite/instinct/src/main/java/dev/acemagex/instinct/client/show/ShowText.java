package dev.acemagex.instinct.client.show;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.instinct.core.show.Choices;
import dev.acemagex.instinct.core.show.Layer;
import dev.acemagex.instinct.core.show.Sheet;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.core.show.Stack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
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
    /** How a reason names somebody. */
    private static final Pattern ID = Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");

    private record Row(int x, FormattedCharSequence text) {
    }

    /** A label's lines, where it would lie, the size of its letters and how far off its place is. */
    private record Label(Stack.Box box, float size, double far, List<FormattedCharSequence> lines) {
    }

    private final ShowClient view;
    private final ShowLines lines;
    /** Made anew each tick and not each frame. */
    private List<Row> panel = List.of();
    private float size = 1;
    private int wide;
    /** Those of this frame. */
    private final List<Label> labels = new ArrayList<>();

    ShowText(final ShowClient view, final ShowLines lines) {
        this.view = view;
        this.lines = lines;
    }

    // ---- the panel ----

    void tick() {
        panel = List.of();
        final Shot shot = view.shots.get(view.focus());
        final Minecraft mc = Minecraft.getInstance();
        final Entity who = shot == null ? null : mc.level.getEntity(view.focus());
        if (who == null || !view.shows(Layer.CHOICES)) return;
        final Sheet sheet = view.sheet(shot);
        if (sheet == null) return;
        final int t = (int) (mc.level.getGameTime() - shot.now().clock());
        final List<MutableComponent> text = new ArrayList<>();
        final List<Integer> indents = new ArrayList<>();
        text.add(coloured(who.getName().getString() + ": " + I18n.get("instinct.show.state", shot.now().state(), Math.max(0, t - shot.now().since())), HEAD).withStyle(ChatFormatting.BOLD));
        indents.add(0);
        for (final Choices.Line l : Choices.of(sheet, shot, t, new Words(mc.level))) {
            final MutableComponent c = Component.empty();
            for (final Choices.Span s : l.spans()) c.append(coloured(s.text(), colour(s.tone())));
            text.add(c);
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
        lay(mc, text, indents);
    }

    private void lay(final Minecraft mc, final List<MutableComponent> text, final List<Integer> indents) {
        final int across = Math.min(320, mc.getWindow().getGuiScaledWidth() * 2 / 5);
        for (final float s : SIZES) {
            size = s;
            wide = (int) (across / s);
            final int fits = (int) ((mc.getWindow().getGuiScaledHeight() - EDGE - FOOT) / s / LINE);
            final List<Row> rows = new ArrayList<>();
            for (int i = 0; i < text.size(); i++) {
                final int in = indents.get(i) * 8;
                boolean first = true;
                for (final FormattedCharSequence l : mc.font.split(text.get(i), wide - in - 14)) {
                    rows.add(new Row(first ? in : in + 8, l));
                    first = false;
                }
            }
            panel = rows.size() <= fits ? rows : rows.subList(0, Math.max(0, fits));
            if (rows.size() <= fits) return;
        }
    }

    private static String named(final ClientLevel level, final String said) {
        return ID.matcher(said).replaceAll(m -> Matcher.quoteReplacement(new Words(level).who(m.group())));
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

    private record Words(ClientLevel level) implements Choices.Words {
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
            return I18n.get("instinct.show.someone");
        }
    }

    // ---- a frame ----

    void render(final GuiGraphics to, final DeltaTracker time) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || view.shots.isEmpty() || mc.options.hideGui) return;
        final float part = time.getGameTimeDeltaPartialTick(false);
        for (final Map.Entry<Integer, Shot> e : view.shots.entrySet()) {
            final Entity who = mc.level.getEntity(e.getKey());
            if (who != null) label(to, mc, who, e.getValue(), view.pinned(e.getKey()), part);
        }
        labels(to, mc.font);
        panel(to, mc.font);
    }

    /** The nearest lies where it belongs, and others make way for it. */
    private void labels(final GuiGraphics to, final Font font) {
        labels.sort(Comparator.comparingDouble(Label::far));
        final List<Stack.Box> boxes = Stack.up(labels.stream().map(Label::box).toList());
        final PoseStack pose = to.pose();
        for (int n = boxes.size() - 1; n >= 0; n--) {
            final Stack.Box box = boxes.get(n);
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

    private void panel(final GuiGraphics to, final Font font) {
        if (panel.isEmpty()) return;
        final PoseStack pose = to.pose();
        pose.pushPose();
        pose.translate(EDGE, EDGE, BEFORE); // to the left: a minimap lies at the right
        pose.scale(size, size, 1);
        to.fill(0, 0, wide, panel.size() * LINE + 4, PANEL);
        for (int i = 0; i < panel.size(); i++) to.drawString(font, panel.get(i).text(), 4 + panel.get(i).x(), 3 + i * LINE, HEAD, false);
        pose.popPose();
    }

    private void label(final GuiGraphics to, final Minecraft mc, final Entity who, final Shot shot, final boolean pinned, final float part) {
        final Vec3 at = who.getPosition(part);
        final Shot.Now now = shot.now();
        if (now != null && (!pinned || view.shows(Layer.MIND))) over(to, mc.font, at.add(0, who.getBbHeight() + 0.5, 0), mind(mc, now, pinned));
        for (final Shot.Mate m : shot.pack()) {
            final Entity mate = mc.level.getEntity(m.entity());
            if (mate == null) continue;
            final String part1 = m.part().equals("none") ? I18n.get("instinct.show.no_part") : m.part();
            final String turn = m.turn() == Shot.STRIKES ? I18n.get("instinct.show.strikes") : m.turn() == Shot.GIVEN ? I18n.get("instinct.show.turn") : "";
            final String all = (m.leads() ? I18n.get("instinct.show.leads") + ", " : "") + part1 + (turn.isEmpty() ? "" : ", " + turn);
            // at its feet, clear of its state over its head
            over(to, mc.font, mate.getPosition(part), List.of(coloured(all, ShowLines.turn(m.turn())).getVisualOrderText()));
            if (m.to() != null) over(to, mc.font, ShowLines.vec(m.to()).add(0, 1.3, 0), List.of(coloured(m.part(), ShowLines.turn(m.turn())).getVisualOrderText()));
        }
        for (final Shot.Track t : shot.route()) {
            if (t.kind() != Shot.CROSSING || t.points().isEmpty()) continue;
            final String said = I18n.get(t.reaches() ? "instinct.show.crosses" : "instinct.show.offered", t.word());
            over(to, mc.font, ShowLines.vec(t.points().get(t.points().size() - 1)).add(0, 1, 0), List.of(coloured(said, 0xFF99FF).getVisualOrderText()));
        }
        if (shot.sight() != null && shot.sight().home() != null && who.getId() == view.focus()) {
            over(to, mc.font, ShowLines.vec(shot.sight().home()).add(0, 3.3, 0), List.of(coloured(I18n.get("instinct.show.home"), 0xFFCC00).getVisualOrderText()));
        }
    }

    private static List<FormattedCharSequence> mind(final Minecraft mc, final Shot.Now now, final boolean pinned) {
        final List<FormattedCharSequence> out = new ArrayList<>();
        if (now.still() != null) out.add(coloured(now.still().equals(Shot.RISES) ? I18n.get("instinct.show.rises") : I18n.get("instinct.show.stands_still", now.still()), BAD).getVisualOrderText());
        if (now.state() != null) out.add(coloured(I18n.get("instinct.show.state", now.state(), Math.max(0, mc.level.getGameTime() - now.clock() - now.since())), HEAD).getVisualOrderText());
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
