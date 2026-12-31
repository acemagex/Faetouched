package dev.acemagex.haftandhelm;

import com.mojang.serialization.Codec;
import dev.acemagex.haftandhelm.api.block.MendingBenchBlock;
import dev.acemagex.haftandhelm.form.HalfSeams;
import dev.acemagex.haftandhelm.make.MadeOf;
import dev.acemagex.haftandhelm.mend.LaidTools;
import dev.acemagex.haftandhelm.mend.MendingBenchEntity;
import dev.acemagex.haftandhelm.wear.FlyingHead;
import dev.acemagex.haftandhelm.wear.Wear;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** All the mod registers: no item and no block, for those are the packs'. */
final class HaftTypes {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, HaftAndHelm.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, HaftAndHelm.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HaftAndHelm.MOD_ID);

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HaftAndHelm.MOD_ID);

    static final DeferredHolder<DataComponentType<?>, DataComponentType<Wear>> WEAR = COMPONENTS.registerComponentType("wear",
            b -> b.persistent(Wear.CODEC).networkSynchronized(Wear.STREAM_CODEC));

    static final DeferredHolder<DataComponentType<?>, DataComponentType<MadeOf>> MADE_OF = COMPONENTS.registerComponentType("made_of",
            b -> b.persistent(MadeOf.CODEC).networkSynchronized(MadeOf.STREAM_CODEC));

    /** What a piece keeps of its last tool beside its own wear: what it can no longer read of that is left out, and the piece stays. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<DataComponentPatch>> BORE = COMPONENTS.registerComponentType("bore",
            b -> b.persistent(DataComponentPatch.CODEC.promotePartial(why -> { })).networkSynchronized(DataComponentPatch.STREAM_CODEC));

    /** What a tool has of its build's components, as they were when it was put together: the file may say otherwise by now. A tool that has none says that too. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<DataComponentPatch>> GIVEN = COMPONENTS.registerComponentType("given",
            b -> b.persistent(DataComponentPatch.CODEC.promotePartial(why -> { })).networkSynchronized(DataComponentPatch.STREAM_CODEC));

    /** Which components of a build were taken off a tool. By their IDs alone: whether the mod of one is there does not matter. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<List<ResourceLocation>>> OFF = COMPONENTS.registerComponentType("off",
            b -> b.persistent(ResourceLocation.CODEC.listOf()).networkSynchronized(ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list())));

    /** Never saved: it holds nothing, and the tool knows by itself what is off it. One made by the game's own hand (a client) puts nothing back. */
    static final DeferredHolder<EntityType<?>, EntityType<FlyingHead>> HEAD = ENTITIES.register("flying_head", () -> EntityType.Builder
            .<FlyingHead>of((type, level) -> new FlyingHead(type, level, (owner, item, place) -> false), MobCategory.MISC)
            .sized(0.35F, 0.35F).clientTrackingRange(6).updateInterval(10).noSave().noSummon().build("flying_head"));

    /** A player's tools on benches: in their save, and still theirs after a death. */
    static final DeferredHolder<AttachmentType<?>, AttachmentType<LaidTools>> LAID = ATTACHMENTS.register("laid_tools",
            () -> AttachmentType.builder(LaidTools::new).serialize(LaidTools.SAVED).copyOnDeath().build());

    /** How often a player has laid a piece on a form or taken one off: what is in their save, a crash did not undo. */
    static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> MOVES = ATTACHMENTS.register("form_moves",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).copyOnDeath().build());

    static final DeferredHolder<DataComponentType<?>, DataComponentType<HalfSeams>> SEAMS = COMPONENTS.registerComponentType("half_seams",
            b -> b.persistent(HalfSeams.CODEC).networkSynchronized(HalfSeams.STREAM_CODEC));

    /** Its blocks are the packs', which join it in {@link #benches}. */
    @SuppressWarnings("DataFlowIssue")
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MendingBenchEntity>> BENCH = BLOCK_ENTITIES.register("mending_bench",
            () -> BlockEntityType.Builder.of(HaftTypes::bench).build(null));

    private HaftTypes() {
    }

    private static MendingBenchEntity bench(final BlockPos pos, final BlockState state) {
        return new MendingBenchEntity(BENCH.get(), pos, state);
    }

    static void register(final IEventBus modBus) {
        COMPONENTS.register(modBus);
        ENTITIES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, HaftTypes::benches);
    }

    private static void benches(final BlockEntityTypeAddBlocksEvent e) {
        final Block[] all = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof MendingBenchBlock).toArray(Block[]::new);
        if (all.length > 0) e.modify(BENCH.get(), all);
    }
}
