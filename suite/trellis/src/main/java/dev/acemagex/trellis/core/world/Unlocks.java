package dev.acemagex.trellis.core.world;

import com.mojang.serialization.Codec;
import dev.acemagex.heddle.api.PlayerData;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The crossbreeds each player has unlocked, by species ID (the contract's "The species unlock"): kept on the player
 * through death, sent to that player alone.
 */
public final class Unlocks {

    /** Sorted, so the same unlocks are always saved the same way. */
    public static final Codec<Set<String>> CODEC = Codec.STRING.listOf().xmap(Unlocks::of, List::copyOf);
    public static final StreamCodec<ByteBuf, Set<String>> STREAM_CODEC = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).map(Unlocks::of, List::copyOf);

    private static PlayerData<Set<String>> data;

    private Unlocks() {
    }

    static void define() {
        data = PlayerData.builder(CODEC, STREAM_CODEC, () -> of(List.of())).keepOnDeath().register(TrellisRegistry.ATTACHMENTS, "unlocks");
    }

    static Set<String> of(final Collection<String> species) {
        return Collections.unmodifiableSet(new TreeSet<>(species));
    }

    /** Either side: on a client, its own player's. */
    public static Set<String> get(final Player player) {
        return data.get(player);
    }

    /** Adds species to what the player has; nothing is sent when they had them all. */
    public static void add(final ServerPlayer player, final Collection<String> species) {
        data.update(player, had -> {
            final Set<String> all = new TreeSet<>(had);
            all.addAll(species);
            return of(all);
        });
    }
}
