package dev.acemagex.dwindle.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.rules.Num;
import dev.acemagex.heddle.api.PlayerData;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * What is kept of a player whom Dwindle made small: how small, where last there was room for a normal body, and where they shrank. A
 * player of normal size has {@link #BIG}. Nothing of it stands in the game's own attributes, so without the mod everybody is big.
 *
 * @param size the factor of ours alone, whatever else acts on the player
 */
public record Small(double size, Optional<Place> newest, Optional<Place> shrank) {

    public static final Small BIG = new Small(1, Optional.empty(), Optional.empty());

    /** A place for a normal body's feet. */
    public record Place(ResourceKey<Level> dimension, Vec3 at) {
        static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Place::dimension),
                Vec3.CODEC.fieldOf("at").forGetter(Place::at)).apply(i, Place::new));
    }

    static final Codec<Small> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(Num.SIZE.least(), 1).fieldOf("size").forGetter(Small::size),
            Place.CODEC.optionalFieldOf("newest").forGetter(Small::newest),
            Place.CODEC.optionalFieldOf("shrank").forGetter(Small::shrank)).apply(i, Small::new));

    /** A player's own computer has no use for the places. */
    private static final StreamCodec<RegistryFriendlyByteBuf, Small> SENT = StreamCodec.of((b, s) -> b.writeDouble(s.size()), b -> new Small(b.readDouble(), Optional.empty(), Optional.empty()));

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Dwindle.MOD_ID);
    public static final PlayerData<Small> OF = PlayerData.builder(CODEC, SENT, () -> BIG).format(1).register(ATTACHMENTS, "small");

    public boolean isSmall() {
        return size < 1;
    }

    Small withSize(final double other) {
        return new Small(other, newest, shrank);
    }

    public Small withNewest(final Place place) {
        return new Small(size, Optional.of(place), shrank);
    }
}
