package dev.acemagex.wicket.client.door;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.door.Hooks;
import dev.acemagex.wicket.door.Slots;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.ForkJoinWorkerThread;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/**
 * Two sessions in one game: the castle the player stands in, and beside it the world they chose. The game keeps every value of
 * "the" session in one field each, so the two take turns in those fields: for every message, task, tick and picture the values
 * of the session it belongs to are put in, and afterwards back.
 *
 * <p>The castle is the guest. It gets a newly made renderer, light and chat, the world the game's own: once the player has gone
 * through and the castle is closed, the game holds what it held at its start, and whatever other mods keep of it still counts.
 *
 * <p>With no castle, or no world beside it, every question here is answered by one look at {@link #back}.
 */
public final class Sessions {

    static final Logger LOG = LogUtils.getLogger();

    /** The one the player is in, and the one beside it. {@code back} is null unless two are open. */
    static volatile Session front;
    static volatile Session back;
    /** The world the player steps into, while what has waited for them there is let go. */
    static volatile Session arriving;
    /**
     * The one that other mods know: always one, told of by its greeting and its farewell. A world stays it for as long as it is open,
     * also while its player has walked back into the castle, since a world's server tells its mods' things only once for each line.
     */
    static volatile Session known;
    /** The one whose values lie in the game's fields now. Written by the game's own thread only. */
    private static volatile Session current;
    /** The one that is being closed from outside it: its world and its player never lie in the fields, {@link #current} or not. */
    private static volatile Session ending;
    /** The world's session before a world is chosen: it only keeps the game's own objects. */
    private static Session waiting;
    /** The castle's things lie in the fields already, but the way in hasn't begun: the player is still leaving a world. */
    private static boolean entering;
    /** The way into the castle is being begun: what the game ends first is not the land behind the door. */
    static boolean goesIn;
    /** Held while the two change places: a thread that asks in between would get the other session's connection. */
    private static final Object GATE = new Object();
    /** Which session a network thread is reading for. */
    private static final ThreadLocal<Session> READING = new ThreadLocal<>();

    private static Minecraft mc;
    private static Slots slots;
    private static int level;
    private static int screen;
    private static int player;
    private static int server;
    private static int local;
    private static int particles;
    private static int renderer;
    private static int light;
    private static int chat;
    private static int tab;
    private static int boss;

    private Sessions() {
    }

    // ---------------------------------------------------------------- what is swapped

    private static void collect() throws ReflectiveOperationException {
        if (slots != null) return;
        mc = Minecraft.getInstance();
        final Slots s = new Slots();
        final Class<?> m = Minecraft.class;
        level = s.field(mc, m, "level", null);
        renderer = s.field(mc, m, "levelRenderer", null);
        player = s.field(mc, m, "player", null);
        server = s.field(mc, m, "singleplayerServer", null);
        local = s.field(mc, m, "isLocalServer", false);
        screen = s.field(mc, m, "screen", null);
        for (final String n : List.of("gameMode", "pendingConnection", "cameraEntity", "crosshairPickEntity", "hitResult")) s.field(mc, m, n, null);
        particles = s.field(mc.particleEngine, ParticleEngine.class, "level", null);
        s.field(mc.getBlockEntityRenderDispatcher(), BlockEntityRenderDispatcher.class, "level", null);
        s.field(mc.getEntityRenderDispatcher(), EntityRenderDispatcher.class, "level", null);
        s.field(mc.options, Options.class, "serverRenderDistance", 0);
        light = s.field(mc.gameRenderer, GameRenderer.class, "lightTexture", null);
        // the slow change of the fog's colour between biomes
        for (final String n : List.of("fogRed", "fogGreen", "fogBlue")) s.field(null, FogRenderer.class, n, 0F);
        s.field(null, FogRenderer.class, "targetBiomeFog", -1);
        s.field(null, FogRenderer.class, "previousBiomeFog", -1);
        s.field(null, FogRenderer.class, "biomeChangedTime", -1L);
        // what a server writes on the screen
        final Class<?> g = Gui.class;
        chat = s.field(mc.gui, g, "chat", null);
        tab = s.field(mc.gui, g, "tabList", null);
        boss = s.field(mc.gui, g, "bossOverlay", null);
        for (final String n : List.of("overlayMessageString", "title", "subtitle")) s.field(mc.gui, g, n, null);
        for (final String n : List.of("overlayMessageTime", "titleTime", "toolHighlightTimer", "lastHealth", "displayHealth")) s.field(mc.gui, g, n, 0);
        for (final String n : List.of("lastHealthTime", "healthBlinkTime")) s.field(mc.gui, g, n, 0L);
        s.field(mc.gui, g, "lastToolHighlight", ItemStack.EMPTY);
        OtherMods.collect(s);
        slots = s;
    }

