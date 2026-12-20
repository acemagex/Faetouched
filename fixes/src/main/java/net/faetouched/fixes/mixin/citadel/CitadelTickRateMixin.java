package net.faetouched.fixes.mixin.citadel;

import com.github.alexthe666.citadel.server.CitadelEvents;
import com.github.alexthe666.citadel.server.world.ModifiableTickRateServer;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.faetouched.fixes.fix.citadel.CitadelTickRateGate;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code citadel_tick_rate}: Citadel 2.7.1's {@code CitadelEvents.onServerTick} resets the
 * server's tick rate to 20 on every tick when none of its own global tick-rate modifiers is active,
 * so the game's {@code /tick rate} never holds (and a tick-state packet goes out every tick). The two
 * calls it makes are let through only when they change something Citadel owns (see
 * {@link CitadelTickRateGate}); its global modifiers still set, hold and end the rate as before.
 * Citadel's local per-entity and per-position rates (Alex's Caves' Sugar Rush) don't pass here.
 */
@Mixin(value = CitadelEvents.class, remap = false)
public abstract class CitadelTickRateMixin {

    @WrapWithCondition(
            method = "onServerTick(Lnet/neoforged/neoforge/event/tick/ServerTickEvent$Pre;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/github/alexthe666/citadel/server/world/ModifiableTickRateServer;resetGlobalTickLengthMs()V"))
    private boolean faetouched_fixes$resetOnlyCitadelsRate(ModifiableTickRateServer server) {
        return CitadelTickRateGate.of(server).allowReset();
    }

    @WrapWithCondition(
            method = "onServerTick(Lnet/neoforged/neoforge/event/tick/ServerTickEvent$Pre;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/github/alexthe666/citadel/server/world/ModifiableTickRateServer;setGlobalTickLengthMs(J)V"))
    private boolean faetouched_fixes$setOnlyOnChange(ModifiableTickRateServer server, long msPerTick) {
        final float current = ((MinecraftServer) server).tickRateManager().tickrate();
        return CitadelTickRateGate.of(server).allowSet(msPerTick, current);
    }
}
