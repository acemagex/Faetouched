package dev.acemagex.helve.surface;

import com.mojang.logging.LogUtils;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Hold;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Page;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Surfaces;
import dev.acemagex.helve.api.Use;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/** The surfaces of the running server, who is pressing what, and who is told. Server thread only. */
public final class SurfaceService implements Surfaces {

    public static final SurfaceService INSTANCE = new SurfaceService();
    private static final Logger LOG = LogUtils.getLogger();
    /** Messages a second from one player: a look is asked about 4 times, and nobody clicks 30 times. */
    private static final int MOST_MESSAGES = 40;
    /** Of these, questions about an arrow: each asks every surface nearby. The client asks 4 times a second, and once for each click. */
    private static final int MOST_ARROWS = 10;
    /** And questions for a page, which may be long. The client asks as often. */
    private static final int MOST_PAGES = 10;

    private final Map<ServerLevel, Map<SurfaceId, Surface>> levels = new HashMap<>();
    private final Map<UUID, Pressing> presses = new LinkedHashMap<>();
    private final Map<UUID, PressGate.Rate> rates = new HashMap<>();
    private final Map<UUID, PressGate.Rate> arrows = new HashMap<>();
    private final Map<UUID, PressGate.Rate> pages = new HashMap<>();
    /** Which owners failed in which call: each is logged once, since words are asked for four times a second. */
    private final Set<String> failed = new HashSet<>();

    private final Sending sending = new Sending(this);

    /** The last revision given to any part. It starts over only with the game. */
    private int revision;

    static final Component CHANGED = Component.translatable("helve.refused.changed");
    static final Component PROTECTED = Component.translatable("helve.refused.protected");

    private SurfaceService() {
    }

    /** @param hands what both hands held after this press last did something: another thing in either ends the hold */
    private record Pressing(ServerPlayer player, Surface surface, Use use, Press press, Held[] hands) {
    }