    private static int[] own() {
        return new int[] {renderer, light, chat, tab, boss};
    }

    // ---------------------------------------------------------------- the castle comes and goes

    /**
     * The way into the castle has begun, and nothing of the last session is left. From here on the game's fields hold the
     * castle's values, and its own objects wait for the world. False: no door in this run, and the castle is as it always was.
     */
    public static boolean enter() {
        if (entering) {
            entering = false;
            return true;
        }
        if (!Hooks.hold() || front != null) return false;
        try {
            collect();
            final Object[] guests = guests();
            final Session castle = new Session(Session.CASTLE, slots.fresh()), world = new Session("world", slots.fresh());
            final int[] own = own();
            for (int i = 0; i < own.length; i++) {
                world.kept.put(own[i], slots.live(own[i]));
                slots.put(own[i], guests[i]);
            }
            waiting = world;
            current = castle;
            front = castle;
            known = castle;
            return true;
        } catch (final ReflectiveOperationException | RuntimeException e) {
            LOG.error("Wicket: the game can't hold two sessions, so there is no door", e);
            return false;
        }
    }

    private static Object[] guests() {
        final LevelRenderer r = new LevelRenderer(mc, mc.getEntityRenderDispatcher(), mc.getBlockEntityRenderDispatcher(), mc.renderBuffers());
        r.onResourceManagerReload(mc.getResourceManager());
        return new Object[] {r, new LightTexture(mc.gameRenderer, mc), new ChatComponent(mc), new PlayerTabOverlay(mc, mc.gui), new BossHealthOverlay(mc)};
    }

    /** What the game's fields hold of the session it is in. */
    static Slots.Kept look() throws ReflectiveOperationException {
        collect();
        return slots.look();
    }

    /**
     * The same as {@link #enter} while a world is being left, just before the game lets go of its land: that one becomes the session
     * beside the castle, and what the game lets go of are the castle's empty things.
     *
     * @param last what the fields held before the game began to empty them
     */
    static boolean enterFrom(final Slots.Kept last) {
        if (!Hooks.hold() || front != null) return false;
        try {
            final Object[] guests = guests();
            final Session castle = new Session(Session.CASTLE, slots.fresh()), world = new Session("world", slots.fresh()), leaves = new Session("world", slots.fresh());
            leaves.left = true;
            // the game is in the middle of leaving, with a page of its own on the screen
            final Object page = slots.live(screen);
            slots.change(leaves.kept, castle.kept);
            slots.remember(leaves.kept, last);
            leaves.kept.put(screen, null);
            leaves.kept.put(server, null);
            leaves.kept.put(local, false);
            slots.put(screen, page);
            final int[] own = own();
            for (int i = 0; i < own.length; i++) {
                world.kept.put(own[i], leaves.kept.get(own[i]));
                slots.put(own[i], guests[i]);
            }
            waiting = world;
            current = castle;
            front = castle;
            known = castle;
            back = leaves;
            entering = true;
            return true;
        } catch (final RuntimeException e) {
            LOG.error("Wicket: the land of the world could not be kept, so it goes as it always did", e);
            return false;
        }
    }

