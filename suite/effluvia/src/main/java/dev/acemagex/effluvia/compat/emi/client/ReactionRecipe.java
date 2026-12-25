package dev.acemagex.effluvia.compat.emi.client;

import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.guide.ReactionPage;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** One reaction: what meets, what comes of it, and its notes below. Every size and colour is a placeholder. */
final class ReactionRecipe extends BasicEmiRecipe {

    private static final int WIDTH = 150;
    private static final int SLOT = 18;
    private static final int GAP = 4;
    private static final int LINE = 10;
    private static final int TEXT = 0x404040;

    private final List<FormattedCharSequence> notes;

    ReactionRecipe(final EmiRecipeCategory category, final ResourceLocation id, final ReactionPage page, final Definitions all) {
        super(category, id, WIDTH, 0);
        inputs.add(Stacks.gas(all, page.rule().gas(), page.gasMb()));
        final EmiIngredient beside = Stacks.partners(page, all);
        if (!beside.isEmpty()) {
            inputs.add(beside);
        }
        final EmiStack made = Stacks.made(page, all);
        if (!made.isEmpty()) {
            outputs.add(made);
        }
        notes = page.notes().stream().flatMap(n -> Minecraft.getInstance().font.split(n, WIDTH).stream()).toList();
        height = SLOT + GAP + notes.size() * LINE;
    }

    @Override
    public void addWidgets(final WidgetHolder widgets) {
        int x = 0;
        for (final EmiIngredient in : inputs) {
            if (x > 0) {
                widgets.addTexture(EmiTexture.PLUS, x, (SLOT - EmiTexture.PLUS.height) / 2);
                x += EmiTexture.PLUS.width + GAP;
            }
            widgets.addSlot(in, x, 0);
            x += SLOT + GAP;
        }
        for (final EmiStack out : outputs) {
            widgets.addTexture(EmiTexture.EMPTY_ARROW, x, 0);
            x += EmiTexture.EMPTY_ARROW.width + GAP;
            widgets.addSlot(out, x, 0).recipeContext(this);
        }
        for (int i = 0; i < notes.size(); i++) {
            widgets.addText(notes.get(i), 0, SLOT + GAP + i * LINE, TEXT, false);
        }
    }

    /** Chance and place decide it, so it is no step of a crafting plan. */
    @Override
    public boolean supportsRecipeTree() {
        return false;
    }
}
