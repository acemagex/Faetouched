package dev.acemagex.cotter;

import com.mojang.logging.LogUtils;
import com.simibubi.create.api.effect.OpenPipeEffectHandler;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.recipe.RecipeApplier;
import dev.acemagex.cotter.contraption.Keepers;
import dev.acemagex.cotter.grade.WentIn;
import dev.acemagex.cotter.pipe.GasOutlet;
import dev.acemagex.cotter.pipe.PipeEnds;
import dev.acemagex.cotter.pipe.PipeRules;
import dev.acemagex.cotter.test.Rows;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/** Cotter's entry on both sides: what stands between the suite and Create (docs/index.md). */
@Mod(Cotter.MOD_ID)
public final class Cotter {

    public static final String MOD_ID = "cotter";
    private static final Logger LOG = LogUtils.getLogger();
    /**
     * {@code -Dcotter.test=true}: the server rows and their data pack, in which milk is a gas. Not Heddle's test switch, which is
     * also on in worlds that are played in.
     */
    private static final boolean TEST = Boolean.getBoolean("cotter.test");
    /** The classes of Create that Cotter patches. Named here they load at the start, and a patch that does not fit stops it there. */
    private static final List<Class<?>> PATCHED = List.of(AbstractContraptionEntity.class, BasinRecipe.class, BeltDeployerCallbacks.class, Contraption.class, FillingBySpout.class,
            RecipeApplier.class, SequencedAssemblyRecipe.class);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    /** On the in-between item of a sequenced assembly: all that went in since the first step. */
    public static final Supplier<DataComponentType<WentIn>> WENT_IN = COMPONENTS.registerComponentType("went_in", b -> b.persistent(WentIn.CODEC).networkSynchronized(WentIn.STREAM));

    public Cotter(final IEventBus modBus, final ModContainer container) {
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> OpenPipeEffectHandler.REGISTRY.registerProvider(new GasOutlet())));
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new PipeRules.Loader()));
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() instanceof ServerLevel level) PipeEnds.tick(level);
        });
        COMPONENTS.register(modBus);
        Keepers.load(ModList.get()::isLoaded);
        if (TEST) {
            Rows.register(modBus);
            LOG.warn("Cotter: -Dcotter.test=true: /cotter test and its data pack are added, and milk is a gas");
        }
        LOG.info("Cotter {} loaded, {} classes of Create patched", container.getModInfo().getVersion(), PATCHED.size());
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