    public void listen(final IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick());
        bus.addListener(ChunkWatchEvent.Sent.class, e -> showAll(e.getPlayer(), e.getLevel(), e.getPos()));
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                end(p);
                rates.remove(p.getUUID());
                arrows.remove(p.getUUID());
                pages.remove(p.getUUID());
            }
        });
        bus.addListener(LevelEvent.Unload.class, e -> {
            // Nobody is left here to tell. Again until nothing is left, since an owner may put a surface as its press ends.
            if (e.getLevel() instanceof ServerLevel l) for (Map<SurfaceId, Surface> gone = levels.remove(l); gone != null; gone = levels.remove(l)) {
                gone.values().forEach(s -> s.live = false);
                gone.values().forEach(s -> endAll(s, null));
            }
        });
        // Before players and worlds are saved, so that what an owner gives back is saved too.
        bus.addListener(ServerStoppingEvent.class, e -> List.copyOf(presses.values()).forEach(x -> end(x.player())));
        bus.addListener(ServerStoppedEvent.class, e -> {
            levels.clear();
            presses.clear();
            rates.clear();
            arrows.clear();
            pages.clear();
        });
    }

    // ---- the surfaces -------------------------------------------------------------------------------------------------------

    @Override
    public SurfaceHandle put(final ServerLevel level, final SurfaceId id, final Vec3 origin, final Collection<Part> parts, final SurfaceOwner owner) {
        return put(level, null, id, origin, parts, owner);
    }

    @Override
    public SurfaceHandle put(final ServerPlayer only, final SurfaceId id, final Vec3 origin, final Collection<Part> parts, final SurfaceOwner owner) {
        return put(only.serverLevel(), only.getUUID(), id, origin, parts, owner);
    }

    private SurfaceHandle put(final ServerLevel level, final UUID only, final SurfaceId id, final Vec3 origin, final Collection<Part> parts, final SurfaceOwner owner) {
        if (!(origin.distanceTo(Vec3.atCenterOf(id.pos())) <= MAX_OFFSET)) throw new IllegalArgumentException("a surface's origin is at most " + MAX_OFFSET + " blocks from its position: " + origin + ", " + id);
        final Surface s = new Surface(level, only, id, origin, owner);
        s.speaks = ask(s, "speaksAtOnce", owner::speaksAtOnce, false);
        parts.forEach(s::draw);
        final Map<SurfaceId, Surface> here = levels.computeIfAbsent(level, l -> new LinkedHashMap<>());
        final Surface was = here.get(id);
        if (was != null) was.live = false;
        here.put(id, s);   // first: an owner may put yet another as its press ends
        if (was != null && !Objects.equals(was.only, only)) was.tell(new SurfaceMessages.Gone(level.dimension(), id));   // those who see the new one are told of it after this
        if (was != null) endAll(was, null);
        return s;
    }

    @Override
    public Optional<SurfaceHandle> get(final ServerLevel level, final SurfaceId id) {
        return Optional.ofNullable(find(level, id));
    }

    /** Those that are there for this player, in a copy: an owner may put or remove a surface while it is asked. */
    List<Surface> all(final ServerPlayer p) {
        return levels.getOrDefault(p.serverLevel(), Map.of()).values().stream().filter(s -> s.isFor(p)).toList();
    }

    static boolean loaded(final Surface s) {
        return s.live && s.level.hasChunk(s.id.pos().getX() >> 4, s.id.pos().getZ() >> 4);
    }

    Surface find(final ServerLevel level, final SurfaceId id) {
        return levels.getOrDefault(level, Map.of()).get(id);
    }

    /** The surface, if it is there for this player. */
    Surface find(final ServerPlayer p, final SurfaceId id) {
        final Surface s = find(p.serverLevel(), id);
        return s != null && s.isFor(p) ? s : null;
    }

    final class Surface implements SurfaceHandle {
        private final ServerLevel level;
        /** The one player it is there for, or null: for everybody. */
        private final UUID only;
        private final SurfaceId id;
        private final Vec3 origin;
        private final SurfaceOwner owner;
        private final PartBook<Part> parts = new PartBook<>(MAX_PARTS, () -> ++revision);
        private boolean live = true;
        private boolean speaks;

        Surface(final ServerLevel level, final UUID only, final SurfaceId id, final Vec3 origin, final SurfaceOwner owner) {
            this.level = Objects.requireNonNull(level, "level");
            this.only = only;
            this.id = Objects.requireNonNull(id, "id");
            this.origin = Objects.requireNonNull(origin, "origin");
            this.owner = Objects.requireNonNull(owner, "owner");
        }

        Vec3 origin() {
            return origin;
        }

        boolean isPrivate() {
            return only != null;
        }

        boolean isFor(final ServerPlayer p) {
            return only == null || only.equals(p.getUUID());
        }

        /** Every message about a surface that nobody asked for goes this way. */
        void tell(final CustomPacketPayload m) {
            final ChunkPos chunk = new ChunkPos(id.pos());
            if (only == null) PacketDistributor.sendToPlayersTrackingChunk(level, chunk, m);
            else level.getChunkSource().chunkMap.getPlayers(chunk, false).stream().filter(this::isFor).forEach(p -> PacketDistributor.sendToPlayer(p, m));
        }

        /** Whether it is one player's, and they are no longer in its level. */
        boolean left() {
            if (only == null) return false;
            final ServerPlayer p = level.getServer().getPlayerList().getPlayer(only);
            return p == null || p.serverLevel() != level;
        }

        SurfaceOwner owner() {
            return owner;
        }

        PartBook<Part> parts() {
            return parts;
        }

        @Override
        public SurfaceId id() {
            return id;
        }

        @Override
        public boolean live() {
            return live;
        }

        @Override
        public void draw(final Part part) {
            parts.draw(part.key(), part);
        }

        @Override
        public void changed(final Part part) {
            parts.changed(part.key(), part);
        }

        @Override
        public void drop(final String part) {
            if (parts.drop(part)) endAll(this, part);
        }

        @Override
        public void remove() {
            if (!live) return;
            live = false;
            levels.getOrDefault(level, new HashMap<>()).remove(id, this);
            tell(new SurfaceMessages.Gone(level.dimension(), id));
            endAll(this, null);
        }

        AABB box(final String part) {
            final Part p = parts.part(part);
            return p == null ? null : p.box().move(origin);
        }

        SurfaceMessages.Show shown() {
            return new SurfaceMessages.Show(level.dimension(), id, origin, speaks, parts.all().stream().map(e -> new SurfaceMessages.Seen(e.part(), e.revision())).toList());
        }
    }

    private void showAll(final ServerPlayer p, final ServerLevel level, final ChunkPos chunk) {
        for (final Surface s : levels.getOrDefault(level, Map.of()).values()) {
            if (s.isFor(p) && new ChunkPos(s.id.pos()).equals(chunk)) PacketDistributor.sendToPlayer(p, s.shown());
        }
    }

    // ---- what a player does -------------------------------------------------------------------------------------------------

    private boolean tooMany(final ServerPlayer p) {
        return !rates.computeIfAbsent(p.getUUID(), u -> new PressGate.Rate(MOST_MESSAGES)).take(p.server.getTickCount());
    }

    /** The surface, if this player can work that part of it now. */
    Surface within(final ServerPlayer p, final SurfaceId id, final String part) {
        final Surface s = find(p, id);
        final AABB box = s == null ? null : s.box(part);
        return box != null && near(p, box) && loaded(s) ? s : null;
    }

    private static boolean near(final ServerPlayer p, final AABB box) {
        return PressGate.near(new PressGate.Who(!(p instanceof FakePlayer), p.isAlive(), p.isSpectator(), p.getEyePosition(), p.blockInteractionRange()), box);
    }

    void asked(final ServerPlayer p, final SurfaceMessages.AskLook m) {
        if (tooMany(p)) return;
        final Surface s = within(p, m.id(), m.part());
        if (s != null) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Looks(m.id(), m.part(), ask(s, "look", () -> s.owner.look(p, m.part()), Look.NOTHING)));
    }

    void askedPage(final ServerPlayer p, final SurfaceMessages.AskPage m) {
        if (tooMany(p) || !pages.computeIfAbsent(p.getUUID(), u -> new PressGate.Rate(MOST_PAGES)).take(p.server.getTickCount())) return;
        final Surface s = within(p, m.id(), m.part());
        if (s != null && !s.parts.part(m.part()).arrow()) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Pages(m.id(), m.part(), ask(s, "page", () -> s.owner.page(p, m.part()), Page.NOTHING)));
    }

    /**
     * Every question to an owner goes through here. An owner that throws must not stop the server's tick or a player's saving, nor keep
     * another owner from hearing of an end.
     */
    <T> T ask(final Surface s, final String call, final Supplier<T> question, final T otherwise) {
        try {
            return Objects.requireNonNull(question.get(), call);
        } catch (final RuntimeException | LinkageError | AssertionError | StackOverflowError e) {
            fault(s, call, e);
            return otherwise;
        }
    }

    void fault(final Surface s, final String call, final Throwable e) {
        if (failed.add(s.id.kind() + " " + call)) LOG.error("Helve: the owner of {} at {} failed in {}. Said once for each kind and call", s.id.kind(), s.id.pos().toShortString(), call, e);
    }

    private void used(final Surface s, final Use use) {
        ask(s, "used", () -> {
            s.owner.used(use);
            return true;
        }, false);
    }

    /** Whether the part is still what was seen. An owner may change its surface in any call, so this is asked again after each. */
    static boolean still(final Surface s, final String part, final int seen) {
        final OptionalInt now = s.parts.revision(part);
        return s.live && now.isPresent() && now.getAsInt() == seen;
    }

    void askedSend(final ServerPlayer p, final SurfaceMessages.AskSend m) {
        if (!tooMany(p) && arrows.computeIfAbsent(p.getUUID(), u -> new PressGate.Rate(MOST_ARROWS)).take(p.server.getTickCount())) sending.asked(p, m);
    }

    void send(final ServerPlayer p, final SurfaceMessages.Send m) {
        if (!tooMany(p)) sending.send(p, m);
    }

    void pressed(final ServerPlayer p, final SurfaceMessages.PressPart m) {
        end(p);   // a press whose end got no message of its own
        if (tooMany(p)) return;
        final Surface s = within(p, m.id(), m.part());
        if (s == null || s.parts.part(m.part()).arrow()) return;   // an arrow is clicked, never pressed
        final Use use = new Use(p, m.id(), m.part(), Use.Phase.PRESS);
        final boolean ready = ask(s, "beforeUse", () -> {
            s.owner.beforeUse(use);
            return true;
        }, false);
        if (!ready) return;
        if (!still(s, m.part(), m.seen())) {
            tell(p, CHANGED);
            return;
        }
        if (refused(s, use)) return;
        final Hold hold = ask(s, "hold", () -> s.owner.hold(use), Hold.NONE);
        if (!still(s, m.part(), m.seen())) {
            tell(p, CHANGED);
            return;
        }
        final Pressing now = new Pressing(p, s, use, new Press(hold, m.seen()), hands(p));
        presses.put(p.getUUID(), now);
        used(s, use);
        worked(now);
        if (presses.get(p.getUUID()) == now && now.press().counting()) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Holding(hold.ticks()));
    }

    /** Whether the game lets this player work anything where the surface stands. It asks so at a click on a block, and a click on a part is none. */
    static boolean open(final ServerPlayer p, final Surface s) {
        return s.level.mayInteract(p, s.id.pos());
    }

    boolean refused(final Surface s, final Use use) {
        final Answer a = open(use.player(), s) ? ask(s, "mayUse", () -> s.owner.mayUse(use), Answer.NO) : Answer.no(PROTECTED);
        a.reason().ifPresent(r -> tell(use.player(), r));
        return !a.yes();
    }

    static void tell(final ServerPlayer p, final Component why) {
        p.displayClientMessage(why, true);
    }

    private static Held[] hands(final ServerPlayer p) {
        return new Held[] {Held.of(p.getMainHandItem()), Held.of(p.getOffhandItem())};
    }

    /** What this press just did, to the part or to the player's hands, is no surprise to it. */
    private static void worked(final Pressing now) {
        now.surface().parts.revision(now.use().part()).ifPresent(now.press()::workedOn);
        System.arraycopy(hands(now.player()), 0, now.hands(), 0, 2);
    }

    /** Ends this player's press, if one is open. */
    void end(final ServerPlayer p) {
        final Pressing was = presses.remove(p.getUUID());
        if (was == null) return;
        if (was.press().counting() && !p.hasDisconnected()) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Holding(0));
        used(was.surface(), was.use().at(Use.Phase.END));
    }

    /** @param part null for every part */
    private void endAll(final Surface s, final String part) {
        for (final Pressing x : List.copyOf(presses.values())) if (x.surface() == s && (part == null || x.use().part().equals(part))) end(x.player());
    }

    // ---- every tick ---------------------------------------------------------------------------------------------------------

    private void tick() {
        for (final Pressing now : List.copyOf(presses.values())) if (presses.get(now.player().getUUID()) == now) hold(now);
        levels.values().stream().flatMap(l -> l.values().stream()).filter(Surface::left).toList().forEach(Surface::remove);
        for (final Map<SurfaceId, Surface> l : levels.values()) for (final Surface s : l.values()) if (s.parts.takeDirty()) s.tell(s.shown());
    }

    private void hold(final Pressing now) {
        final ServerPlayer p = now.player();
        final String part = now.use().part();
        if (p.isRemoved() || within(p, now.use().surface(), part) != now.surface()) {
            end(p);
            return;
        }
        if (!now.press().counting()) return;
        if (!now.hands()[0].still(p.getMainHandItem()) || !now.hands()[1].still(p.getOffhandItem())) {
            stop(now);
            return;
        }
        if (!still(now.surface(), part, now.press().revision())) {
            tell(p, CHANGED);
            stop(now);
            return;
        }
        if (now.press().tick() != Press.Step.HELD) return;
        final Use use = now.use().at(Use.Phase.HELD);
        final boolean no = refused(now.surface(), use);
        if (presses.get(p.getUUID()) != now) return;   // the owner took the part away, and the press has ended
        if (no || !still(now.surface(), part, now.press().revision())) {
            if (!no) tell(p, CHANGED);
            stop(now);
            return;
        }
        used(now.surface(), use);
        worked(now);
        if (presses.get(p.getUUID()) == now) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Holding(now.press().counting() ? now.press().holdTicks() : 0));
    }

    private static void stop(final Pressing now) {
        now.press().stopCounting();
        PacketDistributor.sendToPlayer(now.player(), new SurfaceMessages.Holding(0));
    }
}
