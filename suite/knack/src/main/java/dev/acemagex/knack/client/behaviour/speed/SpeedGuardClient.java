package dev.acemagex.knack.client.behaviour.speed;

import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.behaviour.speed.SpeedGuard;
import dev.acemagex.knack.behaviour.speed.SpeedSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The client's half of the guarded fall (the author, 2026-12-10: "Guard the drop"): for the local player, whatever is
 * held, each Knack speed modifier the client's attribute still holds is divided down to what the client's own view
 * allows (the ramp's step in the client's data, the burst's multiplier while the client's run speeds, and 1 for a knack
 * the held stack does not carry). The server lowers its modifier a margin later, so the client is never the faster side
 * (behaviours-plan-0.2.md, section 2). Only ever multiplies by 1 or less.
 */
public final class SpeedGuardClient {

    private static final AtomicBoolean REGISTERED = new AtomicBoolean();

    private SpeedGuardClient() {
    }

    public static void register() {
        if (REGISTERED.compareAndSet(false, true)) NeoForge.EVENT_BUS.addListener(PlayerEvent.BreakSpeed.class, SpeedGuardClient::onBreakSpeed);
    }

    private static void onBreakSpeed(final PlayerEvent.BreakSpeed e) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || e.getEntity() != player) return;
        final double factor = factor(player);
        if (factor < 1) e.setNewSpeed((float) (e.getNewSpeed() * factor));
    }

    /** The guard's factor for the local player now. */
    public static double factor(final LocalPlayer player) {
        final AttributeInstance attribute = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (attribute == null) return 1;
        final List<SpeedGuard.Applied> applied = new ArrayList<>();
        for (final AttributeModifier m : attribute.getModifiers()) {
            final Optional<ResourceLocation> knack = SpeedGuard.knackOf(m.id());
            if (knack.isEmpty() || m.operation() != AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) continue;
            applied.add(new SpeedGuard.Applied(1 + m.amount(), allowed(player, knack.get())));
        }
        return SpeedGuard.factor(applied);
    }

    /** The game mode reaches the client before an attribute the server changes for it, on the same connection. */
    private static double allowed(final LocalPlayer player, final ResourceLocation knack) {
        final Minecraft mc = Minecraft.getInstance();
        final boolean survival = mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL;
        final Optional<KnackContext<?>> held = KnackApi.knacks().held(player, knack);
        final OptionalDouble m = held.isEmpty() ? OptionalDouble.empty() : SpeedSource.of(held.get(), KnackApi.running().view(player, knack));
        return SpeedGuard.allowed(survival, m.isPresent(), m.orElse(1));
    }
}
