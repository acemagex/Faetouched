package dev.acemagex.wicket.client.doorway;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.newworld.Typing;
import dev.acemagex.wicket.doorway.Board;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Feel;
import dev.acemagex.wicket.doorway.Gilt;
import dev.acemagex.wicket.doorway.Grip;
import dev.acemagex.wicket.doorway.Lintel;
import dev.acemagex.wicket.doorway.Opening;
import dev.acemagex.wicket.doorway.Stand;
import java.io.IOException;
import java.nio.channels.OverlappingFileLockException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.EditServerScreen;
import net.minecraft.client.gui.screens.multiplayer.WarningScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.DirectoryLock;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;

/**
 * The two orbs beside the door and what a hand does with them: a right click opens one into its wheel, held on the wheel it
 * grabs it, a left click turns to a world or loads the one in the centre, and a punch beside it all closes it again. And the
 * words over the door. Plus on the wheel of worlds has the menu for a new one grow in the wheel's place.
 */
final class Orbs implements Menu.Say {

    private static final Logger LOG = LogUtils.getLogger();
    /** Farther than anybody can stand from it in the room. */
    private static final double REACH = 40;
    /** So many milliseconds minus says why it did nothing. */
    private static final long WHY = 3000;
    private static final int WHITE = 0xFFFFFFFF, PALE = 0xFFB8BCC8;
    /** The bar: its edge, what isn't filled yet, and the upper and the lower half of its gold. */
    private static final int EDGE = 0xFF3B3942, EMPTY = 0xFF15141C, BRIGHT = 0xFFFFD966, DEEP = 0xFFC8821E;
    /** So many points of the lower lines go side by side over the door. */
    private static final int OVER_DOOR_WIDE = 230;

    private record Target(Menu menu, Stand.Spot spot) {
    }

    private final Beyond beyond;
    private final Lists lists = new Lists();
    private final Menu worlds = new Menu(Stand.LEFT, Component.translatable("menu.singleplayer"), Component.translatable("wicket.doorway.no_worlds"), this);
    private final Menu servers = new Menu(Stand.RIGHT, Component.translatable("menu.multiplayer"), Component.translatable("wicket.doorway.no_servers"), this);
    private final List<Menu> both = List.of(worlds, servers);
    private final NewWorld fresh;
    private Beyond.State state = Beyond.State.NOTHING;
    /** The outline of the one the door leads to, and which one that is, or was while its light goes out. */
    private final Gilt gilt = new Gilt();
    /** How the door looks just now. */
    private Opening door = new Opening();
    private Beyond.Choice lit;
    private Target target;
    /** What of the menu for a new world is looked at, and then nothing else is. */
    private Board.Spot part;
    /** The world that was asked for last, and whether the wheel is still to turn to it: a new one isn't in the list at first. */
    private Beyond.Choice listed;
    private boolean turnThere;
    /** The wheel in the hand, and how the hand holds it. */
    private Menu grabbed;
    private Grip grip;
    private String told = "";
    private boolean here, screen, held, used, before;
    /** What waited behind the door was given up, and may still be closing. */
    private boolean givenUp;
    /** The player has just come out of the world that the state names, and can't step back into it. */
    private boolean out;
    private Component why;
    private long whyUntil;

    Orbs(final Beyond beyond) {
        this.beyond = beyond;
        fresh = new NewWorld(beyond);
    }

    private Menu other(final Menu m) {
        return m == worlds ? servers : worlds;
    }

    private static boolean alone() {
        return !Minecraft.getInstance().allowsMultiplayer();
    }

    // ---------------------------------------------------------------- time

    void tick(final Beyond.State now) {
        final Beyond.Stage before = state.stage();
        state = now;
        final Beyond.Left l = beyond.left();
        out = l != Beyond.Left.NO && !(l == Beyond.Left.OPEN && beyond.mayStepBack());
        final Minecraft mc = Minecraft.getInstance();
        if (!beyond.inCastle() || mc.player == null) {
            forget();
            return;
        }
        // behind the game's screens a world may have been made, renamed or deleted, and what the list says of an open one is old once another is open
        if (!here || screen && mc.screen == null) {
            lists.readServers();
            lists.readWorlds();
        } else if (state.stage() != before && (state.stage() == Beyond.Stage.READY || state.stage() == Beyond.Stage.FAILED)) lists.readWorlds();
        // or else the list goes on saying that another game holds it
        if (before != Beyond.Stage.NOTHING && state.stage() == Beyond.Stage.NOTHING) givenUp = true;
        if (givenUp && beyond.closed()) {
            givenUp = false;
            lists.readWorlds();
        }
        if (state.choice() != null) lit = state.choice();
        if (state.choice() instanceof Beyond.Save s && !s.equals(listed)) {
            listed = s;
            if (lists.worlds().stream().noneMatch(h -> h.is(s))) {
                turnThere = true;
                lists.readWorlds();
            }
        }
        here = true;
        screen = mc.screen != null;
        lists.tick();
        worlds.things(lists.worlds());
        if (turnThere && worlds.toChosen()) turnThere = false;
        servers.things(lists.servers());
        held = mc.options.keyAttack.isDown() || mc.options.keyUse.isDown();
        if (servers.bloom.isOpen() && !alone()) lists.ask();
        tell(mc);
    }

