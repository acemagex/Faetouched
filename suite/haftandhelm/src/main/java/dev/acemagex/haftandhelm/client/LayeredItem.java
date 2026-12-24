package dev.acemagex.haftandhelm.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.joml.Vector3f;

/**
 * The model loader {@code haftandhelm:layers}: a flat item of {@code layer0}, {@code layer1} and so on, as the game makes one
 * from {@code item/generated}, except that each pixel is drawn by one layer only: the last that is solid there, and what is half
 * clear above it. The game draws every layer whole, so a mark lies in the tool's own plane and flickers there.
 */
final class LayeredItem implements IUnbakedGeometry<LayeredItem> {

    static final IGeometryLoader<LayeredItem> LOADER = (json, context) -> new LayeredItem();

    private static final float FRONT = 8.5F;
    private static final float BACK = 7.5F;
    /** A side stands this far in from the edge, in sixteenths of a block, so that no hairline is left between it and the faces. */
    private static final float IN = 0.007F;
    /** And a cut piece of a broad face reaches this far under its neighbours, for the same reason. */
    private static final float OVER = 0.01F;

    private LayeredItem() {
    }

    @Override
    public BakedModel bake(final IGeometryBakingContext context, final ModelBaker baker, final Function<Material, TextureAtlasSprite> sprites, final ModelState state, final ItemOverrides overrides) {
        return drawn(context, layers(context, sprites), state, overrides);
    }

    static List<TextureAtlasSprite> layers(final IGeometryBakingContext context, final Function<Material, TextureAtlasSprite> sprites) {
        final List<TextureAtlasSprite> layers = new ArrayList<>();
        for (int i = 0; context.hasMaterial("layer" + i); i++) layers.add(sprites.apply(context.getMaterial("layer" + i)));
        // as the game with a model that names no picture
        if (layers.isEmpty()) layers.add(sprites.apply(context.getMaterial("layer0")));
        return layers;
    }

