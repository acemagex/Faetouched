package lobbydoor;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Two sessions in one client. The game keeps every value of "the" session in one field each, so the two take turns in those
 * fields: for every packet, task, tick and picture the values of the session it belongs to are put in, and afterwards back.
 *
 * The lobby is the guest. It gets the newly made renderer, light and chat, the save the game's own: once the player has crossed
 * and the lobby is closed, the game holds what it held at its start, and whatever is registered on those objects still counts.
 */
public final class Sessions {
    static final Logger LOG = LoggerFactory.getLogger("LOBBYDOOR");
    static Minecraft mc;
    /** The one the player is in, and the one beside it; back is null unless two are open. */
    static volatile Session front, back;
    /** The one whose values lie in the game's fields now. Written by the client thread only. */
    private static volatile Session current;
    /** Held while the two change places: a thread that asks in between would get the other session's connection. */
    private static final Object GATE = new Object();
    /** Which session a network thread is reading for. */
    private static final ThreadLocal<Session> READING = new ThreadLocal<>();

    private record Slot(Object owner, Field field, Object empty) {}
    private static final List<Slot> SLOTS = new ArrayList<>();
    private static final List<Map<Object, Object>> MAPS = new ArrayList<>();
    private static int particles, level, renderer, player, screen, server, local, light, chat, tab, boss;

    private Sessions() {}

    // ---------------------------------------------------------------- what is swapped

