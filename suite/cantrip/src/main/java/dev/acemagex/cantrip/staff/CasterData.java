package dev.acemagex.cantrip.staff;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.cantrip.engine.Loadout;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code cantrip:caster}, what a player holds of magic [contract 3.10], kept through death. The charges are the staff's.
 *
 * @param known         the cuts they have learned
 * @param staff         the staff they are attuned to, by its ID, wherever it is
 * @param selected      the face the staff's own use casts, 0 to 3
 * @param recoveryUntil when they may cast again, on their own clock
 * @param combatUntil   when they are out of combat, on their own clock
 */
public record CasterData(Set<ResourceLocation> known, Optional<UUID> staff, int selected, long recoveryUntil, long combatUntil) {

    public static final CasterData EMPTY = new CasterData(Set.of(), Optional.empty(), 0, 0, 0);

    public CasterData {
        known = Collections.unmodifiableSet(new TreeSet<>(known));
    }

    public CasterData withStaff(final UUID next) {
        return new CasterData(known, Optional.of(next), selected, recoveryUntil, combatUntil);
    }

    public CasterData withKnown(final Set<ResourceLocation> next) {
        return new CasterData(next, staff, selected, recoveryUntil, combatUntil);
    }

    public CasterData withSelected(final int next) {
        return new CasterData(known, staff, Math.floorMod(next, Loadout.FACES), recoveryUntil, combatUntil);
    }

    public CasterData withTempo(final long recovery, final long combat) {
        return new CasterData(known, staff, selected, recovery, combat);
    }

    public static final Codec<CasterData> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("known", List.of()).forGetter(c -> List.copyOf(c.known())),
            UUIDUtil.CODEC.optionalFieldOf("staff").forGetter(CasterData::staff),
            Codec.intRange(0, Loadout.FACES - 1).optionalFieldOf("selected", 0).forGetter(CasterData::selected),
            Codec.LONG.optionalFieldOf("recovery_until", 0L).forGetter(CasterData::recoveryUntil),
            Codec.LONG.optionalFieldOf("combat_until", 0L).forGetter(CasterData::combatUntil)).apply(i,
                    (known, staff, selected, recovery, combat) -> new CasterData(new TreeSet<>(known), staff, selected, recovery, combat)));

    public static final StreamCodec<RegistryFriendlyByteBuf, CasterData> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);
}
