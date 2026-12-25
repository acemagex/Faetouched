package dev.acemagex.effluvia.compat.emi.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.guide.GasPage;
import dev.acemagex.effluvia.guide.Names;
import dev.acemagex.effluvia.guide.ReactionPage;
import dev.acemagex.effluvia.world.SharedData;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * A page for every gas and every reaction the server's data files hold. EMI finds this class by its annotation, so
 * nothing else names it and it is never loaded without EMI. EMI asks again whenever it reloads.
 */
@EmiEntrypoint
public final class EffluviaEmiPlugin implements EmiPlugin {

    private static final Logger LOG = LogUtils.getLogger();

    @Override
    public void register(final EmiRegistry registry) {
        try {
            final Definitions all = SharedData.client();
            if (all.gases().isEmpty()) {
                return;
            }
            final EmiRecipeCategory reactions = new EmiRecipeCategory(ResourceLocation.fromNamespaceAndPath("effluvia", "reaction"),
                    Stacks.fluid(all.gases().getFirst().fluid(), 0));
            registry.addCategory(reactions);
            for (final Reaction r : all.reactions()) {
                registry.addRecipe(new ReactionRecipe(reactions, page("reaction", r.id()), ReactionPage.of(r, all, Names.GAME), all));
            }
            for (final GasFile g : all.gases()) {
                registry.addRecipe(new EmiInfoRecipe(List.<EmiIngredient>of(Stacks.fluid(g.fluid(), 0)), GasPage.of(g, all, Names.GAME), page("gas", g.id())));
            }
        } catch (final RuntimeException | LinkageError e) {
            LOG.error("Effluvia: its pages in EMI could not be made", e);
        }
    }

    /** The slash in front tells EMI that no recipe file stands behind it. */
    private static ResourceLocation page(final String kind, final String id) {
        return ResourceLocation.fromNamespaceAndPath("effluvia", "/" + kind + "/" + id.replace(':', '/'));
    }
}
