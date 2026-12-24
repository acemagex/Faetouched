package dev.acemagex.knack.behaviour.speed;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.behaviour.shared.Players;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The server's half of the speed by attribute: every tick of a player, Knack's modifier on
 * {@code minecraft:player.block_break_speed} for each knack the held stack carries whose behaviour is a
 * {@link SpeedSource}, at the multiplier read from the server's view (so a fall reaches it a margin after the client),
 * and none for any other knack (the author: "a knack only affects the tool that carries it"), kept for Knack's margin
 * after its knack leaves the held stack. Outside survival every Knack speed modifier is taken off at once. A stand-in
 * without Knack's test switch never gets one.
 */
public final class SpeedModifiers {

    private static final AtomicBoolean REGISTERED = new AtomicBoolean();
    private static final List<BiConsumer<ServerPlayer, List<KnackContext<?>>>> BEFORE = new CopyOnWriteArrayList<>();
    /**
     * The players with a Knack modifier on them, and when each modifier's knack left the held stack, on the player's clock.
     * Never saved, as the modifiers are not. A player who is not here has none, and is passed over.
     */
    private static final Map<UUID, Map<ResourceLocation, Long>> LEFT = new ConcurrentHashMap<>();

    private SpeedModifiers() {
    }

    /**
     * Listens once, whichever behaviour asks first. {@code before}: a behaviour's own tick, run on the same tick just
     * before the modifiers are brought in line (the ramp's step), so a step the tick writes reaches the modifier at once. It
     * is given the knacks the held stack carries, none for a player Knack does not act for.
     */
    public static void register(final BiConsumer<ServerPlayer, List<KnackContext<?>>> before) {
        if (before != null) BEFORE.add(before);
        if (REGISTERED.compareAndSet(false, true)) {
            NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
                if (e.getEntity() instanceof ServerPlayer p) tick(p);
            });
            NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> LEFT.remove(e.getEntity().getUUID()));
            NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> LEFT.clear());
        }
    }

    /** One tick of a player: the behaviours' own, then the modifiers. The held stack is asked once for all of them. */
    public static void tick(final ServerPlayer player) {
        if (Players.standIn(player)) return; // it never has a modifier, and may bear the ID of a real player, who has
        final boolean counts = Players.actsFor(player);
        final List<KnackContext<?>> held = counts ? KnackApi.knacks().held(player) : List.of();
        for (final BiConsumer<ServerPlayer, List<KnackContext<?>>> b : BEFORE) b.accept(player, held);
        update(player, counts, held);
    }

    /** Brings the player's Knack speed modifiers in line with what the server allows now. */
    private static void update(final ServerPlayer player, final boolean counts, final List<KnackContext<?>> held) {
        if (held.isEmpty() && !LEFT.containsKey(player.getUUID())) return; // most players, every tick
        final AttributeInstance attribute = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (attribute == null) return;
        final Map<ResourceLocation, Double> wanted = new HashMap<>();
        for (final KnackContext<?> k : held) {
            final OptionalDouble m = SpeedSource.of(k, KnackApi.running().view(player, k.id()));
            if (m.isPresent()) wanted.merge(SpeedGuard.modifierId(k.id()), m.getAsDouble(), Math::max);
        }
        // A knack that leaves the held stack keeps its modifier on the server for Knack's margin: when the server changed
        // the stack (an outcome, a script, a command), the client still holds the old stack and modifier for one network
        // window, and must not be the faster side. Leaving survival drops them at once (the guard allows 1 off survival).
        final long clock = HeddleApi.activities().clock(player);
        final Map<ResourceLocation, Long> left = LEFT.computeIfAbsent(player.getUUID(), u -> new HashMap<>());
        final List<ResourceLocation> stale = new ArrayList<>();
        for (final AttributeModifier m : attribute.getModifiers()) {
            if (SpeedGuard.knackOf(m.id()).isEmpty() || wanted.containsKey(m.id())) continue;
            final Long since = left.putIfAbsent(m.id(), clock);
            if (!counts || !SpeedGuard.holdsAfterLeaving(since == null ? clock : since, clock)) stale.add(m.id());
        }
        for (final ResourceLocation id : stale) attribute.removeModifier(id);
        left.keySet().removeIf(id -> wanted.containsKey(id) || attribute.getModifier(id) == null);
        for (final Map.Entry<ResourceLocation, Double> w : wanted.entrySet()) {
            final double amount = SpeedGuard.amount(w.getValue());
            final AttributeModifier now = attribute.getModifier(w.getKey());
            if (amount <= 1e-9) {
                if (now != null) attribute.removeModifier(w.getKey());
            } else if (now == null || Math.abs(now.amount() - amount) > 1e-9 || now.operation() != AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                attribute.addOrUpdateTransientModifier(new AttributeModifier(w.getKey(), amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        if (left.isEmpty() && wanted.isEmpty()) LEFT.remove(player.getUUID());
    }
}
