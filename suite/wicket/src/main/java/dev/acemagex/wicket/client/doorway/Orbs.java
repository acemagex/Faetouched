package dev.acemagex.wicket.client.doorway;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Gilt;
import dev.acemagex.wicket.doorway.Opening;
import dev.acemagex.wicket.doorway.Stand;
import java.io.IOException;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import org.slf4j.Logger;

/**
 * The two orbs beside the door and what a hand does with them: a right click opens one into its wheel, held on the wheel it
 * grabs it, a left click turns to a world or loads the one in the centre, and a punch beside it all closes it again. And the
 * words over the door.
 */
final class Orbs implements Menu.Say {

    private static final Logger LOG = LogUtils.getLogger();
    /** Farther than anybody can stand from it in the room. */
    private static final double REACH = 16;
    /** So many milliseconds minus says why it did nothing. */
    private static final long WHY = 3000;
    private static final int WHITE = 0xFFFFFFFF, PALE = 0xFFB8BCC8;
    /** The size of one point of the letters over the door, in metres, and how wide those are at most. */
    private static final double OVER_DOOR = 0.024, UNDER_THAT = 0.014;
    private static final int OVER_DOOR_WIDE = 230;
    /** With this the game turns nobody: its own reckoning adds 0.2 to 0.6 of it, and takes the third power. */
    private static final double NO_TURN = -(double) 0.2F / 0.6F;

    private record Target(Menu menu, Stand.Spot spot) {
    }

    private final Beyond beyond;
    private final Lists lists = new Lists();
    private final Menu worlds = new Menu(Stand.LEFT, Component.translatable("menu.singleplayer"), Component.translatable("wicket.doorway.no_worlds"), this);
    private final Menu servers = new Menu(Stand.RIGHT, Component.translatable("menu.multiplayer"), Component.translatable("wicket.doorway.no_servers"), this);
    private final List<Menu> both = List.of(worlds, servers);
    private Beyond.State state = Beyond.State.NOTHING;
    /** The outline of the one the door leads to, and which one that is, or was while its light goes out. */
    private final Gilt gilt = new Gilt();
    private Beyond.Choice lit;
    private Target target;
    /** The wheel in the hand, how far away it was taken, and where the mouse was then and since. */
    private Menu grabbed;
    private double far, mouse;
    private String told = "";
    private boolean here, screen, held, used, before;
    private Component why;
    private long whyUntil;

    Orbs(final Beyond beyond) {
        this.beyond = beyond;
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
        if (state.choice() != null) lit = state.choice();
        here = true;
        screen = mc.screen != null;
        lists.tick();
        worlds.things(lists.worlds());
        servers.things(lists.servers());
        held = mc.options.keyAttack.isDown() || mc.options.keyUse.isDown();
        if (servers.bloom.isOpen() && !alone()) lists.ask();
        tell(mc);
    }

    /** Before each picture, so that all of it moves as smoothly as the pictures come. */
    void frame(final float part, final Opening light, final double seconds) {
        if (!here) return;
        gilt.step(light, seconds);
        final Minecraft mc = Minecraft.getInstance();
        final boolean hands = mc.screen == null;
        final Vec3 eye = mc.player.getEyePosition(part), look = mc.player.getViewVector(part);
        target = hands ? target(eye, look) : null;
        before = both.stream().anyMatch(m -> m.before(eye, look));
        final boolean use = hands && mc.options.keyUse.isDown();
        if (use && !used && target != null && (target.spot().kind() == Stand.Kind.THUMBNAIL || target.spot().kind() == Stand.Kind.WHEEL)) {
            grabbed = target.menu();
            far = target.spot().far();
            mouse = mc.mouseHandler.ypos();
            grabbed.wheel.grab();
        }
        used = use;
        if (grabbed != null) {
            if (use && grabbed.wheel.held()) {
                final double y = mc.mouseHandler.ypos(), hand = mc.options.sensitivity().get() * 0.6 + 0.2;
                // as far as the look would have gone, whatever the player's speed of the mouse; what is pulled down brings the earlier ones
                grabbed.wheel.pull(-Stand.pulled((y - mouse) * hand * hand * hand * 8 * 0.15, far));
                mouse = y;
            } else {
                grabbed.wheel.letGo();
                grabbed = null;
            }
        }
        int came = 0;
        for (final Menu m : both) {
            m.readFrom(eye, mc.options.fov().get() / 2.0, seconds);
            final int n = m.step(target != null && target.menu() == m ? target.spot().kind() : null, seconds);
            // one that was flicked and closed turns on unseen, and nobody shall hear it
            if (m.bloom.isOpen()) came += n;
        }
        if (came > 0) click();
    }

