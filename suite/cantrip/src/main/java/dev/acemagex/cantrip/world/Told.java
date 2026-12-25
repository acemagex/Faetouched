package dev.acemagex.cantrip.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The words a {@link Driver} was told of one creature, each with the game time at which it is taken back. */
final class Told {

    /** The longest a word is told, in ticks. */
    static final int LONGEST = 1200;

    /** Format 1: {@code { "format": 1, "words": { <word>: <game time> } }}. */
    static final Codec<Map<String, Long>> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("format").forGetter(m -> Optional.of(1)),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("words").forGetter(m -> m)).apply(i, (format, words) -> words));

    private Told() {
    }

    /** With this word told until then, or for longer where it is already. */
    static Map<String, Long> with(final Map<String, Long> was, final String word, final long until) {
        final Map<String, Long> now = new HashMap<>(was);
        now.merge(word, until, Math::max);
        return Map.copyOf(now);
    }

    /** Whose time is up. One further off than any is told for comes from a world with another clock. */
    static List<String> over(final Map<String, Long> words, final long now) {
        return words.entrySet().stream().filter(w -> w.getValue() <= now || w.getValue() > now + LONGEST).map(Map.Entry::getKey).sorted().toList();
    }

    static Map<String, Long> without(final Map<String, Long> was, final List<String> words) {
        final Map<String, Long> now = new HashMap<>(was);
        now.keySet().removeAll(words);
        return Map.copyOf(now);
    }
}
