package dev.acemagex.heddle.scene;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.ReachQuery;
import dev.acemagex.heddle.api.TargetId;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * The server side of picking (H5; suite/heddle/docs/scenes-picking-and-effects.md): the registered pick handlers, one {@link PickGate}
 * per player, the {@code heddle:pick} payload's handling on the server thread, and the strokes Heddle ends itself (a
 * player logging out, dying, changing dimension or pressing again, or a stroke's own end that the gate refused) with a
 * {@code CANCEL} to the handler. A report that fails a check is dropped whole, logged once per player and kind of refusal ({@link PickGate.Refusal}) at debug; a handler that throws is
 * logged once per ID and the game goes on. Internal.
 */
public final class PickService {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<ResourceLocation, PickHandler> handlers = new LinkedHashMap<>();
    private final Map<UUID, PickGate> gates = new ConcurrentHashMap<>();
    private final Set<String> logged = ConcurrentHashMap.newKeySet();
    private final Set<ResourceLocation> failed = new HashSet<>();
    private volatile boolean fixed;

    public synchronized void register(final ResourceLocation id, final PickHandler handler) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(handler, "handler");
        if (fixed) throw new IllegalStateException("Heddle: pick handler " + id + " registered after RegisterHeddleEvent");
        if (handlers.containsKey(id)) throw new IllegalStateException("Heddle: pick handler " + id + " is already registered");
        handlers.put(id, handler);
    }

    public void fix() {
        fixed = true;
    }

    public Set<ResourceLocation> ids() {
        return java.util.Collections.unmodifiableSet(handlers.keySet());
    }

    /** The player left, died or changed dimension: an open stroke ends with a cancel to its handler. */
    public void endStroke(final ServerPlayer player, final boolean forget) {
        final PickGate gate = forget ? gates.remove(player.getUUID()) : gates.get(player.getUUID());
        if (forget) logged.removeIf(k -> k.startsWith(player.getUUID() + "|"));
        if (gate != null) gate.cancelOpen().ifPresent(c -> deliver(player, c));
    }

    /** A pick that arrives now, on the server thread (the test rows, which send none over the network). */
    public void receive(final ServerPlayer player, final PickReport r) {
        receive(player, r, System.nanoTime());
    }

    /**
     * A pick from a player, on the server thread. {@code arrivedNanos} is {@code System.nanoTime()} when the network took it
     * in (0.26.3): after a hitch the server thread gets to a whole stroke in one moment, and by that moment an honest one
     * would run ahead of the server's own count, and a queue of reports be over the rate.
     */
    public void receive(final ServerPlayer player, final PickReport r, final long arrivedNanos) {
        final PickHandler h = handlers.get(r.scene());
        final double reach = h == null ? 0 : safeReach(h, new ReachQuery(player, r.scene(), r.target()));
        final PickGate gate = gates.computeIfAbsent(player.getUUID(), k -> new PickGate());
        final Optional<UUID> entityTarget = r.target().id() instanceof TargetId.OfEntity e ? Optional.of(e.uuid()) : Optional.empty();
        final PickGate.Result result = gate.check(r, new PickGate.World(h != null, player.isAlive() && !player.isSpectator(),
                inPlayersLevel(player, r), entityTarget, player.getEyePosition(), reach, a -> place(player, r, a),
                uuid -> moved(player, uuid), arrivedNanos));
        result.cancelled().ifPresent(c -> deliver(player, c));
        if (result.refused().isPresent()) {
            final String why = result.refused().get();
            // once per player and kind of refusal (the gate names it), cleared at logout: a client cannot grow the set with new scene IDs
            if (logged.add(player.getUUID() + "|" + result.kind().map(Enum::name).orElse("?"))) {
                LOG.debug("Heddle: a pick from {} on {} dropped: {}", player.getScoreboardName(), r.scene(), why);
            }
            return;
        }
        deliver(player, r);
    }

    private void deliver(final ServerPlayer player, final PickReport r) {
        final PickHandler h = handlers.get(r.scene());
        if (h == null) return;
        try {
            h.picked(new PickEvent(player, r));
        } catch (final RuntimeException e) {
            if (failed.add(r.scene())) LOG.error("Heddle: pick handler {} failed", r.scene(), e);
        }
    }

    private double safeReach(final PickHandler h, final ReachQuery q) {
        try {
            return Math.max(0, h.reach(q));
        } catch (final RuntimeException e) {
            if (failed.add(q.scene())) LOG.error("Heddle: pick handler {}'s reach failed", q.scene(), e);
            return q.player().blockInteractionRange();
        }
    }

    private static boolean inPlayersLevel(final ServerPlayer player, final PickReport r) {
        if (r.target().id() instanceof TargetId.OfEntity e) {
            final Entity entity = player.serverLevel().getEntity(e.uuid());
            return entity != null && !entity.isRemoved();
        }
        return r.target().dimension().map(d -> d.equals(player.level().dimension())).orElse(false);
    }

    private static Optional<Vec3> place(final ServerPlayer player, final PickReport r, final Anchor a) {
        if (a instanceof Anchor.EntityPoint p) {
            final Entity e = player.serverLevel().getEntity(p.uuid());
            if (e == null || e.isRemoved()) return Optional.empty();   // in the player's level, or nowhere for this pick
        }
        return HeddleApi.targets().position(player.server, r.target(), a);
    }

    private static double moved(final ServerPlayer player, final UUID uuid) {
        final Entity e = player.serverLevel().getEntity(uuid);
        if (e == null) return 0;
        return new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo).length();
    }
}
