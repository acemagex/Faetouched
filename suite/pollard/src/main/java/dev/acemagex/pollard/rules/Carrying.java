package dev.acemagex.pollard.rules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.Set;

/**
 * How a trimmed log is moved by hand, as the data map {@code pollard:carrying} says: a short one goes on a shoulder, a longer
 * one is pulled along the ground by one end.
 *
 * @param longest how many blocks long a log may be to go on a shoulder
 */
public record Carrying(int longest, Load shoulder, Load drag) {

    /**
     * What a load costs whoever moves it.
     *
     * @param slows the share of their speed that each log's worth of wood takes
     * @param least the share they always keep
     */
    public record Load(double slows, double least) {
        private static final Codec<Load> CODEC = Keys.strict(Set.of("slows", "least"), RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0, 1).fieldOf("slows").forGetter(Load::slows),
                Codec.doubleRange(0.05, 1).fieldOf("least").forGetter(Load::least)).apply(i, Load::new)));

        /** The share of their speed that is left to whoever moves this log. */
        public double speed(final Timber log) {
            return Math.max(least, 1 - slows * Arrays.stream(log.voxels(b -> true)).sum() / WoodShare.LOG);
        }
    }

    public static final Codec<Carrying> CODEC = Keys.strict(Set.of("shoulder_length", "shoulder", "drag"), RecordCodecBuilder.create(i -> i.group(
            Keys.whole(0, TreeRules.TALLEST).fieldOf("shoulder_length").forGetter(Carrying::longest),
            Load.CODEC.fieldOf("shoulder").forGetter(Carrying::shoulder),
            Load.CODEC.fieldOf("drag").forGetter(Carrying::drag)).apply(i, Carrying::new)));

    public boolean shoulders(final Timber log) {
        return log.length() <= longest;
    }

    public Load load(final Timber log) {
        return shoulders(log) ? shoulder : drag;
    }
}