    /**
     * The same while nothing of the world has ended: it becomes the session beside the castle with its server and its line, and stays the
     * one that mods know. Null: nothing has changed.
     */
    static Session stepOut(final Connection line, final IntegratedServer s) {
        if (!Hooks.hold() || front != null) return null;
        try {
            collect();
            final Object[] guests = guests();
            final Session castle = new Session(Session.CASTLE, slots.fresh()), waits = new Session("world", slots.fresh()), world = new Session("world", slots.fresh());
            world.connection = line;
            world.server = s;
            world.greeted = true;
            world.vigil.isPlayed();
            // from here on its server finds it as the session beside, while its values still lie in the fields: it asks at any moment
            current = world;
            front = castle;
            known = world;
            back = world;
            finish(line);
            change(castle);
            final int[] own = own();
            for (int i = 0; i < own.length; i++) {
                waits.kept.put(own[i], world.kept.get(own[i]));
                slots.put(own[i], guests[i]);
            }
            waiting = waits;
            entering = true;
            return world;
        } catch (final ReflectiveOperationException | RuntimeException e) {
            LOG.error("Wicket: the world could not be put aside while it is open, so it is left as it always was", e);
            // the game goes on with one session, and that is the world
            if (back != null && current == front) change(back);
            back = null;
            entering = false;
            over();
            return null;
        }
    }

    /**
     * With one session open nobody notes whose a task on the game's list is, so what the line has put there until now has no name and
     * would run in the castle. It runs here, while the world's values still lie in the fields. What comes from now on has one.
     */
    private static void finish(final Connection line) {
        // whatever its thread is in the middle of is on the list after this
        line.channel().eventLoop().submit(() -> {
        }).awaitUninterruptibly(1000);
        int n = mc.getPendingTasksCount();
        while (n-- > 0 && mc.pollTask()) {
        }
    }

    /** The page that lay over a session when it was put aside is not to be there when somebody comes back to it. */
    static void forgetItsPage(final Session s) {
        s.kept.put(screen, null);
    }

    /** What the castle's server says now would count for the whole game, and a world of one's own is open in it. */
    public static boolean sparesTheWorld() {
        final Session f = front, b = back;
        if (b == null) return false;
        final Session s = of();
        if (s == null || !s.isCastle()) return false;
        final Session world = s == b ? f : b;
        return world != null && !world.left && world.server != null;
    }

    /**
     * The castle's things lie in the fields, but the player isn't to be in it after all: another way was taken, or they turned back
     * while the game was still connecting. Its land, if any, is let go before.
     */
    static void neverEntered() {
        if (!entering && (front == null || !front.isCastle() || slots.live(level) != null)) return;
        entering = false;
        if (back == null) leave();
    }

    /** The player has left the castle, and no world is open beside it: the game gets its own objects back. */
    private static void leave() {
        disposeGuests();
        for (final int i : own()) slots.put(i, waiting.kept.get(i));
        front.closed = true;
        over();
    }

    private static void over() {
        front = null;
        current = null;
        waiting = null;
        known = null;
    }

    /** Frees what {@link #enter} made. The castle's values lie in the fields. */
    static void disposeGuests() {
        final LevelRenderer r = (LevelRenderer) slots.live(renderer);
        r.setLevel(null);
        r.close();
        final LightTexture l = (LightTexture) slots.live(light);
        try {
            final Field f = LightTexture.class.getDeclaredField("lightTextureLocation");
            f.setAccessible(true);
            // closed alone it would stay on the game's list of pictures, one more with each visit
            mc.getTextureManager().release((ResourceLocation) f.get(l));
        } catch (final ReflectiveOperationException e) {
            l.close();
        }
    }

    /** Resource packs were loaded anew. The game tells its own renderer; the castle's has nobody else to tell it. */
    static void reloaded(final ResourceManager m) {
        final Session castle = castle();
        if (castle != null && waiting != null) ((LevelRenderer) has(castle, renderer)).onResourceManagerReload(m);
    }

    // ---------------------------------------------------------------- the world beside it

    static Session openBack() {
        if (back != null || waiting == null) throw new IllegalStateException("no room for another session");
        final Session s = new Session("world", slots.fresh());
        for (final int i : own()) s.kept.put(i, waiting.kept.get(i));
        back = s;
        return s;
    }

    /** The world was closed and the castle goes on: the game's own objects wait again. */
    static void dropBack() {
        final Session s = back;
        if (s == null || current == s) throw new IllegalStateException("the session is in use");
        s.closed = true;
        back = null;
    }

    /** The player has gone through the door: the two change places for good, and from here on the castle is the one beside. */
    static void cross() {
        final Session world = back, castle = front;
        if (world == null || current != castle || !castle.isCastle()) throw new IllegalStateException("nobody stands in the castle beside a world");
        change(world);
        front = world;
        back = castle;
    }