    /** Before each picture, so that all of it moves as smoothly as the pictures come. */
    void frame(final float partial, final Opening light, final double seconds) {
        if (!here) return;
        door = light;
        gilt.step(light, seconds);
        final Minecraft mc = Minecraft.getInstance();
        final boolean hands = mc.screen == null;
        final Vec3 eye = mc.player.getEyePosition(partial), look = mc.player.getViewVector(partial);
        target = hands ? target(eye, look) : null;
        part = hands && grabbed == null ? fresh.spot(eye, look) : null;
        if (part != null && target != null) {
            if (target.spot().far() < part.far()) part = null;
            else target = null;
        }
        before = fresh.before(eye, look) || both.stream().anyMatch(m -> m.before(eye, look));
        fresh.frame(mc, eye, look, part, hands && (mc.options.keyUse.isDown() || mc.options.keyAttack.isDown()), seconds);
        worlds.left = fresh.wheel();
        final boolean use = hands && mc.options.keyUse.isDown();
        if (use && !used && target != null && (target.spot().kind() == Stand.Kind.THUMBNAIL || target.spot().kind() == Stand.Kind.WHEEL)) {
            grabbed = target.menu();
            grip = new Grip(grabbed.stand, target.spot(), eye, look);
            grabbed.wheel.grab();
        }
        used = use;
        if (grabbed != null) {
            // the game has turned the view for this picture already
            final double by = use && grabbed.wheel.held() ? grip.pull(eye, look) : Double.NaN;
            if (Double.isNaN(by)) {
                grabbed.wheel.letGo();
                grabbed = null;
            } else grabbed.wheel.pull(by);
        }
        int came = 0;
        for (final Menu m : both) {
            m.readFrom(eye, mc.options.fov().get() / 2.0, seconds);
            // a hand that holds the wheel reaches for nothing else on its way
            final int n = m.step(grabbed == null && target != null && target.menu() == m ? target.spot().kind() : null, seconds);
            // one that was flicked and closed turns on unseen, and nobody shall hear it
            if (m.bloom.isOpen()) came += n;
        }
        if (came > 0) click();
    }

    /** The game's frame round a block says that a click would go to it. Behind an orb or a wheel none does. */
    void outline(final RenderHighlightEvent.Block e) {
        if (here && (before || grabbed != null)) e.setCanceled(true);
    }

    void opening(final ScreenEvent.Opening e) {
        if (here) fresh.opening(e);
    }

    void forget() {
        if (!here) return;
        here = false;
        before = false;
        target = null;
        part = null;
        grabbed = null;
        lit = null;
        listed = null;
        turnThere = false;
        fresh.forget();
        worlds.left = 1;
        told = "";
        for (final Menu m : both) {
            m.close();
            m.step(null, 10);
        }
        lists.forget();
        for (final Menu m : both) m.things(List.of());
    }

