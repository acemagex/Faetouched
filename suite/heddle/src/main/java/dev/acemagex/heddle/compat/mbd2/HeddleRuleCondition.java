package dev.acemagex.heddle.compat.mbd2;

import com.google.gson.JsonElement;
import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.mbd2.api.recipe.MBDRecipe;
import com.lowdragmc.mbd2.api.recipe.RecipeCondition;
import com.lowdragmc.mbd2.api.recipe.RecipeLogic;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.rule.MachineRule;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * The Multiblocked2 recipe condition {@code heddle_rule} (0.36.0; suite/heddle/docs/rules-in-machine-recipes.md): a recipe
 * runs only while a Heddle condition holds for the machine's block. LDLib2 finds this class by its annotation in the mods'
 * scan data and registers it only beside Multiblocked2; nothing of Heddle's names it, but the common hooks file for scripts.
 *
 * <p>The rule is kept as JSON text, since a recipe goes to the client through NBT, which has no null and no lists of mixed
 * numbers. Two of these in one recipe must both hold, unlike Multiblocked2's own conditions of one type, which are
 * alternatives: write {@code any} for that.
 */
@LDLRegister(name = "heddle_rule", registry = "mbd2:recipe_condition", modID = "mbd2")
public class HeddleRuleCondition extends RecipeCondition {

    @Configurable(name = "config.recipe.condition.heddle_rule.rule")
    private String rule = "";

    /** The rule as read; made anew when the text it was read from is no longer the field's (Multiblocked2 fills the field after the constructor). */
    private volatile MachineRule read;

    public HeddleRuleCondition() {
    }

    public HeddleRuleCondition(final String rule) {
        this.rule = rule;
    }

    private MachineRule read() {
        MachineRule r = read;
        if (r == null || !r.text().equals(rule)) read = r = new MachineRule(rule, HeddleApi::rules);
        return r;
    }

    @Override
    public boolean isOr() {
        return false;
    }

    @Override
    public Component getTooltips() {
        return read().words(Platform.getFrozenRegistry(), isReverse);
    }

    @Override
    public IGuiTexture getIcon() {
        return new ItemStackTexture(Items.WRITABLE_BOOK);
    }

    /** Multiblocked2 refuses the recipe when this answers the same as {@code isReverse}. */
    @Override
    public boolean test(final MBDRecipe recipe, final RecipeLogic logic) {
        final Level level = logic.machine.getLevel();
        final boolean allowed = read().allows(level.registryAccess(), level, logic.machine.getPos(), logic.machine.getBlockState(), isReverse);
        return allowed != isReverse;
    }

    /** Makes one for a script: {@code Heddle.recipeCondition(rule)}, through the common hooks file. */
    public static final class Maker implements Function<JsonElement, Object> {
        @Override
        public Object apply(final JsonElement rule) {
            return new HeddleRuleCondition(rule.toString());
        }
    }
}
