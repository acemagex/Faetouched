package dev.acemagex.helve.surface;

import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Hold;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Surfaces;
import dev.acemagex.helve.api.Use;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The surfaces of the running server, who is pressing what, and who is told. Server thread only. */
public final class SurfaceService implements Surfaces {

    public static final SurfaceService INSTANCE = new SurfaceService();
    /** Messages a second from one player: a look is asked about 4 times, and nobody clicks 30 times. */
    private static final int MOST_MESSAGES = 40;

    private final Map<ServerLevel, Map<SurfaceId, Surface>> levels = new HashMap<>();
    private final Map<UUID, Pressing> presses = new LinkedHashMap<>();
    private final Map<UUID, PressGate.Rate> rates = new HashMap<>();

    /** The last revision given to any part. It starts over only with the game. */
    private int revision;

    private SurfaceService() {
    }

    /** @param hands what both hands held as the press began: another item in either ends the hold */
    private record Pressing(ServerPlayer player, Surface surface, Use use, Press press, Item[] hands) {
    }

    public void listen(final IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick());
        bus.addListener(ChunkWatchEvent.Sent.class, e -> showAll(e.getPlayer(), e.getLevel(), e.getPos()));
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                end(p);
                rates.remove(p.getUUID());
            }
        });
        bus.addListener(LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof ServerLevel l && levels.containsKey(l)) {
                // Nobody is left here to tell.
                levels.remove(l).values().forEach(s -> {
                    s.live = false;
                    endAll(s, null);
                });
            }
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            levels.clear();
            presses.clear();
            rates.clear();
        });
    }

    // ---- the surfaces -------------------------------------------------------------------------------------------------------

    @Override
    public SurfaceHandle put(final ServerLevel level, final SurfaceId id, final Vec3 origin, final Collection<Part> parts, final SurfaceOwner owner) {
        final Surface s = new Surface(level, id, origin, owner);
        parts.forEach(s::draw);
        final Map<SurfaceId, Surface> here = levels.computeIfAbsent(level, l -> new LinkedHashMap<>());
        final Surface was = here.get(id);
        if (was != null) {
            was.live = false;
            endAll(was, null);
        }
        here.put(id, s);
        return s;
    }

    @Override
    public Optional<SurfaceHandle> get(final ServerLevel level, final SurfaceId id) {
        return Optional.ofNullable(find(level, id));
    }

    private Surface find(final ServerLevel level, final SurfaceId id) {
        return levels.getOrDefault(level, Map.of()).get(id);
    }

    private final class Surface implements SurfaceHandle {
        private final ServerLevel level;
        private final SurfaceId id;
        private final Vec3 origin;
        private final SurfaceOwner owner;
        private final PartBook<Part> parts = new PartBook<>(MAX_PARTS, () -> ++revision);
        private boolean live = true;

        Surface(final ServerLevel level, final SurfaceId id, final Vec3 origin, final SurfaceOwner owner) {
            this.level = Objects.requireNonNull(level, "level");
            this.id = Objects.requireNonNull(id, "id");
            this.origin = Objects.requireNonNull(origin, "origin");
            this.owner = Objects.requireNonNull(owner, "owner");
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
            PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(id.pos()), new SurfaceMessages.Gone(id));
            endAll(this, null);
        }

        AABB box(final String part) {
            final Part p = parts.part(part);
            return p == null ? null : p.box().move(origin);
        }

        SurfaceMessages.Show shown() {
            return new SurfaceMessages.Show(id, origin, parts.all().stream().map(e -> new SurfaceMessages.Seen(e.part(), e.revision())).toList());
        }
    }

    private void showAll(final ServerPlayer p, final ServerLevel level, final ChunkPos chunk) {
        for (final Surface s : levels.getOrDefault(level, Map.of()).values()) {
            if (new ChunkPos(s.id.pos()).equals(chunk)) PacketDistributor.sendToPlayer(p, s.shown());
        }
    }

    // ---- what a player does -------------------------------------------------------------------------------------------------

    private boolean tooMany(final ServerPlayer p) {
        return !rates.computeIfAbsent(p.getUUID(), u -> new PressGate.Rate(MOST_MESSAGES)).take(p.server.getTickCount());
    }

    /** The surface, if this player can work that part of it now. */
    private Surface within(final ServerPlayer p, final SurfaceId id, final String part) {
        final Surface s = find(p.serverLevel(), id);
        final AABB box = s == null ? null : s.box(part);
        return box != null && near(p, box) && p.serverLevel().isLoaded(id.pos()) ? s : null;
    }

    private static boolean near(final ServerPlayer p, final AABB box) {
        return PressGate.near(new PressGate.Who(!(p instanceof FakePlayer), p.isAlive(), p.isSpectator(), p.getEyePosition(), p.blockInteractionRange()), box);
    }

    void asked(final ServerPlayer p, final SurfaceMessages.AskLook m) {
        if (tooMany(p)) return;
        final Surface s = within(p, m.id(), m.part());
        if (s != null) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Looks(m.id(), m.part(), s.owner.look(p, m.part())));
    }

    void pressed(final ServerPlayer p, final SurfaceMessages.PressPart m) {
        end(p);   // a press whose end got no message of its own
        if (tooMany(p)) return;
        final Surface s = within(p, m.id(), m.part());
        if (s == null) return;
        final Use use = new Use(p, m.id(), m.part(), Use.Phase.PRESS);
        s.owner.beforeUse(use);
        if (!s.live) return;
        if (s.parts.revision(m.part()).orElse(-1) != m.seen()) {
            tell(p, Component.translatable("helve.refused.changed"));
            return;
        }
        if (refused(s, use)) return;
        final Hold hold = s.owner.hold(use);
        final Item[] hands = hands(p);
        final Pressing now = new Pressing(p, s, use, new Press(hold, m.seen()), hands);
        presses.put(p.getUUID(), now);
        s.owner.used(use);
        worked(now);
        if (presses.get(p.getUUID()) == now && now.press().counting()) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Holding(hold.ticks()));
    }

    private static boolean refused(final Surface s, final Use use) {
        final Answer a = s.owner.mayUse(use);
        a.reason().ifPresent(r -> tell(use.player(), r));
        return !a.yes();
    }

    private static void tell(final ServerPlayer p, final Component why) {
        p.displayClientMessage(why, true);
    }

    private static Item[] hands(final ServerPlayer p) {
        return new Item[] {p.getItemInHand(InteractionHand.MAIN_HAND).getItem(), p.getItemInHand(InteractionHand.OFF_HAND).getItem()};
    }

    /** What this press just did is no surprise to it. */
    private static void worked(final Pressing now) {
        now.surface().parts.revision(now.use().part()).ifPresent(now.press()::workedOn);
    }

    /** Ends this player's press, if one is open. */
    void end(final ServerPlayer p) {
        final Pressing was = presses.remove(p.getUUID());
        if (was == null) return;
        if (was.press().counting() && !p.hasDisconnected()) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Holding(0));
        was.surface().owner.used(was.use().at(Use.Phase.END));
    }

    /** @param part null for every part */
    private void endAll(final Surface s, final String part) {
        for (final Pressing x : List.copyOf(presses.values())) if (x.surface() == s && (part == null || x.use().part().equals(part))) end(x.player());
    }

    // ---- every tick ---------------------------------------------------------------------------------------------------------

    private void tick() {
        for (final Pressing now : List.copyOf(presses.values())) if (presses.get(now.player().getUUID()) == now) hold(now);
        for (final Map.Entry<ServerLevel, Map<SurfaceId, Surface>> l : levels.entrySet()) {
            for (final Surface s : l.getValue().values()) {
                if (s.parts.takeDirty()) PacketDistributor.sendToPlayersTrackingChunk(l.getKey(), new ChunkPos(s.id.pos()), s.shown());
            }
        }
    }

    private void hold(final Pressing now) {
        final ServerPlayer p = now.player();
        final String part = now.use().part();
        if (p.isRemoved() || within(p, now.use().surface(), part) != now.surface()) {
            end(p);
            return;
        }
        if (!now.press().counting()) return;
        final Item[] hands = hands(p);
        if (hands[0] != now.hands()[0] || hands[1] != now.hands()[1]) {
            stop(now);
            return;
        }
        if (now.press().tick() != Press.Step.HELD) return;
        if (now.surface().parts.revision(part).orElse(-1) != now.press().revision()) {
            tell(p, Component.translatable("helve.refused.changed"));
            stop(now);
            return;
        }
        final Use use = now.use().at(Use.Phase.HELD);
        if (refused(now.surface(), use)) {
            stop(now);
            return;
        }
        now.surface().owner.used(use);
        worked(now);
        if (presses.get(p.getUUID()) == now) PacketDistributor.sendToPlayer(p, new SurfaceMessages.Holding(now.press().counting() ? now.press().holdTicks() : 0));
    }

    private static void stop(final Pressing now) {
        now.press().stopCounting();
        PacketDistributor.sendToPlayer(now.player(), new SurfaceMessages.Holding(0));
    }
}
