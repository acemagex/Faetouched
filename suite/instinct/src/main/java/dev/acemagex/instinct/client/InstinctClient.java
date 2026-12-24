package dev.acemagex.instinct.client;

import dev.acemagex.instinct.Instinct;
import dev.acemagex.instinct.world.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The one thing a player's own game does for Instinct: whoever is held in a creature's hand can strike it. */
@Mod(value = Instinct.MOD_ID, dist = Dist.CLIENT)
public final class InstinctClient {
    /** The share of a full swing below which a blow waits. */
    private static final float READY = 0.9f;

    public InstinctClient() {
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, InstinctClient::onKey);
    }

    /** The game lets no rider hit what they ride: it never finds it under the crosshair. */
    private static void onKey(final InputEvent.InteractionKeyMappingTriggered e) {
        final Minecraft game = Minecraft.getInstance();
        final LocalPlayer me = game.player;
        if (!e.isAttack() || me == null || game.gameMode == null) return;
        final Entity holder = me.getRootVehicle();
        if (holder == me || !Look.grips(holder)) return;
        e.setCanceled(true);
        final boolean ready = me.getAttackStrengthScale(0.5f) >= READY;
        e.setSwingHand(ready);
        if (ready) game.gameMode.attack(me, holder);
    }
}
