package dev.acemagex.nock.compat.emi.client;

import dev.acemagex.nock.Nock;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** One step of making a bow or an arrow as EMI draws it: what goes in, an arrow, what comes of it, and under that what the hands do. */
final class StepRecipe implements EmiRecipe {

    private static final int WIDE = 150;
    private static final int SLOT = 18;
    /** Where the words begin, under the slots. */
    private static final int TOP = 24;
    private static final int INK = 0xFF3A3A3A;

    private final EmiRecipeCategory tab;
    private final NockEmiPlugin.Step step;

    StepRecipe(final EmiRecipeCategory tab, final NockEmiPlugin.Step step) {
        this.tab = tab;
        this.step = step;
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return tab;
    }

    /** With the slash EMI asks of an ID that is no recipe file's. */
    @Override
    public ResourceLocation getId() {
        return Nock.id("/step/" + step.name());
    }

    @Override
    public List<EmiIngredient> getInputs() {
        return step.takes();
    }

    @Override
    public List<EmiIngredient> getCatalysts() {
        return step.with();
    }

    @Override
    public List<EmiStack> getOutputs() {
        return step.gives();
    }

    /** What comes out goes by the hand that makes it, which the tree cannot know. */
    @Override
    public boolean supportsRecipeTree() {
        return false;
    }

    @Override
    public int getDisplayWidth() {
        return WIDE;
    }

    @Override
    public int getDisplayHeight() {
        return TOP + words().size() * font().lineHeight;
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private List<FormattedCharSequence> words() {
        final List<FormattedCharSequence> out = new ArrayList<>(font().split(Component.translatable(step.says()), WIDE));
        if (step.gives().size() > 1) out.addAll(font().split(Component.translatable("nock.emi.grade"), WIDE));
        return out;
    }

    @Override
    public void addWidgets(final WidgetHolder widgets) {
        int x = (WIDE - (step.shows().size() + step.with().size() + 1) * SLOT - 28) / 2;
        for (final EmiIngredient in : step.shows()) {
            widgets.addSlot(in, x, 0);
            x += SLOT;
        }
        for (final EmiIngredient tool : step.with()) {
            widgets.addSlot(tool, x, 0).catalyst(true);
            x += SLOT;
        }
        widgets.addTexture(EmiTexture.EMPTY_ARROW, x + 2, 0);
        // made well, less well and badly, one after the other in one slot
        widgets.addSlot(NockEmiPlugin.each(step.gives()), x + 28, 0).recipeContext(this);
        final List<FormattedCharSequence> words = words();
        for (int k = 0; k < words.size(); k++) widgets.addText(words.get(k), 0, TOP + k * font().lineHeight, INK, false);
    }
}
