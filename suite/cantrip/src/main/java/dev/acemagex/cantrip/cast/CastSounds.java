package dev.acemagex.cantrip.cast;

import java.util.Optional;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** The sound of a cast, by how the spell leaves the hand: the game's own, until a spell names its own. The caster's client
 *  plays it at the press; the server plays it for everyone else. */
public record CastSounds(SoundEvent sound, float volume, float pitch) {

    public static Optional<CastSounds> of(final SpellShape.Kind kind) {
        return Optional.ofNullable(switch (kind) {
            case BOLT -> new CastSounds(SoundEvents.BLAZE_SHOOT, 0.5F, 1.4F);
            case LINE -> new CastSounds(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.5F, 1.6F);
            case BURST -> new CastSounds(SoundEvents.AMETHYST_CLUSTER_BREAK, 1F, 0.8F);
            case ZONE -> new CastSounds(SoundEvents.BREWING_STAND_BREW, 1F, 0.8F);
            case SUMMON -> new CastSounds(SoundEvents.EVOKER_CAST_SPELL, 0.7F, 1.2F);
            case BLINK -> new CastSounds(SoundEvents.ENDERMAN_TELEPORT, 0.5F, 1.4F);
            case OTHER -> null;
        });
    }
}
