package dev.acemagex.wicket.client.doorway;

import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Wall;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.EditServerScreen;
import net.minecraft.client.gui.screens.multiplayer.WarningScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * The player's worlds and servers as framed pictures beside the door, and the words over it. Look at one to read what the game's
 * own list says of it, click it to choose it, click it again to give it up. What a list can't hold on one page is leafed through
 * with the arrows or the wheel. The empty frames lead to the game's own screens for a new world and a new server.
 */
final class Gallery {

    private static final double REACH = 9;
    /** So many ticks after a world was given up it is closed, and the worlds may be read anew. */
    private static final int CALM = 100;
    /** Stand-ins, until the castle has its own look. */
    private static final int WOOD = 0xFF3B2A1C, GOLD = 0xFFE0B45A, LIGHT = 0xFFFFE9B0, DARK = 0xFF0B0B10, PLATE = 0xF0101018, WHITE = 0xFFFFFFFF, PALE = 0xFFB8BCC8, DIM = 0xFF70747F, FAINT = 0xFF555555;
    /** The size of one point of the letters, in metres: a name's, a heading's, the door's and the smallest and largest of the words. */
    private static final double NAME = 0.0115, HEADING = 0.021, OVER_DOOR = 0.024, UNDER_THAT = 0.014, SMALLEST = 0.003, LARGEST = 0.013;
    private static final int WORDS_WIDE = 170, OVER_DOOR_WIDE = 230;

    private enum Part { WORLDS, SERVERS }

    private record Target(Part part, Wall.Spot spot) {
    }

    private final Beyond beyond;
    private final Lists lists = new Lists();
    private final int[] page = new int[Part.values().length];
    private Beyond.State state = Beyond.State.NOTHING;
    private Target target;
    private String told = "";
    private boolean here, screen, held, stale;
    private int calm;

    Gallery(final Beyond beyond) {
        this.beyond = beyond;
    }

    private static Wall wall(final Part p) {
        return p == Part.WORLDS ? Wall.WORLDS : Wall.SERVERS;
    }

    private List<Hung> list(final Part p) {
        return p == Part.WORLDS ? lists.worlds() : lists.servers();
    }

    /** The one that hangs there, or null for the empty frame and for a place where nothing hangs. */
    private Hung at(final Part p, final int slot) {
        final int i = page[p.ordinal()] * wall(p).room() + slot;
        return slot < wall(p).room() && i < list(p).size() ? list(p).get(i) : null;
    }

    void tick(final Beyond.State now) {
        state = now;
        final Minecraft mc = Minecraft.getInstance();
        if (!beyond.inCastle() || mc.player == null) {
            forget();
            return;
        }
        // behind the game's screens a world may have been renamed or deleted, or a server added
        if (!here || screen && mc.screen == null) {
            stale = true;
            lists.readServers();
        }
        calm = state.stage() == Beyond.Stage.LOADING || state.stage() == Beyond.Stage.READY ? 0 : here ? calm + 1 : CALM;
        if (stale && calm >= CALM) {
            stale = false;
            lists.readWorlds();
        }
        here = true;
        screen = mc.screen != null;
        lists.tick();
        for (final Part p : Part.values()) page[p.ordinal()] = Math.min(page[p.ordinal()], wall(p).pages(list(p).size()) - 1);
        held = mc.options.keyAttack.isDown() || mc.options.keyUse.isDown();
        target = screen ? null : target(mc.player.getEyePosition(), mc.player.getViewVector(1));
        if (target != null && target.part() == Part.SERVERS) lists.ask();
        tell(mc);
    }

    void forget() {
        if (!here) return;
        here = false;
        target = null;
        told = "";
        lists.forget();
    }

    private Target target(final Vec3 eye, final Vec3 look) {
        for (final Part p : Part.values()) {
            final Wall.Spot s = wall(p).spot(eye, look, REACH);
            if (s != null) return new Target(p, s);
        }
        return null;
    }

    /** The game's own reader says what is looked at. */
    private void tell(final Minecraft mc) {
        final List<Component> words = words(target);
        final String now = words.isEmpty() ? "" : words.getFirst().getString();
        if (now.equals(told)) return;
        told = now;
        if (!words.isEmpty()) mc.getNarrator().sayNow(CommonComponents.joinForNarration(words.toArray(Component[]::new)));
    }

