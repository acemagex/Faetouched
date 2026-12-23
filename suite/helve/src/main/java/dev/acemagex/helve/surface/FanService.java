package dev.acemagex.helve.surface;

import com.mojang.logging.LogUtils;
import dev.acemagex.helve.api.Fan;
import dev.acemagex.helve.api.FanChoice;
import dev.acemagex.helve.api.FanHandle;
import dev.acemagex.helve.api.FanOwner;
import dev.acemagex.helve.api.Fans;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/** Who has which fan open, and what comes of it. Server thread only. */
public final class FanService implements Fans {

    public static final FanService INSTANCE = new FanService();
    private static final Logger LOG = LogUtils.getLogger();
    /** Blocks from where it opened. The player's own computer closes it at 2. */
    private static final double FAR = 4;

    private final Map<UUID, Open> open = new HashMap<>();
    /** Kinds whose owner failed in a call, each logged once. */
    private final Set<String> failed = new HashSet<>();
    private int number;
    private int revision;

    private FanService() {
    }

    public void listen(final IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick());
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> Optional.ofNullable(open.get(e.getEntity().getUUID())).ifPresent(Open::close));
        bus.addListener(ServerStoppingEvent.class, e -> List.copyOf(open.values()).forEach(Open::close));
        bus.addListener(ServerStoppedEvent.class, e -> open.clear());
    }

    private final class Open implements FanHandle {
        private final ServerPlayer player;
        private final ServerLevel level;
        private final Vec3 from;
        private final Fan fan;
        private final FanOwner owner;
        private final int number;
        private final PartBook<FanChoice> choices = new PartBook<>(Fan.MAX_CHOICES, () -> ++revision);

        Open(final ServerPlayer player, final Fan fan, final FanOwner owner, final int number) {
            this.player = player;
            this.level = player.serverLevel();
            this.from = player.position();
            this.fan = fan;
            this.owner = Objects.requireNonNull(owner, "owner");
            this.number = number;
            fan.choices().forEach(c -> choices.draw(c.key(), c));
        }

        @Override
        public ResourceLocation kind() {
            return fan.kind();
        }

        @Override
        public boolean live() {
            return open.get(player.getUUID()) == this;
        }

        @Override
        public void draw(final FanChoice c) {
            if (known(c)) choices.draw(c.key(), c);
        }

        @Override
        public void changed(final FanChoice c) {
            if (known(c)) choices.changed(c.key(), c);
        }

        private boolean known(final FanChoice c) {
            if (!live()) return false;
            final FanChoice was = choices.part(c.key());
            if (was == null || was.middle() != c.middle()) throw new IllegalArgumentException("nothing comes, goes or moves in an open fan: " + c.key() + " in " + kind());
            return true;
        }

        @Override
        public void close() {
            if (!end()) return;
            if (!player.hasDisconnected()) PacketDistributor.sendToPlayer(player, new FanMessages.GoneFan(number));
            ask("closed", () -> owner.closed(player));
        }

        /** Whether it was open until now. */
        boolean end() {
            return open.remove(player.getUUID(), this);
        }

        boolean here() {
            return !player.isRemoved() && can(player) && player.serverLevel() == level && player.position().distanceTo(from) <= FAR;
        }

        void ask(final String call, final Runnable r) {
            try {
                r.run();
            } catch (final RuntimeException | LinkageError | AssertionError | StackOverflowError e) {
                if (failed.add(kind() + " " + call)) LOG.error("Helve: the owner of the fan {} failed in {}. Said once for each kind and call", kind(), call, e);
            }
        }
    }

    private static boolean can(final ServerPlayer p) {
        return !(p instanceof FakePlayer) && !p.hasDisconnected() && p.isAlive() && !p.isSpectator();
    }

    @Override
    public Optional<FanHandle> open(final ServerPlayer player, final Fan fan, final FanOwner owner) {
        if (!can(player)) return Optional.empty();
        final Open now = new Open(player, fan, owner, ++number);
        final Open was = open.put(player.getUUID(), now);   // first: an owner may open yet another as its fan closes
        if (was != null) was.ask("closed", () -> was.owner.closed(player));
        return Optional.of(now);
    }

    @Override
    public Optional<FanHandle> of(final ServerPlayer player) {
        return Optional.ofNullable(open.get(player.getUUID()));
    }

    private Open theirs(final ServerPlayer p, final int number) {
        final Open o = open.get(p.getUUID());
        return o != null && o.number == number ? o : null;
    }

    void closed(final ServerPlayer p, final FanMessages.CloseFan m) {
        final Open o = theirs(p, m.number());
        if (o != null) o.close();
    }

    /** Whatever comes of it, the fan is over: the player's own computer has put it away already. */
    void picked(final ServerPlayer p, final FanMessages.PickFan m) {
        final Open o = theirs(p, m.number());
        if (o == null) return;
        final FanChoice c = o.choices.part(m.choice());
        final boolean same = c != null && o.choices.revision(m.choice()).getAsInt() == m.seen();
        if (!o.here() || !same || c.grey()) {
            if (c != null && o.here()) SurfaceService.tell(p, SurfaceService.CHANGED);
            o.close();
            return;
        }
        o.end();
        o.ask("picked", () -> o.owner.picked(p, m.choice()));
    }

    private void tick() {
        for (final Open o : List.copyOf(open.values())) {
            if (!o.live()) continue;
            if (!o.here()) o.close();
            else if (o.choices.takeDirty()) PacketDistributor.sendToPlayer(o.player, new FanMessages.ShowFan(o.number, o.fan.about(), o.fan.flat(),
                    o.choices.all().stream().map(e -> new FanMessages.Offered(e.part(), e.revision())).toList()));
        }
    }
}
