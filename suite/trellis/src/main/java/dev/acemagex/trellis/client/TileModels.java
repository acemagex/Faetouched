package dev.acemagex.trellis.client;

import com.mojang.logging.LogUtils;
import com.mojang.math.Transformation;
import dev.acemagex.trellis.client.Looks.Look;
import dev.acemagex.trellis.core.world.SeedBook;
import dev.acemagex.trellis.core.world.TileBlocks;
import dev.acemagex.trellis.core.world.TileEntity;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * Draws a plant by its species and a weed by its type ({@link Looks} says with which files). They are block models, built
 * into the terrain with the soil under them: a plant costs a frame nothing of its own, only the building of its section
 * again when a tile there changes. Species are data the models know nothing of as they are baked, so every model file in
 * the folder is baked, and the block's model finds its own by what the block entity says stands there.
 */
final class TileModels {

    private static final Logger LOG = LogUtils.getLogger();
    private static final FileToIdConverter FILES = FileToIdConverter.json("models/" + Looks.FOLDER);
    /** What a tile is drawn with, found once each time its section is built. */
    private static final ModelProperty<List<BakedModel>> PARTS = new ModelProperty<>();
    private static final IQuadTransformer DROOP = QuadTransformers.applying(new Transformation(null, null, new Vector3f(1, 0.55f, 1), null));

    private TileModels() {
    }