    // ---------------------------------------------------------------- what the player does

    void click(final InputEvent.InteractionKeyMappingTriggered e) {
        if (!here || !beyond.inCastle() || !(e.isAttack() || e.isUseItem())) return;
        final Minecraft mc = Minecraft.getInstance();
        final Target t = target(mc.player.getEyePosition(), mc.player.getViewVector(1));
        if (t == null || t.spot().kind() == Wall.Kind.WALL) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        // the game asks again and again while a button is down
        if (held) return;
        held = true;
        final boolean done = switch (t.spot().kind()) {
            case BACK -> leaf(t.part(), -1);
            case ON -> leaf(t.part(), 1);
            case PICTURE -> choose(mc, t.part(), t.spot().slot());
            case WALL -> false;
        };
        if (done) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    void wheel(final InputEvent.MouseScrollingEvent e) {
        if (!here || !beyond.inCastle() || target == null || e.getScrollDeltaY() == 0 || wall(target.part()).pages(list(target.part()).size()) < 2) return;
        e.setCanceled(true);
        leaf(target.part(), e.getScrollDeltaY() > 0 ? -1 : 1);
    }

    private boolean leaf(final Part p, final int by) {
        final int now = Math.clamp(page[p.ordinal()] + by, 0, wall(p).pages(list(p).size()) - 1);
        final boolean other = now != page[p.ordinal()];
        page[p.ordinal()] = now;
        return other;
    }

    private boolean choose(final Minecraft mc, final Part p, final int slot) {
        if (p == Part.SERVERS && !mc.allowsMultiplayer()) return false;
        if (slot == wall(p).empty()) {
            if (p == Part.WORLDS) CreateWorldScreen.openFresh(mc, null);
            else warned(mc, () -> newServer(mc));
            return true;
        }
        final Hung h = at(p, slot);
        if (h == null) return false;
        if (state.stage() != Beyond.Stage.FAILED && h.is(state.choice())) {
            beyond.cancel();
            return true;
        }
        if (h.barred() != null) return false;
        if (p == Part.SERVERS) warned(mc, () -> beyond.choose(h.choice()));
        else beyond.choose(h.choice());
        return true;
    }

    private static void newServer(final Minecraft mc) {
        final ServerData d = new ServerData(I18n.get("selectServer.defaultName"), "", ServerData.Type.OTHER);
        mc.setScreen(new EditServerScreen(null, yes -> {
            if (yes) Lists.add(d);
            mc.setScreen(null);
        }, d));
    }

    /** The game's own warning about playing with strangers comes first, until the player has switched it off. */
    private static void warned(final Minecraft mc, final Runnable then) {
        if (mc.options.skipMultiplayerWarning) then.run();
        else mc.setScreen(new Warning(then));
    }

    private static final class Warning extends WarningScreen {

        private static final Component TITLE = Component.translatable("multiplayerWarning.header").withStyle(ChatFormatting.BOLD), TEXT = Component.translatable("multiplayerWarning.message");

        private final Runnable then;

        Warning(final Runnable then) {
            super(TITLE, TEXT, Component.translatable("multiplayerWarning.check"), TITLE.copy().append("\n").append(TEXT));
            this.then = then;
        }

        @Override
        protected Layout addFooterButtons() {
            final LinearLayout l = LinearLayout.horizontal().spacing(8);
            l.addChild(Button.builder(CommonComponents.GUI_PROCEED, b -> {
                if (stopShowing.selected()) {
                    minecraft.options.skipMultiplayerWarning = true;
                    minecraft.options.save();
                }
                minecraft.setScreen(null);
                then.run();
            }).build());
            l.addChild(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).build());
            return l;
        }
    }

    // ---------------------------------------------------------------- what they see

