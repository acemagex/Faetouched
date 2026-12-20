package dev.acemagex.trellis.core.world;

import com.mojang.serialization.Codec;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.Kinds;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import java.util.Locale;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Everything Trellis registers: the six tile blocks, their block entity, the tool and the seed, components, the pests. */
public final class TrellisRegistry {

    private TrellisRegistry() {
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Trellis.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Trellis.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Trellis.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Trellis.MOD_ID);
    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Trellis.MOD_ID);

    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Trellis.MOD_ID);

    private static BlockBehaviour.Properties tile(final MapColor colour, final SoundType sound, final boolean solid) {
        // held tiles are broken by no player (the break event is cancelled); after the stint a rock or obstacle wants
        // its tool, soil a shovel's worth, plants and grass break at once
        final BlockBehaviour.Properties p = BlockBehaviour.Properties.of().mapColor(colour).sound(sound).strength(solid ? 1.5f : 0.6f)
                .pushReaction(PushReaction.NORMAL);
        return solid ? p : p.noCollission().noOcclusion().instabreak();
    }

    public static final DeferredBlock<TileBlocks.Soil> SOIL = BLOCKS.register("soil",
            () -> new TileBlocks.Soil(BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).sound(SoundType.GRAVEL).strength(0.6f)));
    public static final DeferredBlock<TileBlocks.Rock> ROCK = BLOCKS.register("rock",
            () -> new TileBlocks.Rock(tile(MapColor.STONE, SoundType.STONE, true).noOcclusion()));
    public static final DeferredBlock<TileBlocks.Grass> GRASS = BLOCKS.register("grass",
            () -> new TileBlocks.Grass(tile(MapColor.PLANT, SoundType.GRASS, false).replaceable()));
    public static final DeferredBlock<TileBlocks.Weed> WEED = BLOCKS.register("weed",
            () -> new TileBlocks.Weed(tile(MapColor.PLANT, SoundType.GRASS, false)));
    public static final DeferredBlock<TileBlocks.Plant> PLANT = BLOCKS.register("plant",
            () -> new TileBlocks.Plant(tile(MapColor.PLANT, SoundType.CROP, false)));
    public static final DeferredBlock<TileBlocks.Obstacle> OBSTACLE = BLOCKS.register("obstacle",
            () -> new TileBlocks.Obstacle(tile(MapColor.WOOD, SoundType.WOOD, true).noOcclusion()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileEntity>> TILE_ENTITY = BLOCK_ENTITIES.register("tile",
            () -> BlockEntityType.Builder.of(TileEntity::new, WEED.get(), PLANT.get()).build(null));

    /** The gardening tool's mode. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Mode>> MODE = COMPONENTS.registerComponentType("mode",
            b -> b.persistent(Codec.STRING.xmap(s -> {
                final Mode m = Kinds.parse(Mode.class, s);
                return m == null ? Mode.MATTOCK : m;
            }, m -> m.name().toLowerCase(Locale.ROOT))).networkSynchronized(ByteBufCodecs.VAR_INT.map(i -> Mode.values()[Math.floorMod(i, Mode.values().length)], Mode::ordinal)));
    /** A seed's species, by its data ID. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SPECIES = COMPONENTS.registerComponentType("species",
            b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static final DeferredItem<GardeningTool> GARDENING_TOOL = ITEMS.register("gardening_tool",
            () -> new GardeningTool(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SEED = ITEMS.register("seed", () -> new SeedItem(new Item.Properties()));
    public static final DeferredItem<BlockItem> ROCK_ITEM = ITEMS.registerSimpleBlockItem("rock", ROCK);
    public static final DeferredItem<BlockItem> OBSTACLE_ITEM = ITEMS.registerSimpleBlockItem("obstacle", OBSTACLE);

    // never saved with their chunk, so an unload removes them: their garden makes them again from what its rules keep
    public static final DeferredHolder<EntityType<?>, EntityType<PestEntity.Walking>> WALKING_PEST = ENTITIES.register("walking_pest",
            () -> EntityType.Builder.<PestEntity.Walking>of(PestEntity.Walking::new, MobCategory.MISC).sized(0.5f, 0.4f).clientTrackingRange(8).noSave().build("walking_pest"));
    public static final DeferredHolder<EntityType<?>, EntityType<PestEntity.Flying>> FLYING_PEST = ENTITIES.register("flying_pest",
            () -> EntityType.Builder.<PestEntity.Flying>of(PestEntity.Flying::new, MobCategory.MISC).sized(0.5f, 0.4f).clientTrackingRange(8).noSave().build("flying_pest"));
    public static final DeferredHolder<EntityType<?>, EntityType<PestEntity.Burrowing>> BURROWING_PEST = ENTITIES.register("burrowing_pest",
            () -> EntityType.Builder.<PestEntity.Burrowing>of(PestEntity.Burrowing::new, MobCategory.MISC).sized(0.5f, 0.4f).clientTrackingRange(8).noSave().build("burrowing_pest"));

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        Unlocks.define();
        ATTACHMENTS.register(modBus);
    }

    /** Is this block one of Trellis's tiles. */
    public static boolean isTile(final Block b) {
        return b instanceof TileBlocks.TileBlock;
    }
}