    private Target target(final Vec3 eye, final Vec3 look) {
        Target t = null;
        for (final Menu m : both) {
            final Stand.Spot s = m.spot(eye, look);
            if (s != null && s.far() <= REACH && (t == null || s.far() < t.spot().far())) t = new Target(m, s);
        }
        return t;
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    /** The game's own reader says what is looked at, and which world came to stand in the centre. */
    private void tell(final Minecraft mc) {
        final List<Component> l = new ArrayList<>();
        if (target != null) {
            final Menu m = target.menu();
            switch (target.spot().kind()) {
                case ORB -> l.add(m.name);
                case PLUS, MINUS, LAST -> l.add(label(m, target.spot().kind()));
                default -> {
                    if (m.centred() == null) l.add(m.none);
                    else if (m.wheel.settled()) {
                        l.add(m.centred().name());
                        l.addAll(words(m.centred()));
                    } else return;
                }
            }
        }
        if (part != null && part.part() != null) l.add(fresh.said(part.part()));
        final String now = l.isEmpty() ? "" : l.getFirst().getString();
        if (now.equals(told)) return;
        told = now;
        if (!l.isEmpty()) mc.getNarrator().sayNow(CommonComponents.joinForNarration(l.toArray(Component[]::new)));
    }

    // ---------------------------------------------------------------- what the player does

    void click(final InputEvent.InteractionKeyMappingTriggered e) {
        if (!here || !beyond.inCastle() || !(e.isAttack() || e.isUseItem())) return;
        if (part != null) {
            e.setCanceled(true);
            if (held) e.setSwingHand(false);
            else if (fresh.click(part)) click();
            held = true;
            return;
        }
        final Target t = target;
        if (grabbed == null && (t == null || t.spot().kind() == Stand.Kind.ORB && e.isAttack())) {
            // a punch beside the menu, and the game goes on with it as with any other
            if (held) return;
            if (e.isAttack()) punchedBeside();
            else Typing.end();
            return;
        }
        e.setCanceled(true);
        // the game asks again and again while a button is down. The arm swings once, as on a block
        if (held) {
            e.setSwingHand(false);
            return;
        }
        held = true;
        Typing.end();
        if (t == null) return;
        final Menu m = t.menu();
        final boolean done = switch (t.spot().kind()) {
            case ORB -> {
                other(m).close();
                fresh.close();
                m.open();
                yield true;
            }
            case UP -> next(m, -1);
            case DOWN -> next(m, 1);
            case PLUS -> plus(m);
            case MINUS -> minus(m);
            case LAST -> last(m);
            case THUMBNAIL -> e.isAttack() && take(m, t.spot().place());
            // a right click there takes hold of it, see frame()
            case WHEEL, MENU -> false;
        };
        if (done) click();
    }

    /** All of it closes, but for a line that somebody types in: that ends first. */
    private void punchedBeside() {
        if (fresh.typing()) {
            Typing.end();
            return;
        }
        if (fresh.isOpen() && fresh.there() < 0.5) return;
        fresh.close();
        both.forEach(Menu::punchedBeside);
    }

    /** The one that comes into the centre is heard by itself. */
    private static boolean next(final Menu m, final int way) {
        m.wheel.next(way);
        return false;
    }

    /** It only turns there. The worlds that come by are heard by themselves. */
    private static boolean last(final Menu m) {
        m.toLast();
        return false;
    }

    private boolean take(final Menu m, final long place) {
        if (place != m.wheel.place() || !m.wheel.settled()) {
            m.wheel.turnTo(place);
            return false;
        }
        final Hung h = m.at(place);
        // once more on the same one, as in a double click, changes nothing
        if (h == null || chosen(h) || barred(h) != null) return false;
        if (h instanceof Hung.Server) warned(() -> choose(h));
        else choose(h);
        return true;
    }

    /** While the game reads what a new world needs nothing else may open, so it waits for the end of that. */
    private void choose(final Hung h) {
        fresh.letGo(() -> beyond.choose(h.choice()));
    }

    private boolean plus(final Menu m) {
        final Minecraft mc = Minecraft.getInstance();
        if (m == worlds) {
            if (fresh.isWanted()) return false;
            // with no way through the door a new world is made as it always was
            if (beyond.noWay() == null) fresh.open(m.stand, mc.player.getEyePosition(1));
            else CreateWorldScreen.openFresh(mc, null);
        } else if (alone()) return false;
        else {
            warned(() -> {
                final ServerData d = new ServerData(I18n.get("selectServer.defaultName"), "", ServerData.Type.OTHER);
                mc.setScreen(new EditServerScreen(null, yes -> {
                    done(mc, !yes || Lists.add(d));
                }, d));
            });
        }
        return true;
    }

    /** Never at the click: the game's own question comes first, with the name of the one in the centre. */
    private boolean minus(final Menu m) {
        final Hung h = m.centred();
        if (h == null || !m.wheel.settled()) return false;
        final Minecraft mc = Minecraft.getInstance();
        switch (h) {
            case Hung.World w -> {
                if (chosen(w) || taken(w)) {
                    why = Menu.red(Component.translatable("wicket.doorway.in_use"));
                    whyUntil = Util.getMillis() + WHY;
                    return false;
                }
                ask("selectWorld", w.name(), () -> delete(mc, w));
            }
            case Hung.Server s -> ask("selectServer", s.name(), () -> {
                if (chosen(s)) beyond.cancel();
                done(mc, Lists.remove(s));
            });
        }
        return true;
    }

    /** Back to the wheel, or to a word about why the list of servers is as it was. */
    private static void done(final Minecraft mc, final boolean could) {
        mc.setScreen(could ? null : new AlertScreen(() -> mc.setScreen(null), Component.translatable("wicket.doorway.unread"), Component.translatable("wicket.doorway.unread.why")));
    }

    private static void ask(final String list, final Component name, final Runnable yes) {
        final Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new ConfirmScreen(ok -> {
            if (ok) yes.run();
            else mc.setScreen(null);
        }, Component.translatable(list + ".deleteQuestion"), Component.translatable(list + ".deleteWarning", name), Component.translatable(list + ".deleteButton"), CommonComponents.GUI_CANCEL));
    }

