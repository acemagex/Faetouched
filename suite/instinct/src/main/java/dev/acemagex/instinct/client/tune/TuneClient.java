package dev.acemagex.instinct.client.tune;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.Instinct;
import dev.acemagex.instinct.client.show.ShowClient;
import dev.acemagex.instinct.core.tune.Changes;
import dev.acemagex.instinct.core.tune.Desk;
import dev.acemagex.instinct.core.tune.Dial;
import dev.acemagex.instinct.world.TuneNet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The tuning of creatures on a player's own screen (suite/instinct/docs/tuning.md): whether it is shown at the side or over all,
 * whose numbers are before them, and what they turn. The server alone decides what holds. Client thread only.
 */
@Mod(value = Instinct.MOD_ID, dist = Dist.CLIENT)
public final class TuneClient implements TuneNet.Client {
    /** How much of the screen it takes. */
    enum Mode {
        OFF, PANEL, FULL
    }

    /** The colour of what is turned, here and on the ground. */
    public static final int TURNED = 0xFFFFCC55;
    /** Blocks within which one is looked for to draw a ring round. */
    private static final double REACH = 64;
    private static final Logger LOG = LogUtils.getLogger();
    static final KeyMapping SHOW = new KeyMapping("key.instinct.tune.show", KeyConflictContext.UNIVERSAL, InputConstants.Type.KEYSYM, InputConstants.KEY_F6, "key.categories.instinct");
    static final KeyMapping MOUSE = new KeyMapping("key.instinct.tune.mouse", KeyConflictContext.UNIVERSAL, InputConstants.Type.KEYSYM, InputConstants.KEY_F4, "key.categories.instinct");
    private static final int MAY = 2;
    /** Ticks between two values of one number that is dragged along: each is held against the checker by the server. */
    private static final int EVERY = 2;
    /** Ticks for which what was said of the last act is shown. */
    private static final int SAID = 160;
    /** Ticks for which a refusal stays at the least, though another number is looked at. */
    private static final int READ = 40;

    @Nullable private static TuneClient only;

    Mode mode = Mode.OFF;
    /** One of its two keys is down since it last did something. */
    private boolean held;
    List<String> creatures = List.of();
    Desk desk = Desk.NONE;
    Map<Dial.Key, Changes.Change> changes = Map.of();
    /** By each kind of creature what is switched off. */
    Map<String, Set<String>> off = Map.of();
    /** The state whose doors are before them too, among all that it does. */
    String unfolded = "";
    /** What it is about that is before them; empty for all of it. */
    String topic = "";
    String search = "";
    /** A door of a creature's choices whose numbers are before them, in place of a topic. */
    @Nullable ShowClient.Door door;
    /** A door of another kind of creature, whose numbers are under way. */
    @Nullable private ShowClient.Door wanted;
    /** The nearest creature of the kind, or -1. */
    private int nearest = -1;
    /** The number last pointed at, whose words are shown. */
    @Nullable Dial.Key at;
    /** What was said of the last act, whether that was good news, and since when. */
    String says = "";
    boolean good;
    private int saidAt;
    /** The number that is being turned, and to what: the server may not have answered yet. */
    @Nullable private Dial.Key turning;
    private double to;
    private boolean unsent;
    private int sentAt;
    private int ticks;
    private boolean asked;
    final Board board = new Board(this);