    /** What is said of the thing looked at, its name first. */
    private List<Component> words(final Target t) {
        if (t == null || t.spot().kind() != Wall.Kind.PICTURE) return List.of();
        final List<Component> l = new ArrayList<>();
        final Component alone = t.part() == Part.SERVERS && !Minecraft.getInstance().allowsMultiplayer() ? Component.translatable("title.multiplayer.disabled") : null;
        if (t.spot().slot() == wall(t.part()).empty()) {
            l.add(Component.translatable(t.part() == Part.WORLDS ? "selectWorld.create" : "selectServer.add"));
            if (alone != null) l.add(red(alone));
            return l;
        }
        final Hung h = at(t.part(), t.spot().slot());
        if (h == null) return l;
        l.add(h.name());
        l.addAll(h.words());
        final Component barred = alone != null ? alone : h.barred();
        if (state.stage() != Beyond.Stage.FAILED && h.is(state.choice())) l.add(hint("wicket.doorway.click.shut"));
        else if (barred != null) l.add(red(barred));
        else l.add(hint(beyond.noWay() == null ? "wicket.doorway.click.open" : "wicket.doorway.click.leave"));
        return l;
    }

    private static Component red(final Component c) {
        return c.copy().withStyle(ChatFormatting.RED);
    }

    private static Component hint(final String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GOLD);
    }

    void draw(final Ink ink) {
        if (!here) return;
        if (lists.came()) for (final Part p : Part.values()) wall(ink, p);
        overTheDoor(ink);
        final List<Component> words = words(target);
        if (!words.isEmpty()) words(ink, wall(target.part()), target.spot(), words);
    }

    private void wall(final Ink ink, final Part p) {
        final Wall w = wall(p);
        final int pages = w.pages(list(p).size());
        final Component head = Component.translatable(p == Part.WORLDS ? "wicket.menu.worlds" : "wicket.doorway.servers");
        ink.sheet(w.heading(), w.yaw(), () -> {
            ink.words(List.of(head.getVisualOrderText()), 0, pages < 2 ? -0.09 : -0.16, 0, HEADING, WHITE, true);
            if (pages > 1) ink.words(List.of(Component.translatable("wicket.doorway.page", page[p.ordinal()] + 1, pages).getVisualOrderText()), 0, 0.05, 0, NAME, PALE, true);
        });
        if (pages > 1) {
            arrow(ink, p, w, Wall.Kind.BACK, page[p.ordinal()] > 0);
            arrow(ink, p, w, Wall.Kind.ON, page[p.ordinal()] < pages - 1);
        }
        for (int i = 0; i <= w.empty(); i++) {
            final Hung h = at(p, i);
            if (h == null && i != w.empty()) continue;
            final boolean looked = target != null && target.part() == p && target.spot().kind() == Wall.Kind.PICTURE && target.spot().slot() == i;
            ink.sheet(w.picture(i), w.yaw(), () -> frame(ink, p, h, looked));
        }
    }

    private void arrow(final Ink ink, final Part p, final Wall w, final Wall.Kind kind, final boolean leads) {
        final boolean looked = leads && target != null && target.part() == p && target.spot().kind() == kind, on = kind == Wall.Kind.ON;
        ink.sheet(w.arrow(on), w.yaw(), () -> ink.words(List.of(FormattedCharSequence.forward(on ? ">" : "<", Style.EMPTY)), 0, -0.13, 0, 0.034, leads ? looked ? LIGHT : WHITE : DIM, true));
    }

    /** Null: the empty frame. */
    private void frame(final Ink ink, final Part p, final Hung h, final boolean looked) {
        final double in = Wall.SIDE / 2, out = in + Wall.FRAME;
        final boolean chosen = h != null && state.stage() != Beyond.Stage.FAILED && h.is(state.choice());
        final boolean dull = h != null && h.barred() != null || p == Part.SERVERS && !Minecraft.getInstance().allowsMultiplayer();
        ink.plate(-out, -out, out, out, 0.01, looked ? LIGHT : chosen ? GOLD : WOOD);
        ink.plate(-in, -in, in, in, 0.015, DARK);
        final Component name;
        if (h == null) {
            final double arm = 0.16, thick = 0.02;
            ink.plate(-arm, -thick, arm, thick, 0.02, looked ? LIGHT : DIM);
            ink.plate(-thick, -arm, thick, arm, 0.02, looked ? LIGHT : DIM);
            name = Component.translatable(p == Part.WORLDS ? "selectWorld.create" : "selectServer.add");
        } else {
            ink.image(h.picture.at(), -in, -in, in, in, 0.02, dull ? FAINT : WHITE);
            name = h.name();
        }
        ink.words(cut(ink, name, (int) ((Wall.ACROSS - 0.05) / NAME), 2), 0, out + 0.03, 0.01, NAME, looked || chosen ? LIGHT : dull ? DIM : WHITE, true);
    }

    /** At most so many lines; what doesn't fit ends in three points. */
    private static List<FormattedCharSequence> cut(final Ink ink, final Component c, final int wide, final int most) {
        final List<FormattedText> l = ink.font.getSplitter().splitLines(c, wide, Style.EMPTY);
        if (l.size() <= most) return ink.font.split(c, wide);
        final List<FormattedText> r = new ArrayList<>(l.subList(0, most));
        final String points = "...", last = r.removeLast().getString();
        r.add(FormattedText.of(ink.font.plainSubstrByWidth(last, wide - ink.font.width(points)).stripTrailing() + points));
        return Language.getInstance().getVisualOrder(r);
    }

    /** Beside what is looked at and on the door's side, as large as words on the screen but no larger than is good on a wall. */
    private void words(final Ink ink, final Wall w, final Wall.Spot s, final List<Component> words) {
        final Minecraft mc = Minecraft.getInstance();
        final double lens = Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        final double size = Math.clamp(2 * s.far() * lens * mc.getWindow().getGuiScale() / mc.getWindow().getHeight(), SMALLEST, LARGEST);
        final List<FormattedCharSequence> lines = new ArrayList<>();
        for (final Component c : words) lines.addAll(ink.font.split(c, WORDS_WIDE));
        final int wide = lines.stream().mapToInt(ink.font::width).max().orElse(0);
        final double border = 4 * size, u = wide * size + 2 * border, v = (lines.size() * (ink.font.lineHeight + 1) - 1) * size + 2 * border, gap = Wall.SIDE / 2 + Wall.FRAME + 0.04;
        final double x = w.leftwards() ? gap : -gap - u;
        ink.sheet(w.picture(s.slot()), w.yaw(), () -> {
            ink.plate(x, -v / 2, x + u, v / 2, 0.06, PLATE);
            ink.words(lines, x + border, -v / 2 + border, 0.065, size, WHITE, false);
        });
    }

    private void overTheDoor(final Ink ink) {
        final Component why = beyond.noWay();
        final Component name, line;
        switch (state.stage()) {
            case LOADING -> {
                name = name(state.choice());
                line = state.line();
            }
            case READY -> {
                name = name(state.choice());
                line = hint(beyond.view() == null ? "wicket.doorway.ready.joining" : "wicket.doorway.ready");
            }
            case FAILED -> {
                name = name(state.choice());
                line = red(state.line());
            }
            default -> {
                name = Component.empty();
                line = why != null ? why : Component.translatable("wicket.doorway.choose");
            }
        }
        final Doorway d = Doorway.CASTLE;
        ink.sheet(d.point(0, d.high() + 0.62, -0.52), d.yaw(), () -> {
            ink.words(cut(ink, name, (int) (OVER_DOOR_WIDE * UNDER_THAT / OVER_DOOR), 1), 0, -0.24, 0, OVER_DOOR, WHITE, true);
            ink.words(ink.font.split(line, OVER_DOOR_WIDE), 0, 0.02, 0, UNDER_THAT, PALE, true);
        });
    }

    private Component name(final Beyond.Choice c) {
        for (final Part p : Part.values()) for (final Hung h : list(p)) if (h.is(c)) return h.name();
        return switch (c) {
            case Beyond.Save s -> Component.literal(s.folder());
            case Beyond.Server s -> Component.literal(s.data().name);
            case null -> Component.empty();
        };
    }

    /** For a trial: what is looked at, in one line. */
    @Override
    public String toString() {
        return "worlds " + lists.worlds().size() + ", servers " + lists.servers().size() + ", pages " + page[0] + " " + page[1] + ", looks at " + Objects.toString(target);
    }
}