    /** By this game, for a world beside the castle that is still closing, or by another. */
    private static boolean taken(final Hung.World w) {
        try {
            return DirectoryLock.isLocked(Minecraft.getInstance().getLevelSource().getLevelPath(w.of.getLevelId()));
            // the second: without the door's hooks, while the list is being read
        } catch (final IOException | OverlappingFileLockException e) {
            LOG.warn("Wicket: whether the world {} is in use can't be seen: {}", w.of.getLevelId(), e.toString());
            return true;
        }
    }

    /** As the game's own list does it. */
    private static void delete(final Minecraft mc, final Hung.World w) {
        final String folder = w.of.getLevelId();
        try (var access = mc.getLevelSource().createAccess(folder)) {
            access.deleteLevel();
            LOG.info("Wicket: the player deleted the world {}", folder);
            mc.setScreen(null);
        } catch (final IOException | RuntimeException e) {
            LOG.error("Wicket: the world {} can't be deleted", folder, e);
            mc.setScreen(new AlertScreen(() -> mc.setScreen(null), Component.translatable("selectWorld.delete_failure"), Component.literal(folder)));
        }
    }

    /** The game's own warning about playing with strangers comes first, until the player has switched it off. */
    private static void warned(final Runnable then) {
        final Minecraft mc = Minecraft.getInstance();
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

    // ---------------------------------------------------------------- what is said

    @Override
    public boolean chosen(final Hung h) {
        return state.stage() != Beyond.Stage.FAILED && h.is(state.choice());
    }

    private static Component barred(final Hung h) {
        return h instanceof Hung.Server && alone() ? Component.translatable("title.multiplayer.disabled") : h.barred();
    }

    @Override
    public boolean dull(final Hung h) {
        return barred(h) != null;
    }

    @Override
    public Gilt gilt() {
        return gilt;
    }

    @Override
    public double lit(final Hung h) {
        return lit != null && h.is(lit) ? gilt.there() : 0;
    }

    @Override
    public List<Component> words(final Hung h) {
        // what the list says of a world that this game holds open is that somebody holds it
        if (chosen(h)) return List.of(Menu.gold(state.line()));
        final Component barred = barred(h);
        if (barred == null) return h.words();
        final List<Component> l = new ArrayList<>(h.words());
        l.add(Menu.red(barred));
        return l;
    }

    @Override
    public Component label(final Menu m, final Stand.Kind k) {
        if (k == Stand.Kind.LAST) return Component.translatable("wicket.doorway.last");
        if (k == Stand.Kind.MINUS && why != null && Util.getMillis() < whyUntil) return why;
        if (k == Stand.Kind.PLUS && m == servers && alone()) return Menu.red(Component.translatable("title.multiplayer.disabled"));
        return Component.translatable(k == Stand.Kind.PLUS ? m == worlds ? "selectWorld.create" : "selectServer.add" : m == worlds ? "selectWorld.delete" : "selectServer.delete");
    }

    void draw(final Ink ink, final Vec3 eye) {
        if (!here) return;
        overTheDoor(ink, eye);
        // the farther one first, since one sees through both
        final boolean left = worlds.stand.middle().distanceToSqr(eye) > servers.stand.middle().distanceToSqr(eye);
        if (left) worlds(ink);
        servers.draw(ink);
        if (!left) worlds(ink);
    }

    private void worlds(final Ink ink) {
        worlds.draw(ink);
        fresh.draw(ink);
    }

    private void overTheDoor(final Ink ink, final Vec3 eye) {
        final Component no = beyond.noWay();
        final Component name, line;
        // how much of the bar is seen: it goes while the door opens
        double bar = 0;
        switch (state.stage()) {
            case LOADING -> {
                name = name(state.choice());
                line = Component.translatable("wicket.doorway.progress", state.line(), (int) Math.floor(100 * door.level()));
                bar = 1;
            }
            case READY -> {
                name = name(state.choice());
                line = out ? state.line() : !door.isLeft() && !door.passable() ? Component.translatable("wicket.doorway.opens")
                        : Menu.gold(Component.translatable(beyond.view() == null ? "wicket.doorway.ready.joining" : "wicket.doorway.ready"));
                if (!door.isLeft()) bar = 1 - door.open();
            }
            case FAILED -> {
                name = name(state.choice());
                line = Menu.red(state.line());
                bar = door.glow();
            }
            default -> {
                name = Component.empty();
                final boolean turning = both.stream().anyMatch(m -> m.bloom.isOpen() && m.centred() != null);
                final Component making = fresh.speaks() ? fresh.line() : null;
                line = no != null ? no : making != null ? making : Component.translatable(fresh.isOpen() ? "wicket.new.hint" : turning ? "wicket.doorway.choose.centre" : "wicket.doorway.choose");
            }
        }
        final Doorway d = Doorway.CASTLE;
        final List<FormattedCharSequence> under = ink.font.split(line, OVER_DOOR_WIDE);
        final double low = ink.high(under.size(), Feel.OVER_DOOR_WORDS) + Feel.OVER_DOOR_FREE, top = low + Feel.BAR_HIGH;
        // the name has its place over the bar also when there is none, or it would hop
        final boolean named = state.stage() != Beyond.Stage.NOTHING;
        final double over = top + Feel.OVER_DOOR_FREE + ink.high(1, Feel.OVER_DOOR_NAME), high = named ? over : low;
        final double up = Lintel.up(d, d.place(eye).ahead(), Minecraft.getInstance().options.fov().get() / 2.0, high), there = bar;
        final List<FormattedCharSequence> called = ink.cut(name, (int) (OVER_DOOR_WIDE * Feel.OVER_DOOR_WORDS / Feel.OVER_DOOR_NAME), 1);
        final double side = Feel.SHADE_OUT + Math.max(Feel.BAR, Math.max(ink.wide(called, Feel.OVER_DOOR_NAME), ink.wide(under, Feel.OVER_DOOR_WORDS)) / 2);
        ink.sheet(d.point(0, d.high() + up, -Feel.BEFORE_DOOR), d.yaw(), () -> {
            // there is gold behind them only once something is chosen
            if (named) ink.plate(-side, -over - Feel.SHADE_OUT, side, Feel.SHADE_OUT, -0.004, Ink.faint(EMPTY, Feel.SHADE * Lintel.shade(up)));
            if (named) ink.words(called, 0, -over, 0, Feel.OVER_DOOR_NAME, WHITE, 0);
            if (there > 0) bar(ink, -top, -low, there);
            ink.words(under, 0, Feel.OVER_DOOR_FREE - low, 0, Feel.OVER_DOOR_WORDS, PALE, 0);
        });
    }

    /** Slim and gold, as full as the whirl in the door is strong. */
    private void bar(final Ink ink, final double top, final double foot, final double there) {
        final double l = -Feel.BAR + Feel.BAR_EDGE, r = Feel.BAR - Feel.BAR_EDGE, t = top + Feel.BAR_EDGE, f = foot - Feel.BAR_EDGE, full = l + (r - l) * door.level(), half = (t + f) / 2;
        ink.plate(-Feel.BAR, top, Feel.BAR, foot, 0, Ink.faint(EDGE, there));
        ink.plate(l, t, r, f, 0.002, Ink.faint(EMPTY, there));
        if (full <= l) return;
        ink.plate(l, t, full, half, 0.004, Ink.faint(BRIGHT, there));
        ink.plate(l, half, full, f, 0.004, Ink.faint(DEEP, there));
    }

    private Component name(final Beyond.Choice c) {
        for (final List<Hung> l : List.of(lists.worlds(), lists.servers())) for (final Hung h : l) if (h.is(c)) return h.name();
        return switch (c) {
            case Beyond.Save s -> Component.literal(s.folder());
            case Beyond.Server s -> Component.literal(s.data().name);
            case null -> Component.empty();
        };
    }

    /** For a trial: both menus and what is looked at. */
    @Override
    public String toString() {
        return "worlds: " + worlds + "; servers: " + servers + "; looks at " + (target == null ? "nothing" : (target.menu() == worlds ? "worlds " : "servers ") + target.spot()) + "; new world: " + fresh + "; in the hand: " + Objects.toString(grabbed == null ? null : grabbed.name.getString());
    }
}