    /** The player has walked back through the castle's door: the same the other way round, and the world is the one beside again. */
    static void crossBack() {
        final Session castle = back, world = front;
        if (castle == null || current != world || !castle.isCastle()) throw new IllegalStateException("no castle stands behind the world");
        change(castle);
        front = castle;
        back = world;
    }

    /** The castle, in front or behind; null without one. */
    static Session castle() {
        final Session f = front, b = back;
        return f != null && f.isCastle() ? f : b != null && b.isCastle() ? b : null;
    }

    /** The castle was closed behind the player: there is one session again, with the game's own objects in it. */
    static void dropCastle() {
        final Session s = back;
        if (s == null || current == s || !s.isCastle()) throw new IllegalStateException("the castle is in use");
        s.closed = true;
        back = null;
        over();
    }

    /** The world beside the castle and the player who waits in it; null until both are there. */
    static Beyond.View view() {
        final Session s = back;
        if (s == null || s.isCastle()) return null;
        final ClientLevel l = level(s);
        final LocalPlayer p = player(s);
        return l == null || p == null ? null : s.left || Leaving.isOn() ? new Beyond.View(l, p, true, Leaving.at()) : new Beyond.View(l, p);
    }

    /** The castle behind the world that the player is in, and who waits in it. */
    static Beyond.View castlesView() {
        final Session s = back;
        if (s == null || !s.isCastle()) return null;
        final ClientLevel l = level(s);
        final LocalPlayer p = player(s);
        return l == null || p == null ? null : new Beyond.View(l, p);
    }

    static void useServer(final IntegratedServer s) {
        slots.put(server, s);
        slots.put(local, true);
    }

    // ---------------------------------------------------------------- taking turns

    private static void change(final Session to) {
        synchronized (GATE) {
            if (ending != null && (current == ending || to == ending)) slots.change(current.kept, to.kept, level, player);
            else slots.change(current.kept, to.kept);
            current = to;
        }
    }

    /**
     * Closes something of a session: what the game keeps of it lies in the fields meanwhile, as in {@link #in}, but for its world and its
     * player. Threads of other mods read those two whenever they like, and take what they find for the player's own. EMI wrote hundreds of
     * recipes with the castle's enchantments so, which the world's list has no number for. Whoever closes asks {@link #level} and
     * {@link #player}.
     */
    static void closing(final Session s, final Runnable r) {
        // it ends from within, in the middle of a message of its own: then all of it lies there already
        if (back == null || current == s || ending != null) {
            in(s, r);
            return;
        }
        synchronized (GATE) {
            ending = s;
        }
        try {
            in(s, r);
        } finally {
            synchronized (GATE) {
                ending = null;
            }
        }
    }

    /** What a session has in one of the places, wherever that is now. */
    private static Object has(final Session s, final int slot) {
        final Session e = ending;
        final boolean live = e != null && (slot == level || slot == player) ? s != e : s == current;
        return live ? slots.live(slot) : s.kept.get(slot);
    }

    /** The world of a session. */
    static ClientLevel level(final Session s) {
        return (ClientLevel) has(s, level);
    }

    /** The player of a session. */
    static LocalPlayer player(final Session s) {
        return (LocalPlayer) has(s, player);
    }

    static void in(final Session s, final Runnable r) {
        if (back == null) {
            r.run();
            return;
        }
        if (!mc.isSameThread()) {
            final Session old = READING.get();
            READING.set(s);
            try {
                r.run();
            } finally {
                READING.set(old);
            }
            return;
        }
        final Session was = current;
        if (was == s) {
            r.run();
            return;
        }
        change(s);
        try {
            r.run();
        } finally {
            // the step through the door changes places for good, and nothing else may
            if (current == s) change(was);
        }
    }

    /** The session the asking thread works for; null when only one is open. */
    static Session of() {
        final Session b = back, f = front;
        if (b == null) return null;
        if (mc.isSameThread()) return current;
        final Session r = READING.get();
        if (r != null) return r;
        return b.server != null && Thread.currentThread() == b.server.getRunningThread() ? b : f;
    }

    static void reading(final Session s) {
        READING.set(s);
    }

    /** The game works for the session the player isn't in: it makes no sound, and nothing it shows is theirs. */
    public static boolean inBack() {
        final Session b = back;
        return b != null && of() == b;
    }

