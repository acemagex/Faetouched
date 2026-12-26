package dev.acemagex.haftandhelm.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Piece;
import dev.acemagex.haftandhelm.data.Symptoms;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.make.MadeOf;
import dev.acemagex.haftandhelm.make.Making;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.haftandhelm.wear.Wearing;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The model loader {@code haftandhelm:pieces}: a tool drawn from the pieces it was put together from, each by its look, which is
 * the flat model {@code haftandhelm/piece/<path>} of the same name as its piece file. A tool that was never put together, or
 * that has a piece with no look, is drawn as this model's own textures and overrides say.
 */
final class PiecesItem implements IUnbakedGeometry<PiecesItem> {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String LOOKS = "haftandhelm/piece/";
    /** Tools drawn in one place, each with a few states behind it. Past this many it starts anew. */
    private static final int KNOWN = 512;

    /** What a tool's stack is asked for. */
    record Asked(Wearing wearing, Making making, Supplier<Catalog> catalog) { }

    private final Asked asked;
    private final List<String> draws;

    private PiecesItem(final Asked asked, final List<String> draws) {
        this.asked = asked;
        this.draws = draws;
    }

    /** {@code draws} names the places whose pieces are drawn, from the back to the front. */
    static IGeometryLoader<PiecesItem> loader(final Asked asked) {
        return (json, context) -> new PiecesItem(asked, draws(json));
    }

    private static List<String> draws(final JsonObject json) {
        final List<String> out = new ArrayList<>();
        GsonHelper.getAsJsonArray(json, "draws").forEach(e -> out.add(GsonHelper.convertToString(e, "a place in draws")));
        if (out.isEmpty() || Set.copyOf(out).size() < out.size()) throw new JsonParseException("draws: each place once, and at least one, not " + out);
        return List.copyOf(out);
    }

    /** The looks there are. No other model names them, so the game has to be told to load them. */
    static Stream<ModelResourceLocation> looks(final ResourceManager resources) {
        final FileToIdConverter files = new FileToIdConverter("models/haftandhelm/piece", ".json");
        return files.listMatchingResources(resources).keySet().stream().map(files::fileToId).map(PiecesItem::look);
    }

    private static ModelResourceLocation look(final ResourceLocation piece) {
        return ModelResourceLocation.standalone(piece.withPrefix(LOOKS));
    }

    @Override
    public BakedModel bake(final IGeometryBakingContext context, final ModelBaker baker, final Function<Material, TextureAtlasSprite> sprites, final ModelState state, final ItemOverrides overrides) {
        return LayeredItem.drawn(context, LayeredItem.layers(context, sprites), state,
                new Pick(asked, draws, overrides, layers -> LayeredItem.drawn(context, layers, state, ItemOverrides.EMPTY)));
    }

    /** Asked for the model of a stack each time one is drawn. */
    private static final class Pick extends ItemOverrides {

        /**
         * All that a tool's look comes from. By identity: a stack's components are replaced and never changed, and to compare
         * every piece of every tool in each frame would cost more than drawing them.
         */
        private record Key(Catalog catalog, Object tags, MadeOf made, Wear wear) {
            @Override
            public boolean equals(final Object o) {
                return o instanceof Key k && catalog == k.catalog && tags == k.tags && made == k.made && wear == k.wear;
            }

            @Override
            public int hashCode() {
                return 31 * (31 * System.identityHashCode(catalog) + System.identityHashCode(made)) + System.identityHashCode(wear);
            }
        }

        private final Asked asked;
        private final List<String> draws;
        private final ItemOverrides plain;
        private final Function<List<TextureAtlasSprite>, BakedModel> bake;
        private final Map<Key, Optional<BakedModel>> known = new ConcurrentHashMap<>();
        private final Map<List<TextureAtlasSprite>, BakedModel> models = new ConcurrentHashMap<>();
        private final Set<ResourceLocation> told = ConcurrentHashMap.newKeySet();

        Pick(final Asked asked, final List<String> draws, final ItemOverrides plain, final Function<List<TextureAtlasSprite>, BakedModel> bake) {
            this.asked = asked;
            this.draws = draws;
            this.plain = plain;
            this.bake = bake;
        }

        @Override
        @Nullable
        public BakedModel resolve(final BakedModel model, final ItemStack stack, @Nullable final ClientLevel level, @Nullable final LivingEntity who, final int seed) {
            final MadeOf made = asked.wearing().madeOf(stack);
            if (!made.isEmpty()) {
                final Catalog now = asked.catalog().get();
                final Key key = new Key(now, MadeOf.tags(), made, asked.wearing().wearOf(stack));
                Optional<BakedModel> drawn = known.get(key);
                if (drawn == null) {
                    if (known.size() >= KNOWN) known.clear();
                    known.put(key, drawn = layers(stack, now, level, who, seed).map(layers -> models.computeIfAbsent(layers, bake)));
                }
                if (drawn.isPresent()) return drawn.get();
            }
            return plain.resolve(model, stack, level, who, seed);
        }

        /** The pictures of its pieces, from the back to the front; nothing where one of them has none. */
        private Optional<List<TextureAtlasSprite>> layers(final ItemStack stack, final Catalog now, @Nullable final ClientLevel level, @Nullable final LivingEntity who, final int seed) {
            final Tool tool = asked.wearing().toolOf(stack, now).orElse(null);
            final MadeOf made = asked.wearing().madeOf(stack);
            if (tool == null || made.unread()) return Optional.empty();
            final Set<String> gone = Symptoms.gone(tool, asked.wearing().wearOf(stack));
            final List<ItemStack> pieces = asked.making().apart(now, stack);
            final ModelManager all = Minecraft.getInstance().getModelManager();
            final List<TextureAtlasSprite> out = new ArrayList<>();
            for (final String place : draws) {
                for (int i = 0; i < pieces.size(); i++) {
                    if (!made.pieces().get(i).place().equals(place) || gone.contains(place)) continue;
                    final Piece file = now.pieceOf(pieces.get(i)).orElse(null);
                    if (file == null) return Optional.empty();
                    final BakedModel look = all.getModel(look(file.id()));
                    final BakedModel worn = look.getOverrides().resolve(look, pieces.get(i), level, who, seed);
                    final List<TextureAtlasSprite> its = look == all.getMissingModel() ? List.of()
                            : (worn == null ? look : worn).getQuads(null, null, RandomSource.create(42)).stream().map(BakedQuad::getSprite).distinct().toList();
                    if (its.isEmpty()) {                                                   // so is one that cannot be read: the game's stand-in for it has sides alone
                        if (told.add(file.id())) LOG.warn("No look for the piece {}: a tool with it is drawn whole. Its look is the model {}, which is missing or cannot be read", file.id(), file.id().withPrefix(LOOKS));
                        return Optional.empty();
                    }
                    its.stream().filter(s -> !out.contains(s)).forEach(out::add);
                }
            }
            return out.isEmpty() ? Optional.empty() : Optional.of(List.copyOf(out));
        }
    }
}
