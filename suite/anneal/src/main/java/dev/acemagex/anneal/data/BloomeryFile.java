package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Bloomery;

/**
 * {@code data/<namespace>/anneal/bloomery/<path>.json}: a furnace's fire and its bellows, named as the furnace's block is
 * ({@code anneal:bloomery} reads {@code data/anneal/anneal/bloomery/bloomery.json}; docs/data-formats.md).
 */
public final class BloomeryFile {

    public static final Codec<Bloomery> CODEC = Strict.object(RecordCodecBuilder.<Bloomery>create(i -> i.group(
            Strict.number(0, 10000).fieldOf("steady").forGetter(Bloomery::steady),
            Strict.number(0, 5000).optionalFieldOf("wander", 0.0).forGetter(Bloomery::wander),
            Strict.number(0, 5000).optionalFieldOf("drift", 0.0).forGetter(Bloomery::drift),
            Strict.number(0, 5000).fieldOf("pull").forGetter(Bloomery::pull),
            Strict.number(0, 5000).fieldOf("most").forGetter(Bloomery::most),
            Strict.number(1, 72000).fieldOf("fade").forGetter(Bloomery::fade),
            Strict.whole(0, 1200).optionalFieldOf("stroke", 12).forGetter(Bloomery::stroke),
            Strict.number(0, 5000).optionalFieldOf("sink", 0.0).forGetter(Bloomery::sink),
            Strict.whole(1, 16).fieldOf("layers").forGetter(Bloomery::layers),
            Strict.whole(0, 72000).fieldOf("rest").forGetter(Bloomery::rest),
            Strict.number(0.001, 100).optionalFieldOf("fuel", 1.0).forGetter(Bloomery::fuel)
    ).apply(i, Bloomery::new)), "steady", "wander", "drift", "pull", "most", "fade", "stroke", "sink", "layers", "rest", "fuel");

    private BloomeryFile() {
    }
}
