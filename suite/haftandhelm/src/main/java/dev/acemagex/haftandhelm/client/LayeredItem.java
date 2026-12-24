package dev.acemagex.haftandhelm.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.SimpleUnbakedGeometry;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import org.joml.Vector3f;

/**
 * The model loader {@code haftandhelm:layers}: a flat item of {@code layer0}, {@code layer1} and so on, as the game makes one
 * from {@code item/generated}, except that its layers share their sides ({@link SideCuts}). The game gives each layer sides of
 * its own, so a mark that reaches the tool's edge flickers there. The two broad faces are the same rectangle in every layer
 * already.
 */
final class LayeredItem extends SimpleUnbakedGeometry<LayeredItem> {

    static final IGeometryLoader<LayeredItem> LOADER = (json, context) -> new LayeredItem();

    private static final float FRONT = 8.5F;
    private static final float BACK = 7.5F;
    /** A side stands this far in from the edge, in sixteenths of a block, so that no hairline is left between it and the faces. */
    private static final float IN = 0.007F;

    private LayeredItem() {
    }

    @Override
    protected void addQuads(final IGeometryBakingContext context, final IModelBuilder<?> model, final ModelBaker baker, final Function<Material, TextureAtlasSprite> sprites, final ModelState state) {
        final List<TextureAtlasSprite> layers = new ArrayList<>();
        for (int i = 0; context.hasMaterial("layer" + i); i++) layers.add(sprites.apply(context.getMaterial("layer" + i)));
        // pictures of different sizes meet on the finest one's pixels
        final int width = layers.stream().mapToInt(s -> s.contents().width()).max().orElse(0);
        final int height = layers.stream().mapToInt(s -> s.contents().height()).max().orElse(0);
        final int[][] pixels = new int[width][height];
        for (int i = 0; i < layers.size(); i++) {
            final SpriteContents of = layers.get(i).contents();
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) if (seen(of, x * of.width() / width, y * of.height() / height)) pixels[x][y] |= 1 << i;
            }
        }
        final List<SideCuts.Cut> cuts = SideCuts.of(width, height, (x, y) -> pixels[x][y]);
        for (int i = 0; i < layers.size(); i++) {
            final List<BlockElement> elements = new ArrayList<>();
            elements.add(new BlockElement(new Vector3f(0, 0, BACK), new Vector3f(16, 16, FRONT), Map.of(Direction.SOUTH, face(i, 0, 0, 16, 16), Direction.NORTH, face(i, 16, 0, 0, 16)), null, true));
            for (final SideCuts.Cut cut : cuts) if (cut.shows(i)) elements.add(side(i, cut, 16F / width, 16F / height));
            // by the first layer's sprite for all: by its own, each would round its corners a little differently
            ClientHooks.fixItemModelSeams(elements, layers.getFirst());
            for (final BlockElement element : elements) {
                for (final Map.Entry<Direction, BlockElementFace> e : element.faces.entrySet()) model.addUnculledFace(UnbakedGeometryHelper.bakeElementFace(element, e.getValue(), layers.get(i), e.getKey(), state));
            }
        }
    }

    /** Whether a pixel shows in any frame of its picture. */
    private static boolean seen(final SpriteContents of, final int x, final int y) {
        return of.getUniqueFrames().anyMatch(frame -> !of.isTransparent(frame, x, y));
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
