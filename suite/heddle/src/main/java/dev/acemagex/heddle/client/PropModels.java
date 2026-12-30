package dev.acemagex.heddle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.PropModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.slf4j.Logger;

/**
 * Prop models of their own (suite/heddle/docs/scenes-props-and-drawings.md): every model file under {@code models/heddle_prop/} in any
 * resource pack is baked as a standalone model, so a {@link PropModel.Model} line draws it. Listed inside
 * {@code ModelEvent.RegisterAdditional}, which runs during the resource reload after its packs are in the client's
 * resource manager (read only; it runs on a worker thread). Internal.
 */
final class PropModels {

    private static final Logger LOG = LogUtils.getLogger();
    private static final FileToIdConverter FILES = FileToIdConverter.json("models/" + PropModel.FOLDER);

    private PropModels() {
    }

    static void register(final ModelEvent.RegisterAdditional e) {
        int n = 0;
        for (final ResourceLocation file : FILES.listMatchingResources(Minecraft.getInstance().getResourceManager()).keySet()) {
            final ResourceLocation id = FILES.fileToId(file);
            e.register(ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), PropModel.FOLDER + "/" + id.getPath())));
            n++;
        }
        LOG.info("Heddle: {} prop models", n);
    }
}