    static void register(final IEventBus modBus) {
        modBus.addListener(ModelEvent.RegisterAdditional.class, TileModels::load);
        modBus.addListener(ModelEvent.ModifyBakingResult.class, TileModels::baked);
        modBus.addListener(RegisterColorHandlersEvent.Block.class, e -> e.register(
                (state, level, pos, tint) -> level == null || pos == null ? GrassColor.getDefaultColor() : BiomeColors.getAverageGrassColor(level, pos),
                TrellisRegistry.GRASS.get()));
        // after the common setup, in which Heddle makes the channel
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(() -> SeedBook.onClient(TileModels::told)));
    }

    private static void load(final ModelEvent.RegisterAdditional e) {
        int n = 0;
        for (final ResourceLocation file : FILES.listMatchingResources(Minecraft.getInstance().getResourceManager()).keySet()) {
            e.register(ModelResourceLocation.standalone(FILES.fileToId(file).withPrefix(Looks.FOLDER + "/")));
            n++;
        }
        LOG.info("Trellis: {} plant, weed and mark models", n);
    }

    private static void baked(final ModelEvent.ModifyBakingResult e) {
        final Map<ResourceLocation, BakedModel> ours = new HashMap<>();
        for (final Map.Entry<ModelResourceLocation, BakedModel> m : e.getModels().entrySet()) {
            if (m.getKey().variant().equals(ModelResourceLocation.STANDALONE_VARIANT) && m.getKey().id().getPath().startsWith(Looks.FOLDER + "/")) ours.put(m.getKey().id(), m.getValue());
        }
        final Shelf shelf = new Shelf(Map.copyOf(ours));
        for (final Block b : List.of(TrellisRegistry.PLANT.get(), TrellisRegistry.WEED.get())) {
            for (final BlockState s : b.getStateDefinition().getPossibleStates()) {
                e.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(s), (at, plain) -> new Tile(plain, shelf));
            }
        }
    }

    /** A species' colour wherever its placeholder is not drawn whole: its seed, and the HUD's chip. */
    static int colour(final String species) {
        return Looks.head(Kinds.now.species.getOrDefault(species, -1));
    }

    /** Which of {@link Looks#HEADS} a species' placeholder has. */
    static int shape(final String species) {
        return Looks.shape(Kinds.now.species.getOrDefault(species, -1));
    }

    static Optional<SeedBook.Pest> pest(final String type) {
        return Optional.ofNullable(Kinds.now.book.pests().get(type));
    }

    static int pestColour(final String type) {
        return Looks.alone(Kinds.now.pests.getOrDefault(type, -1));
    }

    /**
     * The kinds as last sent. Where tiles are already built by what was known before, everything is built again; not as a
     * world is left, when the book is emptied.
     */
    private static void told(final SeedBook book) {
        final Kinds was = Kinds.now;
        if (was.book.equals(book)) return;
        final Kinds next = new Kinds(book);
        final boolean left = book.equals(SeedBook.EMPTY);
        next.asked = left && was.asked;
        Kinds.now = next;
        final Minecraft mc = Minecraft.getInstance();
        if (!left && was.asked && mc.level != null) mc.levelRenderer.allChanged();
    }

    /** Each species', weed type's and pest type's place in the list of all, which its placeholder's colour and shape come from. */
    private static final class Kinds {
        static volatile Kinds now = new Kinds(SeedBook.EMPTY);
        final SeedBook book;
        private final Map<String, Integer> species;
        private final Map<String, Integer> weeds;
        private final Map<String, Integer> pests;
        /** A tile was built by it. */
        volatile boolean asked;

        Kinds(final SeedBook book) {
            this.book = book;
            species = places(book.entries().keySet());
            weeds = places(book.weeds().keySet());
            pests = places(book.pests().keySet());
        }

        private static Map<String, Integer> places(final Set<String> ids) {
            final Map<String, Integer> out = new HashMap<>();
            for (final String id : ids) out.put(id, out.size());
            return out;
        }

        List<Look> looks(final Predicate<ResourceLocation> has, final BlockState s, final String id) {
            asked = true;
            if (s.getBlock() instanceof TileBlocks.Weed) {
                return List.of(Looks.weed(has, id, book.weeds().getOrDefault(id, ""), weeds.getOrDefault(id, -1), s.getValue(TileBlocks.HEALTH)));
            }
            return Looks.plant(has, id, book.get(id).map(k -> k.species().model()).orElse(""), species.getOrDefault(id, -1), new Looks.Plant(s.getValue(TileBlocks.STAGE),
                    s.getValue(TileBlocks.DRY), s.getValue(TileBlocks.POLLINATING), s.getValue(TileBlocks.ENCHANTED), s.getValue(TileBlocks.DEFENDED), s.getValue(TileBlocks.MAGICAL)));
        }
    }

    /** The models of one resource load, and the recoloured ones made of them so far. Sections are built on several threads. */
    private record Shelf(Map<ResourceLocation, BakedModel> models, Map<Look, BakedModel> made) {

        Shelf(final Map<ResourceLocation, BakedModel> models) {
            this(models, new ConcurrentHashMap<>());
        }

        /** Null when its file is missing; a broken one is the game's own "missing model". */
        @Nullable
        BakedModel get(final Look look) {
            final BakedModel plain = models.get(look.model());
            if (plain == null || !look.placeholder() && !look.withered()) return plain;
            return made.computeIfAbsent(look, l -> new Coloured(plain, l));
        }
    }

    /** A plant's or a weed's block: the parts what stands there is drawn with. */
    private static final class Tile extends BakedModelWrapper<BakedModel> {
        private final Shelf shelf;

        Tile(final BakedModel plain, final Shelf shelf) {
            super(plain);
            this.shelf = shelf;
        }

        /** Called on the thread that builds the section, by the game and by Sodium alike, with its own copy of the level. */
        @Override
        public ModelData getModelData(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final ModelData data) {
            final String id = level.getBlockEntity(pos) instanceof TileEntity t ? t.id() : "";
            // asked again where the kinds were sent anew meanwhile: they rebuild only what they see was asked
            Kinds by;
            List<Look> looks;
            do {
                by = Kinds.now;
                looks = by.looks(shelf.models()::containsKey, state, id);
            } while (by != Kinds.now);
            final List<BakedModel> parts = new ArrayList<>();
            for (final Look l : looks) {
                final BakedModel m = shelf.get(l);
                if (m != null) parts.add(m);
            }
            return data.derive().with(PARTS, parts.isEmpty() ? List.of(originalModel) : parts).build();
        }

        private List<BakedModel> parts(final ModelData data) {
            final List<BakedModel> parts = data.get(PARTS);
            return parts == null ? List.of(originalModel) : parts;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource rand, final ModelData data, @Nullable final RenderType type) {
            final List<BakedModel> parts = parts(data);
            if (parts.size() == 1) return parts.get(0).getQuads(state, side, rand, ModelData.EMPTY, type);
            final List<BakedQuad> out = new ArrayList<>();
            for (final BakedModel m : parts) {
                if (type == null || m.getRenderTypes(state, rand, ModelData.EMPTY).contains(type)) out.addAll(m.getQuads(state, side, rand, ModelData.EMPTY, type));
            }
            return out;
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(final BlockState state, final RandomSource rand, final ModelData data) {
            final List<BakedModel> parts = parts(data);
            if (parts.size() == 1) return parts.get(0).getRenderTypes(state, rand, ModelData.EMPTY);
            return ChunkRenderTypeSet.union(parts.stream().map(m -> m.getRenderTypes(state, rand, ModelData.EMPTY)).toList());
        }

        /** As the plant's own file says, not the block's. */
        @Override
        public TriState useAmbientOcclusion(final BlockState state, final ModelData data, final RenderType type) {
            return parts(data).get(0).useAmbientOcclusion(state, ModelData.EMPTY, type);
        }

        @Override
        public TextureAtlasSprite getParticleIcon(final ModelData data) {
            return parts(data).get(0).getParticleIcon(ModelData.EMPTY);
        }
    }

    /** A model with a placeholder's colours, withered or both, made once for each look. */
    private static final class Coloured extends BakedModelWrapper<BakedModel> {
        private final List<List<BakedQuad>> bySide = new ArrayList<>();

        Coloured(final BakedModel plain, final Look look) {
            super(plain);
            final List<Direction> sides = new ArrayList<>(Arrays.asList(Direction.values()));
            sides.add(null);
            for (final Direction side : sides) {
                final List<BakedQuad> out = new ArrayList<>();
                for (final BakedQuad q : plain.getQuads(null, side, RandomSource.create(42), ModelData.EMPTY, null)) out.add(coloured(q, look));
                bySide.add(List.copyOf(out));
            }
        }

        private static BakedQuad coloured(final BakedQuad q, final Look look) {
            int rgb = look.placeholder() && q.getTintIndex() == 0 ? look.leaf() : look.placeholder() && q.getTintIndex() == 1 ? look.head() : 0xFFFFFF;
            if (look.withered()) rgb = Looks.withered(rgb);
            BakedQuad made = QuadTransformers.applyingColor(0xFF000000 | rgb).process(q);
            if (look.withered()) made = DROOP.process(made);
            return new BakedQuad(made.getVertices(), look.placeholder() ? -1 : q.getTintIndex(), q.getDirection(), q.getSprite(), q.isShade(), q.hasAmbientOcclusion());
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource rand, final ModelData data, @Nullable final RenderType type) {
            return bySide.get(side == null ? Direction.values().length : side.ordinal());
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource rand) {
            return getQuads(state, side, rand, ModelData.EMPTY, null);
        }
    }
}
