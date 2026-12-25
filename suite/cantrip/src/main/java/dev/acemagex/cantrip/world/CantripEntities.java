package dev.acemagex.cantrip.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.cantrip.Cantrip;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Cantrip's three entities, and the mark on a summon. */
public final class CantripEntities {

    private CantripEntities() {
    }

    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Cantrip.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Cantrip.MOD_ID);

    public static final Supplier<EntityType<SpellBolt>> BOLT = TYPES.register("spell_bolt", () -> EntityType.Builder.<SpellBolt>of(SpellBolt::new, MobCategory.MISC)
            .sized(0.25F, 0.25F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(10).build("cantrip:spell_bolt"));
    public static final Supplier<EntityType<SpellArea>> ZONE = area("spell_zone");
    public static final Supplier<EntityType<SpellArea>> POOL = area("spell_pool");
    /** Where it is each client works out from its caster. */
    public static final Supplier<EntityType<WindUp>> WIND_UP = TYPES.register("wind_up", () -> EntityType.Builder.<WindUp>of(WindUp::new, MobCategory.MISC)
            .sized(0.1F, 0.1F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(Integer.MAX_VALUE).build("cantrip:wind_up"));

    private static Supplier<EntityType<SpellArea>> area(final String name) {
        return TYPES.register(name, () -> EntityType.Builder.<SpellArea>of(SpellArea::new, MobCategory.MISC)
                .sized(0.1F, 0.1F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(Integer.MAX_VALUE).build("cantrip:" + name));
    }

    /** Format 1: {@code { "format": 1, "owner": <uuid> }}. */
    private static final Codec<UUID> OWNER = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("format").forGetter(u -> Optional.of(1)),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(u -> u)).apply(i, (format, owner) -> owner));

    /** {@code cantrip:summon}: whose summon a creature is. Saved only so that one that comes back from a save, where no battle
     *  knows it, is seen to be one and taken away. */
    static final Supplier<AttachmentType<UUID>> SUMMON = ATTACHMENTS.register("summon", () -> AttachmentType.builder(() -> new UUID(0, 0)).serialize(OWNER).build());

    /** {@code cantrip:told}: the words a mind that drives the creature was told, and until when. Saved with it, as they are: one
     *  that was away when its time came is told so as it comes back. */
    static final Supplier<AttachmentType<Map<String, Long>>> TOLD = ATTACHMENTS.register("told",
            () -> AttachmentType.<Map<String, Long>>builder(() -> Map.of()).serialize(Told.CODEC).build());

    public static void register(final IEventBus modBus) {
        TYPES.register(modBus);
        ATTACHMENTS.register(modBus);
    }
}
