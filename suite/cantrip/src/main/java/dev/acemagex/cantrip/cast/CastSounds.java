package dev.acemagex.cantrip.cast;

import dev.acemagex.cantrip.data.Look;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** The sound of a cast: the spell's or its element's own, else one of the game's by how the spell leaves the hand. The
 *  caster's client plays it at the press; the server plays it for everyone else. */
public record CastSounds(SoundEvent sound, float volume, float pitch) {

    public static Optional<CastSounds> of(final Look look, final SpellShape.Kind kind) {
        final Look.Cue cast = look.cue(Look.Moment.CAST);
        return cast.sound().isPresent() ? cast.heard().map(CastSounds::of) : usual(kind);
    }

    public static CastSounds of(final Look.Sound s) {
        return new CastSounds(event(s.id()), s.volume(), s.pitch());
    }

    private static Optional<CastSounds> usual(final SpellShape.Kind kind) {
        return Optional.ofNullable(switch (kind) {
            case BOLT -> new CastSounds(SoundEvents.BLAZE_SHOOT, 0.5F, 1.4F);
            case LINE -> new CastSounds(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.5F, 1.6F);
            case BURST -> new CastSounds(SoundEvents.AMETHYST_CLUSTER_BREAK, 1F, 0.8F);
            case ZONE, POOL -> new CastSounds(SoundEvents.BREWING_STAND_BREW, 1F, 0.8F);
            case SUMMON -> new CastSounds(SoundEvents.EVOKER_CAST_SPELL, 0.7F, 1.2F);
            case BLINK -> new CastSounds(SoundEvents.ENDERMAN_TELEPORT, 0.5F, 1.4F);
            case OTHER -> null;
        });
    }

    /** A sound by its ID; one that only a resource pack has is in no registry, and plays all the same. */
    private static SoundEvent event(final ResourceLocation id) {
        return BuiltInRegistries.SOUND_EVENT.getOptional(id).orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
    }
}
