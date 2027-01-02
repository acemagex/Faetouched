package dev.acemagex.heddle.compat.sodium.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.OwnFace;
import dev.acemagex.heddle.client.FaceHook;
import dev.acemagex.heddle.client.MaterialHook;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.List;
import java.util.function.Supplier;
import net.caffeinemc.mods.sodium.client.model.light.LightPipelineProvider;
import net.caffeinemc.mods.sodium.client.render.frapi.render.AbstractBlockRenderContext;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Heddle's Sodium hook (suite/heddle/docs/own-faces.md). Sodium gives a face the stronger of its own light and the
 * block's, so no model can make one darker than its block. While a model of ours is drawn, ours stands in for what Sodium
 * asks for light, and is taken out again after it. Each thread that builds terrain has its own.
 */
public final class SodiumFaces implements FaceHook {

    private static final Logger LOG = LogUtils.getLogger();
    private static final VarHandle LIGHTERS;
    private static final ThreadLocal<FaceLighter> OURS = ThreadLocal.withInitial(FaceLighter::new);
    /** Sodium is another than this was built for: the faces are plain ones from then on. */
    private static volatile boolean broken;

    static {
        try {
            LIGHTERS = MethodHandles.privateLookupIn(AbstractBlockRenderContext.class, MethodHandles.lookup()).findVarHandle(AbstractBlockRenderContext.class, "lighters", LightPipelineProvider.class);
        } catch (final ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @Override
    public BakedModel with(final BakedModel model, final MaterialHook materials) {
        return new Lit(model, materials);
    }

    private static final class Lit extends BakedModelWrapper<BakedModel> implements FabricBakedModel {
        private final MaterialHook materials;

        Lit(final BakedModel model, final MaterialHook materials) {
            super(model);
            this.materials = materials;
        }

        @Override
        public boolean isVanillaAdapter() {
            return true;
        }

        /** Called once for each kind of drawing that the model has. */
        @Override
        public void emitBlockQuads(final BlockAndTintGetter level, final BlockState state, final BlockPos pos, final Supplier<RandomSource> random, final RenderContext to) {
            final FaceLighter ours = OURS.get();
            if (broken || ours.busy() || !(to instanceof AbstractBlockRenderContext context)) {
                FabricBakedModel.super.emitBlockQuads(level, state, pos, random, to);
                return;
            }
            final LightPipelineProvider theirs = (LightPipelineProvider) LIGHTERS.get(context);
            ours.begins(level, theirs, shows -> materials.show(context, shows));
            LIGHTERS.set(context, ours);
            try {
                context.bufferDefaultModel(this, state);
            } catch (final LinkageError e) {
                broken = true;
                LOG.error("Heddle: the Sodium hook failed; faces with a light of their own are drawn plain from now on", e);
            } finally {
                LIGHTERS.set(context, theirs);
                ours.ends();
            }
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource random) {
            return getQuads(state, side, random, ModelData.EMPTY, null);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource random, final ModelData data, @Nullable final RenderType type) {
            final List<BakedQuad> faces = super.getQuads(state, side, random, data, type);
            final FaceLighter ours = OURS.get();
            if (!ours.busy()) return OwnFace.plain(faces);
            ours.comes(faces, side != null);
            return faces;
        }
    }
}