    /** While the wheel is in the hand the mouse moves it alone. */
    void turn(final CalculatePlayerTurnEvent e) {
        if (grabbed == null) return;
        e.setMouseSensitivity(NO_TURN);
        e.setCinematicCameraEnabled(false);
    }

    /** The game's frame round a block says that a click would go to it. Behind an orb or a wheel none does. */
    void outline(final RenderHighlightEvent.Block e) {
        if (here && before) e.setCanceled(true);
    }

    void forget() {
        if (!here) return;
        here = false;
        before = false;
        target = null;
        grabbed = null;
        lit = null;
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
        final String now = l.isEmpty() ? "" : l.getFirst().getString();
        if (now.equals(told)) return;
        told = now;
        if (!l.isEmpty()) mc.getNarrator().sayNow(CommonComponents.joinForNarration(l.toArray(Component[]::new)));
    }

    // ---------------------------------------------------------------- what the player does

    void click(final InputEvent.InteractionKeyMappingTriggered e) {
        if (!here || !beyond.inCastle() || !(e.isAttack() || e.isUseItem())) return;
        final Target t = target;
        if (t == null || t.spot().kind() == Stand.Kind.ORB && e.isAttack()) {
            // a punch beside the menu, and the game goes on with it as with any other
            if (e.isAttack() && !held) both.forEach(Menu::punchedBeside);
            return;
        }
        e.setCanceled(true);
        e.setSwingHand(false);
        // the game asks again and again while a button is down
        if (held) return;
        held = true;
        final Menu m = t.menu();
        final boolean done = switch (t.spot().kind()) {
            case ORB -> {
                other(m).close();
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
        if (h instanceof Hung.Server) warned(() -> beyond.choose(h.choice()));
        else beyond.choose(h.choice());
        return true;
    }

    private boolean plus(final Menu m) {
        final Minecraft mc = Minecraft.getInstance();
        if (m == worlds) CreateWorldScreen.openFresh(mc, null);
        else if (alone()) return false;
        else {
            warned(() -> {
                final ServerData d = new ServerData(I18n.get("selectServer.defaultName"), "", ServerData.Type.OTHER);
                mc.setScreen(new EditServerScreen(null, yes -> {
                    if (yes) Lists.add(d);
                    mc.setScreen(null);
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
                Lists.remove(s);
                mc.setScreen(null);
            });
        }
        return true;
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
        } catch (final IOException e) {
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
        overTheDoor(ink);
        // the farther one first, since one sees through both
        final boolean left = worlds.stand.middle().distanceToSqr(eye) > servers.stand.middle().distanceToSqr(eye);
        (left ? worlds : servers).draw(ink);
        (left ? servers : worlds).draw(ink);
    }

    private void overTheDoor(final Ink ink) {
        final Component no = beyond.noWay();
        final Component name, line;
        switch (state.stage()) {
            case LOADING -> {
                name = name(state.choice());
                line = state.line();
            }
            case READY -> {
                name = name(state.choice());
                line = Menu.gold(Component.translatable(beyond.view() == null ? "wicket.doorway.ready.joining" : "wicket.doorway.ready"));
            }
            case FAILED -> {
                name = name(state.choice());
                line = Menu.red(state.line());
            }
            default -> {
                name = Component.empty();
                final boolean turning = both.stream().anyMatch(m -> m.bloom.isOpen() && m.centred() != null);
                line = no != null ? no : Component.translatable(turning ? "wicket.doorway.choose.centre" : "wicket.doorway.choose");
            }
        }
        final Doorway d = Doorway.CASTLE;
        ink.sheet(d.point(0, d.high() + 0.62, -0.52), d.yaw(), () -> {
            ink.words(ink.cut(name, (int) (OVER_DOOR_WIDE * UNDER_THAT / OVER_DOOR), 1), 0, -0.24, 0, OVER_DOOR, WHITE, 0);
            ink.words(ink.font.split(line, OVER_DOOR_WIDE), 0, 0.02, 0, UNDER_THAT, PALE, 0);
        });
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
        return "worlds: " + worlds + "; servers: " + servers + "; looks at " + (target == null ? "nothing" : (target.menu() == worlds ? "worlds " : "servers ") + target.spot()) + "; in the hand: " + Objects.toString(grabbed == null ? null : grabbed.name.getString());
    }
}