    /** The item of these layers, the first at the back, held and lit as the context says. */
    static BakedModel drawn(final IGeometryBakingContext context, final List<TextureAtlasSprite> layers, final ModelState state, final ItemOverrides overrides) {
        final RenderTypeGroup types = context.getRenderTypeHint() == null ? RenderTypeGroup.EMPTY : context.getRenderType(context.getRenderTypeHint());
        final IModelBuilder<?> model = IModelBuilder.of(context.useAmbientOcclusion(), context.useBlockLight(), context.isGui3d(), context.getTransforms(), overrides, layers.getFirst(), types);
        // pictures of different sizes meet on the finest one's pixels, if theirs divide them
        final int width = layers.stream().mapToInt(s -> s.contents().width()).max().orElse(0);
        final int height = layers.stream().mapToInt(s -> s.contents().height()).max().orElse(0);
        final int[][] drawn = new int[width][height];
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int seen = 0;
                int solid = 0;
                for (int i = 0; i < layers.size(); i++) {
                    final TextureAtlasSprite layer = layers.get(i);
                    final int u = x * layer.contents().width() / width;
                    final int v = y * layer.contents().height() / height;
                    if (seen(layer.contents(), u, v)) seen |= 1 << i;
                    if (solid(layer, u, v)) solid |= 1 << i;
                }
                drawn[x][y] = FrontCuts.drawn(seen, solid);
            }
        }
        final List<FrontCuts.Piece> pieces = FrontCuts.of(width, height, (x, y) -> drawn[x][y]);
        final List<SideCuts.Cut> cuts = SideCuts.of(width, height, (x, y) -> drawn[x][y]);
        for (int i = 0; i < layers.size(); i++) {
            final List<BlockElement> elements = new ArrayList<>();
            for (final FrontCuts.Piece piece : pieces) if (piece.shows(i)) elements.add(broad(i, piece, 16F / width, 16F / height, layers.get(i).uvShrinkRatio()));
            for (final SideCuts.Cut cut : cuts) if (cut.shows(i)) elements.add(side(i, cut, 16F / width, 16F / height));
            // by the first layer's sprite for all: by its own, each would round its corners a little differently
            ClientHooks.fixItemModelSeams(elements, layers.getFirst());
            for (final BlockElement element : elements) {
                for (final Map.Entry<Direction, BlockElementFace> e : element.faces.entrySet()) model.addUnculledFace(UnbakedGeometryHelper.bakeElementFace(element, e.getValue(), layers.get(i), e.getKey(), state));
            }
        }
        return model.build();
    }

    /** Whether a pixel shows in any frame of its picture. */
    private static boolean seen(final SpriteContents of, final int x, final int y) {
        return of.getUniqueFrames().anyMatch(frame -> !of.isTransparent(frame, x, y));
    }

    /** Whether nothing shows through a pixel in any frame. */
    private static boolean solid(final TextureAtlasSprite of, final int x, final int y) {
        return of.contents().getUniqueFrames().allMatch(frame -> of.getPixelRGBA(frame, x, y) >>> 24 == 255);
    }

    /** One piece of a layer, before and behind. */
    private static BlockElement broad(final int layer, final FrontCuts.Piece piece, final float w, final float h, final float shrink) {
        final float x0 = edge(piece.x0() * w, -OVER, shrink);
        final float x1 = edge(piece.x1() * w, OVER, shrink);
        final float y0 = edge(piece.y0() * h, -OVER, shrink);
        final float y1 = edge(piece.y1() * h, OVER, shrink);
        final float u = middle(x0, x1, shrink);
        final float v = middle(y0, y1, shrink);
        final float du = (x1 - x0) / 2;
        final float dv = (y1 - y0) / 2;
        return new BlockElement(new Vector3f(x0, 16 - y1, BACK), new Vector3f(x1, 16 - y0, FRONT),
            Map.of(Direction.SOUTH, face(layer, u - du, v - dv, u + du, v + dv), Direction.NORTH, face(layer, u + du, v - dv, u - du, v + dv)), null, true);
    }

    /** Where a line of the picture lies on the item: the game draws the picture that much larger than its item, from the middle. */
    private static float edge(final float line, final float by, final float shrink) {
        return Mth.clamp(line + shrink * (line - 8) + by, 0, 16);
    }

    /** The game shrinks each face's part of the picture towards its own middle. With this middle a piece shows what the whole face would. */
    private static float middle(final float from, final float to, final float shrink) {
        return 8 + ((from + to) / 2 - 8) * (1 - shrink);
    }

    private static BlockElement side(final int layer, final SideCuts.Cut cut, final float w, final float h) {
        final int line = cut.line();
        final int from = cut.from();
        final int to = cut.to();
        final BlockElementFace face = cut.way().alongRow() ? face(layer, from * w, line * h, to * w, (line + 1) * h) : face(layer, line * w, from * h, (line + 1) * w, to * h);
        return switch (cut.way()) {
            case UP -> flat(Direction.UP, face, from * w, to * w, 16 - line * h - IN);
            case DOWN -> flat(Direction.DOWN, face, from * w, to * w, 16 - (line + 1) * h + IN);
            case LEFT -> upright(Direction.WEST, face, line * w + IN, 16 - to * h, 16 - from * h);
            case RIGHT -> upright(Direction.EAST, face, (line + 1) * w - IN, 16 - to * h, 16 - from * h);
        };
    }

    private static BlockElement flat(final Direction looks, final BlockElementFace face, final float x0, final float x1, final float y) {
        return new BlockElement(new Vector3f(x0, y, BACK), new Vector3f(x1, y, FRONT), Map.of(looks, face), null, true);
    }

    private static BlockElement upright(final Direction looks, final BlockElementFace face, final float x, final float y0, final float y1) {
        return new BlockElement(new Vector3f(x, y0, BACK), new Vector3f(x, y1, FRONT), Map.of(looks, face), null, true);
    }

    /** Tinted by its layer's number, as the game's own. */
    private static BlockElementFace face(final int layer, final float u0, final float v0, final float u1, final float v1) {
        return new BlockElementFace(null, layer, "layer" + layer, new BlockFaceUV(new float[] {u0, v0, u1, v1}, 0));
    }
}