    public TuneClient(final IEventBus bus) {
        only = this;
        TuneNet.client = this;
        bus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.register(SHOW);
            e.register(MOUSE);
        });
        bus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Instinct.MOD_ID, "tune"), (to, time) -> {
            final Minecraft mc = Minecraft.getInstance();
            if (mode == Mode.PANEL && !(mc.screen instanceof TuneScreen) && !mc.options.hideGui && mc.level != null) board.panel(to, -1, -1);
        }));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            mode = Mode.OFF;
            asked = false;
            creatures = List.of();
            desk = Desk.NONE;
            changes = Map.of();
            off = Map.of();
            turning = null;
            unsent = false;
            says = "";
        });
    }

    // ---- for the debug view, which shows where a number counts ----

    /** A distance that is before them, as it is now, to be drawn on the ground: how is one of {@link Dial}'s rings. */
    public record Ring(int creature, double radius, String how) {
    }

    /** The ring of the number last pointed at, round the creature that the view looks at, or else the nearest of the kind. */
    @Nullable
    public static Ring ring() {
        final Dial d = only == null || only.mode == Mode.OFF ? null : only.dial(only.at);
        if (d == null || d.ring().isEmpty()) return null;
        final int who = only.who();
        return who < 0 ? null : new Ring(who, only.value(d), d.ring());
    }

    /** What the tree calls the number last pointed at, if it is one of this kind of creature; else empty. */
    public static String pointed(final String kind) {
        final Dial d = only == null || only.mode == Mode.OFF || !only.desk.creature().equals(kind) ? null : only.dial(only.at);
        return d == null || !d.place().get(0).equals("numbers") ? "" : d.place().get(1);
    }

    /** Whether it lies at the side of the screen now, for what else is drawn there. */
    public static boolean aside() {
        return only != null && only.mode == Mode.PANEL;
    }

    /** Whether they play with it at the side: what is over a creature's head is enough then, and its choices would only hide it. */
    public static boolean playing() {
        return aside() && !(Minecraft.getInstance().screen instanceof TuneScreen);
    }

    /** Whether it lies over all of the screen, where nothing else could be read. */
    public static boolean full() {
        return only != null && only.mode == Mode.FULL;
    }

    // ---- a tick ----

    private void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ticks++;
        boolean show = false;
        boolean mouse = false;
        while (SHOW.consumeClick()) show = true; // a key held down clicks on and on
        while (MOUSE.consumeClick()) mouse = true;
        if (show && pressed()) next();
        else if (mouse && mode == Mode.PANEL && !InputConstants.isKeyDown(mc.getWindow().getWindow(), InputConstants.KEY_F3) && pressed()) mc.setScreen(new TuneScreen(this));
        if (held && !down(mc, SHOW) && !down(mc, MOUSE)) held = false;
        if (mode == Mode.OFF) return;
        if (ticks % 10 == 0) nearest = nearest(mc);
        if (unsent && ticks - sentAt >= EVERY) send();
        if (!says.isEmpty() && good && ticks - saidAt > SAID) says = "";
    }

    /** The one of the kind before them that the debug view looks at, or else the nearest; -1 for none. */
    private int who() {
        final ShowClient.Known known = ShowClient.known(desk.creature());
        return known != null ? known.creature() : nearest;
    }

    private int nearest(final Minecraft mc) {
        final Entity e = mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(REACH), o -> BuiltInRegistries.ENTITY_TYPE.getKey(o.getType()).toString().equals(desk.creature())).stream()
                .min(Comparator.comparingDouble(o -> o.distanceToSqr(mc.player))).orElse(null);
        return e == null ? -1 : e.getId();
    }

    /** Whether one of the two keys was pressed anew. One that is held down goes on telling so, to the game and to the screen it opened. */
    boolean pressed() {
        if (held) return false;
        held = true;
        return true;
    }

    void released() {
        held = false;
    }

    /** The game forgets a key that is down as a screen opens, so the keyboard itself is asked. */
    private static boolean down(final Minecraft mc, final KeyMapping key) {
        return key.getKey().getType() == InputConstants.Type.KEYSYM && key.getKey() != InputConstants.UNKNOWN ? InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getKey().getValue()) : key.isDown();
    }

    /** Off, at the side, over all, and off again. */
    void next() {
        go(mode == Mode.OFF ? Mode.PANEL : mode == Mode.PANEL ? Mode.FULL : Mode.OFF);
    }

    void go(final Mode to) {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer me = mc.player;
        if (me == null) return;
        if (to != Mode.OFF && !me.hasPermissions(MAY)) {
            mc.gui.setOverlayMessage(Component.translatable("instinct.tune.refused"), false);
            return;
        }
        if (to != Mode.OFF && !me.connection.hasChannel(TuneNet.Open.TYPE)) {
            mc.gui.setOverlayMessage(Component.translatable("instinct.tune.deaf"), false);
            return;
        }
        final boolean mouse = mc.screen instanceof TuneScreen;
        mode = to;
        if (to != Mode.OFF && !asked) open(desk.creature().isEmpty() ? "?" : desk.creature());
        if (to == Mode.OFF) off();
        if (to == Mode.FULL && !mouse) mc.setScreen(new TuneScreen(this));
        else if (to == Mode.OFF && mouse) mc.setScreen(null);
    }

    /** Nothing is shown any more, and the server need not say what is turned. */
    void off() {
        mode = Mode.OFF;
        if (asked) tell(new TuneNet.Open(""));
        asked = false;
    }

    /** Asks for a creature's numbers; for "?" the server gives those of the nearest there is. */
    void open(final String creature) {
        asked = true;
        tell(new TuneNet.Open(creature));
    }

    private static void tell(final CustomPacketPayload what) {
        final LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && me.connection.hasChannel(what)) PacketDistributor.sendToServer(what);
    }

    // ---- turning ----

    /** What a number is now: as it is being turned, as it was turned, or as its file says. */
    double value(final Dial d) {
        if (d.key().equals(turning)) return to;
        final Changes.Change c = changes.get(d.key());
        return c == null ? d.value() : c.to();
    }

    void turn(final Dial d, final double value) {
        if (value == value(d)) return;
        if (unsent && !d.key().equals(turning)) send();
        turning = d.key();
        to = value;
        unsent = true;
        if (ticks - sentAt >= EVERY) send();
    }

    /** So many steps up or down. */
    void step(final Dial d, final int steps) {
        final double v = Math.round((value(d) + steps * d.step()) * 1e9) / 1e9;
        turn(d, d.least() >= 0 ? Math.max(0, v) : v);
    }

    private void send() {
        unsent = false;
        sentAt = ticks;
        if (turning != null) tell(new TuneNet.Act(TuneNet.Act.TURN, turning.file(), turning.place(), to));
    }

    void back(final Dial.Key k) {
        turning = null;
        unsent = false;
        tell(new TuneNet.Act(TuneNet.Act.BACK, k.file(), k.place(), 0));
    }

    void all(final String what) {
        if (unsent) send();
        turning = null;
        tell(new TuneNet.Act(what, "", List.of(), 0));
    }

    // ---- what it does ----

    boolean on(final Desk.Does d) {
        return !off.getOrDefault(desk.creature(), Set.of()).contains(d.id());
    }

    void turn(final Desk.Does d, final boolean on) {
        tell(new TuneNet.Act(TuneNet.Act.SWITCH, desk.creature(), List.of(d.id()), on ? 1 : 0));
    }

    /** How many are switched off, of every kind. */
    int switched() {
        return off.values().stream().mapToInt(Set::size).sum();
    }

    /** Has the one looked at, or else the nearest, go to that state now. */
    void send(final Desk.Does d) {
        if (who() >= 0) tell(new TuneNet.Act(TuneNet.Act.DO, desk.creature(), List.of(d.id()), who()));
        else say(I18n.get("instinct.tune.none_near"), false);
    }

    void say(final String what, final boolean good) {
        says = what;
        this.good = good;
        saidAt = ticks;
    }

    /** What stands over the numbers: the state they are of with its doors, a door of the choices, or all that it does. */
    List<Desk.Does> does() {
        final String s = search.toLowerCase(Locale.ROOT).trim();
        final List<Desk.Does> out = new ArrayList<>();
        for (final Desk.Does d : desk.does()) {
            final String of = d.state() ? d.id() : d.of();
            final boolean shown;
            if (door != null) shown = d.id().equals(door.at());
            else if (!s.isEmpty()) shown = d.state() && (d.id() + " " + d.says()).toLowerCase(Locale.ROOT).contains(s);
            else if (topic.equals(Desk.DOES)) shown = d.state() || of.equals("anytime") || of.equals(unfolded);
            else shown = !topic.isEmpty() && of.equals(topic);
            if (shown) out.add(d);
        }
        return out;
    }

    // ---- what is before them ----

    /** The numbers of the topic before them, or those that a search finds in all of them. */
    List<Dial> shown() {
        final String s = search.toLowerCase(Locale.ROOT).trim();
        final List<Dial> out = new ArrayList<>();
        for (final Dial d : desk.dials()) {
            if (door != null) {
                if (door.names().stream().anyMatch(n -> d.named(n) || d.uses().stream().anyMatch(u -> u.startsWith("facts." + n + ".")))) out.add(d);
                continue;
            }
            if (s.isEmpty() ? topic.isEmpty() || d.topic().equals(topic) : (d.name() + " " + d.says() + " " + d.topic()).toLowerCase(Locale.ROOT).contains(s)) out.add(d);
        }
        return out;
    }

    @Nullable
    Dial dial(@Nullable final Dial.Key k) {
        for (final Dial d : desk.dials()) if (d.key().equals(k)) return d;
        return null;
    }

    /** The topic so many further on. */
    void topic(final int by) {
        if (desk.topics().isEmpty()) return;
        int i = 0;
        for (int n = 0; n < desk.topics().size(); n++) if (desk.topics().get(n).id().equals(topic)) i = n;
        topic(desk.topics().get(Math.floorMod(i + by, desk.topics().size())).id());
    }

    /** The numbers that a door of the view's choices asks for, by themselves or in a fact. */
    void door(final ShowClient.Door of) {
        if (!of.kind().equals(desk.creature())) {
            wanted = of;
            open(of.kind());
            return;
        }
        topic(topic);
        door = of;
        final List<Dial> its = shown();
        if (!its.isEmpty()) at = its.get(0).key();
    }

    /** Looks at one number. A refusal of another has been read by then, or it stays a little. */
    void point(final Dial d) {
        if (!d.key().equals(at) && !good && ticks - saidAt > READ) says = "";
        at = d.key();
    }

    void topic(final String id) {
        if (!good) says = "";
        topic = id;
        door = null;
        search = "";
        at = null;
        board.top();
    }

    // ---- what the server says ----

    @Override
    public void desk(final TuneNet.Desk of) {
        try {
            final String before = desk.creature();
            creatures = of.creatures();
            desk = Desk.read(of.is());
            if (!desk.creature().equals(before) || !topic.isEmpty() && desk.topics().stream().noneMatch(t -> t.id().equals(topic))) topic(desk.topics().isEmpty() ? "" : desk.topics().get(0).id());
            if (wanted != null && wanted.kind().equals(desk.creature())) door(wanted);
            wanted = null;
        } catch (final IOException ex) {
            LOG.warn("Instinct: a creature's numbers could not be read: {}", ex.toString());
        }
    }

    @Override
    public void now(final TuneNet.Now now) {
        try {
            final Desk.Now is = Desk.now(now.changes());
            changes = is.changes();
            off = is.off();
        } catch (final IOException ex) {
            LOG.warn("Instinct: what is turned could not be read: {}", ex.toString());
            return;
        }
        if (!unsent && !board.holds()) turning = null; // its answer is here; while it is dragged, others are under way
        if (!now.good()) turning = null;
        if (now.says().isEmpty() && good) return;
        say(now.says(), now.good());
    }
}
