package dev.acemagex.cantrip.compat.emi.client;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.station.PageItems;
import dev.acemagex.cantrip.station.Pages;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * One of Cantrip's pages. What it shows is worked out as it is opened, by the cuts its reader knows then: a cut learned is named
 * at once, with no reload of EMI. A cut they do not know shows as the cut gem's item with no spell on it.
 */
final class PageRecipe implements EmiRecipe {

    private static final int WIDTH = 144;
    /** Where the words begin, under the slots. */
    private static final int TOP = 22;
    private static final int STEP = 6;

    private final Pages.Page page;
    private final Pages.Sent sent;
    private final EmiRecipeCategory category;
    private final List<EmiIngredient> inputs;
    private final List<EmiIngredient> also;
    private final List<EmiStack> outputs;

    PageRecipe(final Pages.Page page, final Pages.Sent sent, final EmiRecipeCategory category) {
        this.page = page;
        this.sent = sent;
        this.category = category;
        final List<EmiStack> staves = stacks(PageItems.staves(page).stream());
        final List<EmiStack> from = stacks(PageItems.from(page).stream());
        switch (page.kind()) {
            case CUT -> {
                final List<EmiStack> cut = stacks(PageItems.cut(sent.parts(), page.of(), true).stream());
                inputs = one(from);
                // The gem itself leads here too, and its bare item to every cut of its type.
                also = one(cut);
                outputs = Stream.concat(cut.stream(), stacks(PageItems.cut(sent.parts(), page.of(), false).stream()).stream()).toList();
            }
            case GLYPH -> {
                inputs = one(staves);
                // Looking up a cut gem opens the glyphs that do something with it.
                also = sent.parts().spells().keySet().stream().filter(s -> sent.parts().designed(s, page.of()))
                        .flatMap(s -> one(stacks(PageItems.cut(sent.parts(), s, true).stream())).stream()).toList();
                outputs = staves;
            }
            default -> {
                inputs = one(from);
                also = List.of();
                outputs = staves;
            }
        }
    }

    private static List<EmiStack> stacks(final Stream<ItemStack> of) {
        return of.map(EmiStack::of).toList();
    }

    /** These as one slot that shows them in turn; no slot for none. */
    private static List<EmiIngredient> one(final List<EmiStack> of) {
        return of.isEmpty() ? List.of() : List.of(EmiIngredient.of(of));
    }

    private static Set<ResourceLocation> known() {
        final Player reader = Minecraft.getInstance().player;
        return reader == null ? Set.of() : CantripItems.CASTER.get(reader).known();
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return category;
    }

    /** With the slash EMI asks of an ID that is no recipe file's. */
    @Override
    public ResourceLocation getId() {
        return Cantrip.id("/" + page.kind().name().toLowerCase(Locale.ROOT) + "/" + page.of().getNamespace() + "/" + page.of().getPath());
    }

    @Override
    public List<EmiIngredient> getInputs() {
        return inputs;
    }

    @Override
    public List<EmiIngredient> getCatalysts() {
        return also;
    }

    @Override
    public List<EmiStack> getOutputs() {
        return outputs;
    }

    /** Pages to read, not steps to plan: with no button beside them they have the width, and none names a cut in a tree. */
    @Override
    public boolean supportsRecipeTree() {
        return false;
    }

    @Override
    public boolean hideCraftable() {
        return true;
    }

    @Override
    public int getDisplayWidth() {
        return WIDTH;
    }

    @Override
    public int getDisplayHeight() {
        return TOP + written(known()).size() * font().lineHeight;
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    /** A line as it is drawn. */
    private record Written(FormattedCharSequence text, int x, int colour) { }

    private List<Written> written(final Set<ResourceLocation> known) {
        final List<Written> out = new ArrayList<>();
        for (final Pages.Line l : Pages.lines(page, sent, known)) {
            final int x = STEP * l.depth();
            final int colour = switch (l.tone()) {
                case HEAD -> 0xFF000000;
                case GOOD -> 0xFF1B5E63;
                case PLAIN -> 0xFF3A3A3A;
                case DIM -> 0xFF6E6E6E;
            };
            font().split(l.text(), WIDTH - x).forEach(t -> out.add(new Written(t, x, colour)));
        }
        return out;
    }

    @Override
    public void addWidgets(final WidgetHolder widgets) {
        final Set<ResourceLocation> known = known();
        final EmiIngredient made = EmiIngredient.of(page.kind() == Pages.Kind.CUT ? stacks(PageItems.cut(sent.parts(), page.of(), Pages.named(page, known)).stream()) : outputs);
        final boolean worked = page.kind() != Pages.Kind.GLYPH && !inputs.isEmpty();
        final int x = worked ? (WIDTH - 68) / 2 : (WIDTH - 18) / 2;
        if (worked) {
            widgets.addSlot(inputs.get(0), x, 0);
            widgets.addTexture(EmiTexture.EMPTY_ARROW, x + 22, 0);
        }
        widgets.addSlot(made, worked ? x + 50 : x, 0).recipeContext(this);
        words(widgets, written(known));
    }

    /** The words, turned over by two buttons where EMI gives them less room than they need. */
    private static void words(final WidgetHolder widgets, final List<Written> lines) {
        final int fit = Math.max(1, (widgets.getHeight() - TOP) / font().lineHeight);
        final int[] first = {0};
        if (fit < lines.size()) {
            final int last = (lines.size() - 1) / fit * fit;
            widgets.addButton(2, 2, 12, 12, 0, 0, () -> true, (mx, my, b) -> first[0] = first[0] == 0 ? last : first[0] - fit);
            widgets.addButton(WIDTH - 14, 2, 12, 12, 12, 0, () -> true, (mx, my, b) -> first[0] = first[0] == last ? 0 : first[0] + fit);
        }
        widgets.addDrawable(0, TOP, 0, 0, (draw, mx, my, delta) -> {
            for (int i = 0; i < fit && first[0] + i < lines.size(); i++) {
                final Written l = lines.get(first[0] + i);
                draw.drawString(font(), l.text(), l.x(), i * font().lineHeight, l.colour(), false);
            }
        });
    }
}