    private static int slot(Object owner, Class<?> c, String name, Object empty) throws ReflectiveOperationException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        SLOTS.add(new Slot(owner, f, empty));
        return SLOTS.size() - 1;
    }

    @SuppressWarnings("unchecked")
    static void collect() throws ReflectiveOperationException {
        mc = Minecraft.getInstance();
        if (!SLOTS.isEmpty()) return;
        Class<?> m = Minecraft.class;
        level = slot(mc, m, "level", null);
        renderer = slot(mc, m, "levelRenderer", null);
        player = slot(mc, m, "player", null);
        screen = slot(mc, m, "screen", null);
        server = slot(mc, m, "singleplayerServer", null);
        local = slot(mc, m, "isLocalServer", false);
        for (String n : List.of("gameMode", "pendingConnection", "cameraEntity", "crosshairPickEntity", "hitResult")) slot(mc, m, n, null);
        particles = slot(mc.particleEngine, ParticleEngine.class, "level", null);
        slot(mc.getBlockEntityRenderDispatcher(), BlockEntityRenderDispatcher.class, "level", null);
        slot(mc.getEntityRenderDispatcher(), EntityRenderDispatcher.class, "level", null);
        slot(mc.options, Options.class, "serverRenderDistance", 0);
        light = slot(mc.gameRenderer, GameRenderer.class, "lightTexture", null);
        // the slow change of the fog's colour between biomes
        for (String n : List.of("fogRed", "fogGreen", "fogBlue")) slot(null, FogRenderer.class, n, 0F);
        slot(null, FogRenderer.class, "targetBiomeFog", -1);
        slot(null, FogRenderer.class, "previousBiomeFog", -1);
        slot(null, FogRenderer.class, "biomeChangedTime", -1L);
        // what a server writes on the screen
        chat = slot(mc.gui, Gui.class, "chat", null);
        tab = slot(mc.gui, Gui.class, "tabList", null);
        boss = slot(mc.gui, Gui.class, "bossOverlay", null);
        for (String n : List.of("overlayMessageString", "title", "subtitle")) slot(mc.gui, Gui.class, n, null);
        for (String n : List.of("overlayMessageTime", "titleTime", "toolHighlightTimer", "lastHealth", "displayHealth")) slot(mc.gui, Gui.class, n, 0);
        for (String n : List.of("lastHealthTime", "healthBlinkTime")) slot(mc.gui, Gui.class, n, 0L);
        slot(mc.gui, Gui.class, "lastToolHighlight", ItemStack.EMPTY);
        // Immersive Portals keeps the client's worlds by dimension, and both sessions may have an overworld
        Class<?> loader = Class.forName("qouteall.imm_ptl.core.ClientWorldLoader");
        slot(null, Class.forName("qouteall.q_misc_util.dimension.DimensionIntId"), "clientRecord", null);
        slot(null, loader, "dimIdToDimTypeId", null);
        slot(null, loader, "isInitialized", false);
        slot(null, Class.forName("qouteall.imm_ptl.core.network.ImmPtlNetworkConfig"), "serverVersion", null);
        for (String n : List.of("CLIENT_WORLD_MAP", "WORLD_RENDERER_MAP", "RENDER_HELPER_MAP")) {
            Field f = loader.getDeclaredField(n);
            f.setAccessible(true);
            MAPS.add((Map<Object, Object>) f.get(null));
        }
        LOG.info("{} values and {} maps are kept per session", SLOTS.size(), MAPS.size());
    }

    static int slots() { return SLOTS.size(); }
    static int maps() { return MAPS.size(); }
    static Object empty(int i) { return SLOTS.get(i).empty; }

    private static Object get(int i) {
        try { return SLOTS.get(i).field.get(SLOTS.get(i).owner); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }

    private static void set(int i, Object v) {
        try { SLOTS.get(i).field.set(SLOTS.get(i).owner, v); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }

    // ---------------------------------------------------------------- opening and closing

    /** Before the lobby is joined: from here on the game's fields hold the lobby's values, and its own objects wait for the save. */
    static void enterLobby() throws ReflectiveOperationException {
        collect();
        if (front != null) throw new IllegalStateException("a session is already open");
        Session lobby = new Session("lobby"), save = new Session("save");
        for (int i : OWN()) save.values[i] = get(i);
        LevelRenderer r = new LevelRenderer(mc, mc.getEntityRenderDispatcher(), mc.getBlockEntityRenderDispatcher(), mc.renderBuffers());
        r.onResourceManagerReload(mc.getResourceManager());
        set(renderer, r);
        set(light, new LightTexture(mc.gameRenderer, mc));
        set(chat, new ChatComponent(mc));
        set(tab, new PlayerTabOverlay(mc, mc.gui));
        set(boss, new BossHealthOverlay(mc));
        waiting = save;
        current = lobby;
        front = lobby;
    }

    private static int[] OWN() { return new int[] {renderer, light, chat, tab, boss}; }
    /** The save's session before its world is chosen: it only keeps the game's own objects. */
    private static Session waiting;

    static Session openBack(String name) {
        if (back != null || waiting == null) throw new IllegalStateException("no room for another session");
        Session s = new Session(name);
        for (int i : OWN()) s.values[i] = waiting.values[i];
        back = s;
        return s;
    }

    /** The save was closed and the lobby goes on: the game's own objects wait again. */
    static void dropBack() {
        Session s = back;
        if (s == null || current == s) throw new IllegalStateException("the session is in use");
        s.closed = true;
        back = null;
    }

    /** The lobby is gone and the save goes on alone: nothing is swapped any more. */
    static void dropLobby() {
        dropBack();
        front = null;
        current = null;
        waiting = null;
    }

    /** The player went back to the title from the lobby, with no save open. */
    static void leaveLobby() {
        if (back != null) throw new IllegalStateException("a save is still open");
        disposeGuests();
        for (int i : OWN()) set(i, waiting.values[i]);
        front.closed = true;
        front = null;
        current = null;
        waiting = null;
    }

    /** Frees what enterLobby made. The lobby's values lie in the fields. */
    static void disposeGuests() {
        ((LevelRenderer) get(renderer)).setLevel(null);
        ((LevelRenderer) get(renderer)).close();
        ((LightTexture) get(light)).close();
    }

    // ---------------------------------------------------------------- taking turns

    private static void change(Session to) {
        synchronized (GATE) {
            Session from = current;
            for (int i = 0; i < SLOTS.size(); i++) {
                from.values[i] = get(i);
                set(i, to.values[i]);
            }
            for (int i = 0; i < MAPS.size(); i++) {
                Map<Object, Object> live = MAPS.get(i), kept = from.maps.get(i);
                kept.clear();
                kept.putAll(live);
                live.clear();
                live.putAll(to.maps.get(i));
            }
            current = to;
        }
    }

    static void in(Session s, Runnable r) {
        if (back == null) { r.run(); return; }
        if (!mc.isSameThread()) {
            Session old = READING.get();
            READING.set(s);
            try { r.run(); } finally { READING.set(old); }
            return;
        }
        Session was = current;
        if (was == s) { r.run(); return; }
        change(s);
        // the crossing changes places for good, and nothing else may
        try { r.run(); } finally { if (current == s) change(was); }
    }

    /** The player has gone through the door: the two change places for good. */
    static void cross() {
        if (current != front || back == null) throw new IllegalStateException("not in front");
        Session save = back, lobby = front;
        change(save);
        front = save;
        back = lobby;
    }

    /** The session the asking thread works for; null when only one is open. */
    static Session of() {
        Session b = back, f = front;
        if (b == null) return null;
        if (mc.isSameThread()) return current;
        Session r = READING.get();
        if (r != null) return r;
        Thread t = Thread.currentThread();
        if (b.server != null && t == b.server.getRunningThread()) return b;
        return f;
    }

    /** The client works for the session the player isn't in. */
    public static boolean isSilent() { return inBack(); }
    /** The save's server, while another session is in front. */
    public static boolean isBeside(MinecraftServer s) { Session b = back; return b != null && b.server == s; }

    static boolean inBack() { Session b = back; return b != null && of() == b; }

    /** A task put on the client's list runs in the session that put it there, or not at all once that one is closed. */
    public static Runnable tag(Runnable r) {
        Session s = of();
        if (s == null) return r;
        return () -> {
            if (s.closed) return;
            if (back == null) r.run(); else in(s, r);
        };
    }

    static void reading(Session s) { READING.set(s); }

    // ---------------------------------------------------------------- for threads that aren't the client's

    private static Object seen(int slot) {
        synchronized (GATE) {
            Session s = of();
            return s == null || s == current ? get(slot) : s.values[slot];
        }
    }

    public static boolean askedFromElsewhere() { return back != null && !mc.isSameThread(); }
    public static IntegratedServer seenServer() { return (IntegratedServer) seen(server); }
    public static boolean seenLocal() { return (Boolean) seen(local); }
    public static ClientPacketListener seenConnection() {
        LocalPlayer p = (LocalPlayer) seen(player);
        return p == null ? null : p.connection;
    }

    // ---------------------------------------------------------------- the save while nobody is in it

    /** True on the server of a save whose player still stands in the lobby. */
    public static boolean isWaiting(MinecraftServer s) { Session b = back; return b != null && b.server != null && b.server == s && !thawed; }
    /** Planted fault: the player of the waiting save lives on. */
    static volatile boolean thawed;

    static void useServer(IntegratedServer s) { set(server, s); set(local, true); }
    static ClientLevel levelOf(Session s) { return (ClientLevel) (s == current ? get(level) : s.values[level]); }
    static LocalPlayer playerOf(Session s) { return (LocalPlayer) (s == current ? get(player) : s.values[player]); }

    // ---------------------------------------------------------------- pieces of Minecraft that would touch the front session

    /** Minecraft.setLevel shows a screen, runs a whole frame and cleans up after "the" old world: none of it is right for the save. */
    public static boolean setLevel(ClientLevel l) {
        if (back == null || !mc.isSameThread() || !inBack()) return false;
        mc.level = l;
        mc.levelRenderer.setLevel(l);
        mc.getBlockEntityRenderDispatcher().setLevel(l);
        set(particles, l);
        return true;
    }

    public static boolean setScreen(Screen s) {
        if (back == null || !mc.isSameThread() || !inBack()) return false;
        mc.screen = s;
        return true;
    }

    static boolean isOf(Level l, Session s) { return s != null && l == levelOf(s); }
}
