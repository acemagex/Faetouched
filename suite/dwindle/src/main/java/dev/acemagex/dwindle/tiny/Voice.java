package dev.acemagex.dwindle.tiny;

import dev.acemagex.dwindle.body.Settings;
import dev.acemagex.dwindle.rules.Numbers;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

/**
 * Whatever sound a small player makes, a step, a splash or a bite, is higher and softer. The game plays such a sound at the place of the
 * player who makes it and doesn't say whose it is, so it is known by its place and its kind.
 */
public final class Voice {

    private static final double HERE = 1e-3;

    private Voice() {
    }

    public static void register(final IEventBus game) {
        game.addListener(PlayLevelSoundEvent.AtPosition.class, Voice::speaks);
    }

    private static void speaks(final PlayLevelSoundEvent.AtPosition e) {
        if (e.getSource() != SoundSource.PLAYERS) return;
        final boolean client = e.getLevel().isClientSide;
        for (final Player p : e.getLevel().players()) {
            // a server has made the sounds of others small before it sent them
            if (p.getScale() >= 1 || client && !p.isLocalPlayer() || p.position().distanceToSqr(e.getPosition()) > HERE * HERE) continue;
            final Numbers n = Settings.of(client);
            e.setNewVolume((float) (e.getNewVolume() * n.loud(p.getScale())));
            e.setNewPitch((float) (e.getNewPitch() * n.pitch(p.getScale())));
            return;
        }
    }
}
