package dev.acemagex.stint.golem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.stint.api.StintRecording;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** What an item says of the recording it names: the recording itself is a file of the server ({@link Shelf}). */
public record Craft(UUID id, ResourceLocation sequence, String maker, int ticks, double score, List<Use> uses) {

    /** So many of an item for each piece. */
    public record Use(ResourceLocation item, int count) {
        static final Codec<Use> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Use::item),
                Codec.INT.fieldOf("count").forGetter(Use::count)).apply(i, Use::new));

        public Component words() {
            return Component.translatable("stint.golem.craft.use", count, BuiltInRegistries.ITEM.get(item).getDescription());
        }
    }

    public static final Codec<Craft> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Craft::id),
            ResourceLocation.CODEC.fieldOf("sequence").forGetter(Craft::sequence),
            Codec.STRING.fieldOf("maker").forGetter(Craft::maker),
            Codec.INT.fieldOf("ticks").forGetter(Craft::ticks),
            Codec.DOUBLE.fieldOf("score").forGetter(Craft::score),
            Use.CODEC.listOf().fieldOf("uses").forGetter(Craft::uses)).apply(i, Craft::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Craft> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    static Craft of(final UUID id, final StintRecording rec, final String maker) {
        return new Craft(id, rec.sequence(), maker, rec.ticks(), rec.scores().values().stream().mapToDouble(Double::doubleValue).average().orElse(1),
                rec.used().stream().map(u -> new Use(u.item(), u.count())).toList());
    }

    /** Its name for a player: a pack's own word for the sequence, else its file's name in letters. */
    public Component name() {
        final String file = sequence.getPath().substring(sequence.getPath().lastIndexOf('/') + 1).replace('_', ' ');
        return Component.translatableWithFallback("stint.craft." + sequence.getNamespace() + "." + sequence.getPath().replace('/', '.'),
                file.isEmpty() ? file : file.substring(0, 1).toUpperCase(Locale.ROOT) + file.substring(1));
    }
}
