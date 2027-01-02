package dev.acemagex.heddle.compat.iris.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.client.MaterialHook;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Heddle's Iris hook (suite/heddle/docs/own-faces.md): a shader pack numbers the blocks that it treats in a way of their own, and Iris
 * writes the number of the block that stands there into each corner. This has it write that of the block that is shown.
 */
public final class IrisMaterials implements MaterialHook {

    private static final Logger LOG = LogUtils.getLogger();
    /** Iris is another than this was built for: every face has the number of the block that stands there. */
    private static volatile boolean broken;

    @Override
    public boolean show(final Object renderer, @Nullable final BlockState shows) {
        if (broken) return false;
        try {
            // none without a shader pack
            final Object2IntMap<BlockState> numbers = WorldRenderingSettings.INSTANCE.getBlockStateIds();
            if (numbers == null || !(renderer instanceof VertexEncoderInterface writes)) return false;
            if (shows == null) writes.restoreBlock();
            else writes.overrideBlock(numbers.getInt(shows));
            return true;
        } catch (final LinkageError e) {
            broken = true;
            LOG.error("Heddle: the Iris hook failed; shaders take every face for the block that stands there from now on", e);
            return false;
        }
    }
}
