package dev.acemagex.cantrip.data;

import io.netty.buffer.ByteBuf;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ByIdMap;
import org.jetbrains.annotations.Nullable;

/**
 * How a spell or an element looks and sounds ({@code look}, 0.9.0): for each moment a sound and an effect, each left out
 * where it has none of its own. What a spell shows is its own, then its first element's, then what every spell delivered
 * as it is shows ({@link #of}).
 *
 * @param item what a bolt is drawn as in place of its spell's cut gem; {@link #NOTHING} for nothing
 */
public record Look(Map<Moment, Cue> cues, Optional<ResourceLocation> item) {

    /** As it leaves the hand; on its way; where it lands; while a zone lies; when it breaks a creature; while it is wound up;
     *  while a pool lies. */
    public enum Moment {
        CAST("release"), TRAVEL("flight"), HIT("impact"), ZONE("linger"), BREAK(null), CHARGE("charge"), POOL("linger");

        /** Heddle's word for it in an effect file that holds a spell's moments; none for a break, which is no part of the cast. */
        private final @Nullable String part;

        Moment(final @Nullable String part) {
            this.part = part;
        }

        /** This moment of a whole effect (`"look": { "effect" }`, 0.14.0), where such a one has it. */
        Optional<ResourceLocation> of(final ResourceLocation whole) {
            return Optional.ofNullable(part).map(p -> whole.equals(NOTHING) ? NOTHING : whole.withSuffix("/" + p));
        }

        static final StreamCodec<ByteBuf, Moment> CODEC = ByteBufCodecs.idMapper(ByIdMap.continuous(Moment::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Moment::ordinal);

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A sound of the game's, a mod's or a resource pack's. */
    public record Sound(ResourceLocation id, float volume, float pitch) {
        static final StreamCodec<ByteBuf, Sound> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Sound::id, ByteBufCodecs.FLOAT, Sound::volume, ByteBufCodecs.FLOAT, Sound::pitch, Sound::new);
    }

    /** @param effect a Heddle effect: a client's file, {@code assets/<namespace>/heddle_effects/<path>.json} */
    public record Cue(Optional<Sound> sound, Optional<ResourceLocation> effect) {
        public static final Cue NONE = new Cue(Optional.empty(), Optional.empty());
        static final StreamCodec<ByteBuf, Cue> CODEC = StreamCodec.composite(ByteBufCodecs.optional(Sound.CODEC), Cue::sound,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Cue::effect, Cue::new);

        Cue or(final Cue other) {
            return new Cue(sound.or(other::sound), effect.or(other::effect));
        }

        /** The sound to make, if any: none for one that was named {@link #NOTHING}. */
        public Optional<Sound> heard() {
            return sound.filter(s -> !s.id().equals(NOTHING));
        }

        /** The effect to play, if any: none for one that was named {@link #NOTHING}. */
        public Optional<ResourceLocation> seen() {
            return effect.filter(e -> !e.equals(NOTHING));
        }
    }

    /** What a file writes for a sound or an effect to have none, whatever its element or its delivery would give it. */
    public static final ResourceLocation NOTHING = ResourceLocation.fromNamespaceAndPath("cantrip", "none");
    public static final Look NONE = new Look(Map.of(), Optional.empty());

    public Look {
        cues = Map.copyOf(cues);
    }

    public Cue cue(final Moment at) {
        return cues.getOrDefault(at, Cue.NONE);
    }

    /** This look, and another's wherever it says nothing: each moment's sound and effect by itself. */
    public Look or(final Look other) {
        final Map<Moment, Cue> out = new EnumMap<>(Moment.class);
        for (final Moment m : Moment.values()) {
            final Cue c = cue(m).or(other.cue(m));
            if (!c.equals(Cue.NONE)) out.put(m, c);
        }
        return new Look(out, item.or(other::item));
    }

    /** A spell's: its own, then its first element's, as its colour is. */
    public static Look of(final Definitions d, final Defs.Spell s) {
        return s.damageTypes().isEmpty() ? s.look() : s.look().or(element(d, s.damageTypes().get(0)));
    }

    /** What a record's spell shows; none for a deed of no spell's. */
    public static Look of(final Definitions d, final Optional<ResourceLocation> spell) {
        return spell.map(d.spells()::get).map(s -> of(d, s)).orElse(NONE);
    }

    /** What shows a break: the spell's own, then the element's whose hit it was, which need not be the spell's first. */
    public static Cue ofBreak(final Definitions d, final Optional<ResourceLocation> spell, final ResourceLocation element) {
        return spell.map(d.spells()::get).map(Defs.Spell::look).orElse(NONE).or(element(d, element)).cue(Moment.BREAK);
    }

    private static Look element(final Definitions d, final ResourceLocation id) {
        return Optional.ofNullable(d.elements().get(id)).map(Defs.Element::look).orElse(NONE);
    }

    public static final StreamCodec<ByteBuf, Look> CODEC = StreamCodec.composite(ByteBufCodecs.map(HashMap::new, Moment.CODEC, Cue.CODEC), l -> new HashMap<>(l.cues()),
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Look::item, Look::new);
}
