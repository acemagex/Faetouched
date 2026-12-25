package dev.acemagex.cantrip.client;

import dev.acemagex.cantrip.cast.CastSounds;
import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.world.Shows;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** A bolt's or a zone's own look on this client: an effect and a sound that stay with the entity and end with it. */
final class Follows {

    private Follows() {
    }

    static void follow(final Entity of, final Look.Cue cue, final int colour, final double scale) {
        cue.seen().ifPresent(e -> HeddleClientApi.effects().start(Shows.on(of, e, scale, colour)));
        cue.heard().map(CastSounds::of).ifPresent(s -> Minecraft.getInstance().getSoundManager().play(
                new EntityBoundSoundInstance(s.sound(), SoundSource.PLAYERS, s.volume(), s.pitch(), of, of.level().random.nextLong())));
    }
}
