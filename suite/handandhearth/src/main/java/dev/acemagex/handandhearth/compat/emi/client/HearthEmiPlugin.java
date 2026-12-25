package dev.acemagex.handandhearth.compat.emi.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.handandhearth.HandAndHearth;
import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.page.Page;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;

/**
 * Hand and Hearth's EMI plugin, found by EMI alone through its annotation: a tab for each station, and in it what can become
 * of what is laid there, from the files the server sent. EMI asks again whenever it reads the recipes anew.
 */
@EmiEntrypoint
public final class HearthEmiPlugin implements EmiPlugin {

    private static final Logger LOG = LogUtils.getLogger();

    /** What the server sent: it comes ahead of the recipes that EMI waits for. A test gives its own. */
    static Supplier<Definitions<Item>> files = () -> HearthData.of(Minecraft.getInstance().level);

    /** The tab of one station, called what its block is. */
    private static final class Tab extends EmiRecipeCategory {

        private final Component name;

        private Tab(final ResourceLocation station, final Block block, final EmiStack icon) {
            super(ResourceLocation.fromNamespaceAndPath(HandAndHearth.MOD_ID, station.getNamespace() + "/" + station.getPath()), icon);
            this.name = block.getName();
        }

        @Override
        public Component getName() {
            return name;
        }
    }

    @Override
    public void register(final EmiRegistry registry) {
        try {
            final List<Page<Item>> pages = Page.all(files.get());
            final Map<ResourceLocation, Tab> tabs = new HashMap<>();
            for (final Page<Item> page : pages) {
                // a station's file may name a block that is not there: its mod is gone, or its script failed
                BuiltInRegistries.BLOCK.getOptional(page.station()).ifPresent(block -> registry.addRecipe(new PageRecipe(tabs.computeIfAbsent(page.station(), id -> tab(registry, id, block)), page)));
            }
        } catch (final RuntimeException | LinkageError e) {
            LOG.error("Hand and Hearth: the EMI plugin could not add its pages; EMI shows the rest as it does without them", e);
        }
    }

    private static Tab tab(final EmiRegistry registry, final ResourceLocation station, final Block block) {
        // a heap or an anchor has no item of its own
        final EmiStack item = EmiStack.of(block);
        final Tab tab = new Tab(station, block, item.isEmpty() ? EmiStack.of(Items.CLOCK) : item);
        registry.addCategory(tab);
        if (!item.isEmpty()) registry.addWorkstation(tab, item);
        return tab;
    }
}
