package dev.acemagex.dwindle.tiny;

import dev.acemagex.dwindle.body.Settings;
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
        game.addListener(PlayLevelSoundEvent.AtEntity.class, Voice::carries);
    }

    private static void speaks(final PlayLevelSoundEvent.AtPosition e) {
        if (e.getSource() != SoundSource.PLAYERS) return;
        final boolean client = e.getLevel().isClientSide;
        for (final Player p : e.getLevel().players()) {
            // a server has made the sounds of others small before it sent them
            if (p.getScale() >= 1 || client && !p.isLocalPlayer() || p.position().distanceToSqr(e.getPosition()) > HERE * HERE) continue;
            small(e, p);
            return;
        }
    }

    /** A sound that goes along with whoever makes it. A client is told of it when a server has made it small already. */
    private static void carries(final PlayLevelSoundEvent.AtEntity e) {
        if (e.getSource() == SoundSource.PLAYERS && !e.getLevel().isClientSide && e.getEntity() instanceof Player p) small(e, p);
    }

    private static void small(final PlayLevelSoundEvent e, final Player from) {
        e.setNewVolume(loud(from, e.getNewVolume()));
        e.setNewPitch(pitch(from, e.getNewPitch()));
    }

    public static float loud(final Player from, final float own) {
        return from.getScale() >= 1 ? own : (float) (own * Settings.of(from.level().isClientSide).loud(from.getScale()));
    }

    public static float pitch(final Player from, final float own) {
        return from.getScale() >= 1 ? own : (float) (own * Settings.of(from.level().isClientSide).pitch(from.getScale()));
    }
}