    /**
     * A task put on the game's list runs in the session that put it there, or not at all once that one is closed. What was read from its line
     * goes as soon as that is cut, so that its world needn't come into the fields again. A task of the world's server stays until the end: that
     * thread may be waiting for it, and would never save.
     */
    public static Runnable tag(final Runnable r) {
        final Session s = of();
        if (s == null) return r;
        final boolean read = READING.get() == s && (s.server == null || Thread.currentThread() != s.server.getRunningThread());
        return () -> {
            if (s.closed || read && s.cut) return;
            in(s, r);
        };
    }

    // ---------------------------------------------------------------- the world while nobody is in it

    /** The server of a world whose player still stands in the castle. */
    public static boolean isBeside(final MinecraftServer s) {
        final Session b = back;
        return b != null && b.server == s;
    }

    /** While the player is in the castle: a server that is no world of theirs. A mod made it to draw a world before it exists. */
    public static boolean standsIn(final MinecraftServer s) {
        return front != null && !(s instanceof IntegratedServer);
    }

    // ---------------------------------------------------------------- for threads that aren't the game's own

    private static Object seen(final int slot) {
        synchronized (GATE) {
            final Session s = of();
            return s == null ? slots.live(slot) : has(s, slot);
        }
    }

    /**
     * The castle's land lies in the game's field for each picture of the hall, and a thread of another mod may take it for the player's.
     * What such a one asks it, the world that mods know answers: EMI makes its book of recipes so, and would make it of the castle's.
     *
     * @return the land that answers instead; null if this one does
     */
    public static ClientLevel answersFor(final ClientLevel asked) {
        final Session b = back;
        if (b == null || mc.isSameThread() || READING.get() != null) return null;
        synchronized (GATE) {
            final Session k = known, castle = castle();
            return k == null || castle == null || k.isCastle() || level(castle) != asked ? null : level(k);
        }
    }

    /**
     * Whether the land itself is hidden from whoever asks: from the same threads, since the names of the one and the land of the other
     * would be a land that doesn't exist. JourneyMap painted squares of the castle into the map of the player's world. The game's own workers
     * build the hall's picture, and need what they ask for.
     */
    public static boolean hidesTheLand(final ClientLevel asked) {
        return answersFor(asked) != null && !(Thread.currentThread() instanceof ForkJoinWorkerThread);
    }

    public static boolean askedFromElsewhere() {
        return back != null && !mc.isSameThread();
    }

    public static IntegratedServer seenServer() {
        return (IntegratedServer) seen(server);
    }

    public static boolean seenLocal() {
        return (Boolean) seen(local);
    }

    public static ClientPacketListener seenConnection() {
        final LocalPlayer p = (LocalPlayer) seen(player);
        return p == null ? null : p.connection;
    }

    // ---------------------------------------------------------------- pieces of the game that would touch the session in front

    /** {@code Minecraft.setLevel} shows a screen, runs a whole frame and cleans up after "the" old world: none of it is right for the one beside. */
    public static boolean setLevel(final ClientLevel l) {
        if (back == null || !mc.isSameThread() || !inBack()) return false;
        slots.put(level, l);
        mc.levelRenderer.setLevel(l);
        mc.getBlockEntityRenderDispatcher().setLevel(l);
        // its own setter would throw away the castle's
        slots.put(particles, l);
        return true;
    }

    public static boolean setScreen(final Screen s) {
        if (back == null || !mc.isSameThread() || !inBack()) return false;
        mc.screen = s;
        return true;
    }

    /** The session in the fields is to end. True: it is the world's, which ends in its own way. */
    public static boolean ends() {
        if (front == null || !mc.isSameThread()) return false;
        if (entering) {
            // the way into the castle begins with this, and there is nothing in it yet. Any other way leads past it
            if (!goesIn) {
                Leaving.giveUp();
                return false;
            }
            // mods still know the world that stands behind the door. This would tell them of its end
            return known != null && !known.isCastle();
        }
        if (inBack()) {
            Beside.lost("its server sent the player away", null);
            return true;
        }
        // the castle goes, or the whole game: the world beside it is saved first, as it would be after playing
        Beside.closeNow();
        return false;
    }

    /** It has ended. */
    public static void ended() {
        if (back == null) {
            Watch.end();
            Stands.forget();
        }
        if (front != null && back == null && !entering) leave();
    }
}
