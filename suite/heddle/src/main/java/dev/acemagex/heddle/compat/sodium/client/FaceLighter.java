package dev.acemagex.heddle.compat.sodium.client;

import dev.acemagex.heddle.api.client.OwnFace;
import java.util.List;
import java.util.function.Predicate;
import net.caffeinemc.mods.sodium.client.model.light.LightMode;
import net.caffeinemc.mods.sodium.client.model.light.LightPipeline;
import net.caffeinemc.mods.sodium.client.model.light.LightPipelineProvider;
import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import org.jetbrains.annotations.Nullable;

/**
 * What Sodium asks for light while a model with faces of its own is drawn. Sodium copies a face before it asks, so that what is ours in
 * it is lost; but it asks for one after the other, in the order in which the model gave them, and so the list is walked beside it.
 * For one thread.
 */
final class FaceLighter extends LightPipelineProvider {

    /** Plants sway where there is more of the sky than this, in sixteenths of a level: in the packs that tell indoors from outdoors by it. */
    private static final int STILL = 13 * 16;

    @Nullable
    private LightPipelineProvider theirs;
    @Nullable
    private Predicate<BlockState> shows;
    private List<BakedQuad> faces = List.of();
    private int next;
    @Nullable
    private BlockState shown;
    private boolean packed;
    private boolean shaded;
    private final LightPipeline smooth = (quad, pos, out, cull, side, shade, enhanced) -> light(LightMode.SMOOTH, quad, pos, out, cull, side, shade, enhanced);
    private final LightPipeline flat = (quad, pos, out, cull, side, shade, enhanced) -> light(LightMode.FLAT, quad, pos, out, cull, side, shade, enhanced);

    FaceLighter() {
        super(null); // its own are never asked
    }

    boolean busy() {
        return theirs != null;
    }

    /** @param shows is told of the block that the next faces show, and of null for the one that stands there; says whether a shader pack is on */
    void begins(final BlockAndTintGetter level, final LightPipelineProvider theirs, final Predicate<BlockState> shows) {
        shaded = level.getShade(Direction.DOWN, true) < 1;
        this.theirs = theirs;
        this.shows = shows;
        faces = List.of();
        next = 0;
        shown = null;
        packed = false;
    }

    /**
     * The next faces that will be asked for.
     *
     * @param side whether they are those of a side: Iris says by itself what those show, just before this
     */
    void comes(final List<BakedQuad> faces, final boolean side) {
        this.faces = faces;
        next = 0;
        if (shown != null && !side) shows.test(null);
        shown = null;
    }

    void ends() {
        if (shown != null) shows.test(null);
        theirs = null;
        shows = null;
        faces = List.of();
        shown = null;
    }

    @Override
    public LightPipeline getLighter(final LightMode mode) {
        return mode == LightMode.SMOOTH ? smooth : flat;
    }

    private void light(final LightMode mode, final ModelQuadView quad, final BlockPos pos, final QuadLightData out, final Direction cull, final Direction side, final boolean shade, final boolean enhanced) {
        final OwnFace face = next < faces.size() && faces.get(next++) instanceof OwnFace f && same(f, quad) ? f : null;
        final BlockState now = face == null ? null : face.shows();
        if (now != shown) {
            packed = shows.test(now);
            shown = now;
        }
        final boolean lit = face != null && face.isLit();
        // the flat one still says how bright a side is by the way it looks. For one within the block it asks that by the face's normal, and
        // Iris, which leaves it to the shader pack, answers only who asks by the direction: a tiny wall would be darkened twice
        theirs.getLighter(lit ? LightMode.FLAT : mode).calculate(quad, pos, out, cull, side, shade, enhanced && (!lit || shaded));
        for (int c = 0; lit && c < OwnFace.CORNERS; c++) {
            out.br[c] *= face.open(c);
            out.lm[c] = face.light(c);
        }
        for (int c = 0; packed && face != null && face.isStill() && c < OwnFace.CORNERS; c++) {
            out.lm[c] = out.lm[c] & 0xFFFF | Math.min(out.lm[c] >>> 16, STILL) << 16;
        }
    }

    /** Another mod may have left one out or put one in: then the walk is lost, and the game's light is taken. */
    private static boolean same(final OwnFace face, final ModelQuadView quad) {
        final int[] v = face.getVertices();
        return v[IQuadTransformer.POSITION] == Float.floatToRawIntBits(quad.sodium$getX(0)) && v[IQuadTransformer.POSITION + 1] == Float.floatToRawIntBits(quad.sodium$getY(0))
                && v[IQuadTransformer.POSITION + 2] == Float.floatToRawIntBits(quad.sodium$getZ(0));
    }
}
