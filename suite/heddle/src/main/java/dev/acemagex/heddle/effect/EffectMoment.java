package dev.acemagex.heddle.effect;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * The moments of a spell an effect file may hold layers for. Each is an effect of its own, under the file's ID and the
 * moment's word: {@code x:firebolt/flight}. Internal.
 */
public enum EffectMoment {
    /** While a spell is wound up, at the hand. */
    CHARGE(true),
    /** As it leaves the hand. */
    RELEASE(false),
    /** While a bolt is on its way, on the bolt; or along a line. */
    FLIGHT(true),
    /** Where it lands. */
    IMPACT(false),
    /** While something lies there: a zone. */
    LINGER(true),
    /** What is left behind: follows a linger by itself, or an impact where the file has no linger. */
    FADE(false);

    private final boolean held;

    EffectMoment(final boolean held) {
        this.held = held;
    }

    /** Whether it lasts until it is stopped, as a rule: a layer with no length then lasts as long. */
    public boolean held() {
        return held;
    }

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<EffectMoment> of(final String word) {
        for (final EffectMoment m : values()) if (m.word().equals(word)) return Optional.of(m);
        return Optional.empty();
    }

    /** Whether the fade follows a moment by itself, in a file that has these: once for a spell, so after its linger where it has one, and else after its impact. */
    public static boolean fadesAfter(final Set<EffectMoment> has, final EffectMoment m) {
        return has.contains(FADE) && m == (has.contains(LINGER) ? LINGER : IMPACT);
    }

    /** An effect ID taken apart: the file's own ID, and the moment its last part names. */
    public record Part(ResourceLocation file, EffectMoment moment) { }

    /** {@code x:firebolt/flight} as the file {@code x:firebolt} and its flight; empty when the last part is no moment's word. */
    public static Optional<Part> split(final ResourceLocation id) {
        final int cut = id.getPath().lastIndexOf('/');
        if (cut < 1) return Optional.empty();
        return of(id.getPath().substring(cut + 1)).map(m -> new Part(id.withPath(id.getPath().substring(0, cut)), m));
    }

    /** The effect ID of this moment of a file. */
    public ResourceLocation in(final ResourceLocation file) {
        return file.withPath(file.getPath() + "/" + word());
    }
}
