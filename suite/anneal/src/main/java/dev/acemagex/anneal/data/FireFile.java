package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Fire;

/**
 * {@code data/<namespace>/anneal/fire/<path>.json}: a hearth's fire and its bellows, named as the hearth's block is
 * ({@code anneal:forge_hearth} reads {@code data/anneal/anneal/fire/forge_hearth.json}; docs/data-formats.md).
 */
public final class FireFile {

    /** Where a hardened piece lies when the file does not say. */
    private static final Fire.Beside BESIDE = new Fire.Beside(900, 850);

    private static final Codec<Fire.Beside> LYING = Strict.object(RecordCodecBuilder.<Fire.Beside>create(i -> i.group(
            Strict.number(0, 10000).fieldOf("steady").forGetter(Fire.Beside::steady),
            Strict.number(1, 72000).fieldOf("soak").forGetter(Fire.Beside::soak)
    ).apply(i, Fire.Beside::new)), "steady", "soak");

    public static final Codec<Fire> CODEC = Strict.object(RecordCodecBuilder.<Fire>create(i -> i.group(
            Strict.number(0, 10000).fieldOf("steady").forGetter(Fire::steady),
            Strict.number(1, 72000).fieldOf("soak").forGetter(Fire::soak),
            Strict.number(0, 5000).fieldOf("pull").forGetter(Fire::pull),
            Strict.number(0, 5000).fieldOf("most").forGetter(Fire::most),
            Strict.number(1, 72000).fieldOf("fade").forGetter(Fire::fade),
            Strict.whole(0, 1200).optionalFieldOf("stroke", 12).forGetter(Fire::stroke),
            LYING.optionalFieldOf("beside", BESIDE).forGetter(Fire::beside),
            Strict.number(0.001, 100).optionalFieldOf("fuel", 1.0).forGetter(Fire::fuel)
    ).apply(i, Fire::new)), "steady", "soak", "pull", "most", "fade", "stroke", "beside", "fuel");

    private FireFile() {
    }
}
