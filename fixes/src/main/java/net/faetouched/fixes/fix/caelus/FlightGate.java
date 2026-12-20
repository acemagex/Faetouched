package net.faetouched.fixes.fix.caelus;

import com.illusivesoulworks.caelus.api.CaelusApi;
import com.illusivesoulworks.caelus.platform.Services;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * Fix {@code caelus_flight_gate}. Caelus starts non-elytra flight (Icarus wings) itself, in
 * {@code ClientMixinHooks.checkFlight()}, and never calls {@link Player#tryToStartFallFlying()},
 * where Do a Barrel Roll's activation modes and Fabric's elytra events hook in. This sends that
 * flight through {@code tryToStartFallFlying()} exactly once per jump press, as an elytra goes.
 */
public final class FlightGate {

    /**
     * The player a probe is running for, per thread: in single-player the integrated server runs
     * {@code tryToStartFallFlying()} on its own thread, which must never see a client probe.
     */
    private static final ThreadLocal<Player> PROBING = new ThreadLocal<>();

    private FlightGate() {
    }

    /**
     * Replaces {@code ClientMixinHooks.checkFlight()}. Returns what it returns: false only when
     * Caelus denies flight (its own mixin then hides the chest item from vanilla's check).
     */
    public static boolean checkFlight(LocalPlayer player) {
        if (player == null) {
            return true;
        }
        final CaelusApi.TriState state = CaelusApi.getInstance().canFallFly(player);
        if (state == CaelusApi.TriState.DENY) {
            return false;
        }
        // An item that can fly by itself (an elytra): vanilla's own path, right after this hook,
        // calls tryToStartFallFlying() once and sends vanilla's packet. Nothing to do here.
        if (player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player)) {
            return true;
        }
        if (state == CaelusApi.TriState.ALLOW && probe(player)) {
            Services.CAELUS.sendFlightPacket();
        }
        return true;
    }

    /** Calls {@code tryToStartFallFlying()} with the chest check passed, so only the gates decide. */
    private static boolean probe(LocalPlayer player) {
        PROBING.set(player);
        try {
            return player.tryToStartFallFlying();
        } finally {
            PROBING.remove();
        }
    }

    public static boolean isProbing(Player player) {
        return PROBING.get() == player;
    }
}
