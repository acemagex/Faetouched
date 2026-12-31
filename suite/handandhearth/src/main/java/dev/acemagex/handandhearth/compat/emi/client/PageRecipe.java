package dev.acemagex.handandhearth.compat.emi.client;

import dev.acemagex.handandhearth.HandAndHearth;
import dev.acemagex.handandhearth.data.Mix;
import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.data.StationFile.Fill;
import dev.acemagex.handandhearth.data.StationFile.Handle;
import dev.acemagex.handandhearth.data.What;
import dev.acemagex.handandhearth.host.Telling;
import dev.acemagex.handandhearth.page.Page;
import dev.acemagex.handandhearth.page.Page.Air;
import dev.acemagex.handandhearth.page.Page.Step;
import dev.acemagex.handandhearth.page.Page.Stock;
import dev.acemagex.handandhearth.page.Words;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Lift;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * One {@link Page} as EMI draws it. At the top what starts the work; under it a row for each pool it goes by, with what fills
 * it; then a row for each stage: its name, what it wants, and at the right what lifting it gives; and a line where the station
 * is for hands alone. All else is in the tooltips.
 */
final class PageRecipe implements EmiRecipe {

    private static final int WIDE = 160;
    private static final int SLOT = 18;
    /** The slots in a row, for what starts the work and for what comes of a stage. */
    private static final int IN = 8;
    private static final int OUT = 4;
    /** A stage's two lines of text. */
    private static final int ROW = 21;
    private static final int LINE = 10;
    private static final int GAP = 3;
    private static final int PLAIN = 0xFFFFFF;
    private static final int FAINT = 0xAAAAAA;

    /** What fills one pool: the things themselves, then the tools of its handles. */
    private record Filled(Stock<Item> stock, List<EmiIngredient> things) { }

    private final EmiRecipeCategory tab;
    private final Page<Item> page;
    private final List<EmiIngredient> takes;
    private final List<Filled> filled;

    PageRecipe(final EmiRecipeCategory tab, final Page<Item> page) {
        this.tab = tab;
        this.page = page;
        this.takes = Stream.concat(page.takes().stream().map(w -> things(w, 1)), page.mix().stream().flatMap(PageRecipe::things)).toList();
        this.filled = page.stocks().stream().map(s -> new Filled(s, Stream.concat(s.fills().stream().map(Fill::item),
                s.handles().values().stream().map(Handle::with).flatMap(w -> w.stream())).map(w -> things(w, 1)).toList())).toList();
    }

    private static Stream<EmiIngredient> things(final Mix<Item> mix) {
        return Stream.concat(mix.items().stream().map(s -> things(s.what(), s.amount())),
                mix.fluid().stream().map(s -> s.what().is().map(id -> EmiStack.of(BuiltInRegistries.FLUID.get(id), s.amount()), tag -> EmiIngredient.of(TagKey.create(Registries.FLUID, tag), s.amount()))));
    }

    private static EmiIngredient things(final What<Item> what, final long count) {
        return what.is().map(item -> EmiStack.of(item, count), tag -> EmiIngredient.of(TagKey.create(Registries.ITEM, tag), count));
    }

    private static EmiStack gas(final Air air) {
        return EmiStack.of(BuiltInRegistries.FLUID.get(air.gas()));
    }

    private static List<EmiStack> made(final Yield<Item> made) {
        return Stream.concat(made.things().stream().map(t -> EmiStack.of(t.item(), t.count())), made.pour().stream().map(p -> EmiStack.of(BuiltInRegistries.FLUID.get(p.fluid()), p.amount()))).toList();
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return tab;
    }

    /** Made up, as EMI writes those that no recipe file has. */
    @Override
    public ResourceLocation getId() {
        return ResourceLocation.fromNamespaceAndPath(HandAndHearth.MOD_ID, "/" + path(page.station()) + "/" + path(page.process()) + "/" + page.part());
    }

    private static String path(final ResourceLocation id) {
        return id.getNamespace() + "/" + id.getPath();
    }

    @Override
    public List<EmiIngredient> getInputs() {
        return takes;
    }

    /** Not used up by one piece of work, but by all in the station. */
    @Override
    public List<EmiIngredient> getCatalysts() {
        return filled.stream().flatMap(f -> f.things().stream()).toList();
    }

    @Override
    public List<EmiStack> getOutputs() {
        return page.steps().stream().flatMap(s -> Stream.of(s.gives().values().stream().flatMap(g -> made(g.thing()).stream()), s.airs().stream().map(PageRecipe::gas), s.falls().stream().flatMap(f -> made(f).stream()))).flatMap(s -> s).toList();
    }

    /** What comes out goes by when it is taken, which the tree cannot know. */
    @Override
    public boolean supportsRecipeTree() {
        return false;
    }

    @Override
    public int getDisplayWidth() {
        return WIDE;
    }

    /** At least one, even for nothing. */
    private static int rows(final int things, final int across) {
        return Math.max(1, (things + across - 1) / across);
    }

    @Override
    public int getDisplayHeight() {
        return (rows(takes.size(), IN) + filled.size()) * SLOT + GAP + page.steps().stream().mapToInt(PageRecipe::high).sum() + (page.machines() ? 0 : LINE);
    }

    @Override
    public void addWidgets(final WidgetHolder widgets) {
        for (int k = 0; k < takes.size(); k++) {
            final SlotWidget slot = widgets.addSlot(takes.get(k), k % IN * SLOT, k / IN * SLOT);
            final int most = page.mix().map(Mix::most).orElse(1);
            // the bath is the last of them
            if (k == takes.size() - 1 && page.mix().filter(Mix::bath).isPresent()) slot.appendTooltip(Component.translatable("handandhearth.page.bath", most));
            else if (most > 1) slot.appendTooltip(Component.translatable("handandhearth.page.times", most));
        }
        if (takes.isEmpty()) text(widgets, Component.translatable("handandhearth.page.begins"), 0, 5, WIDE, PLAIN);
        if (page.parts() > 1) {
            final Component part = Component.literal(page.part() + "/" + page.parts());
            text(widgets, part, WIDE - font().width(part), 5, WIDE, FAINT);
        }
        int y = rows(takes.size(), IN) * SLOT;
        for (final Filled f : filled) {
            stock(widgets, f, y);
            y += SLOT;
        }
        y += GAP;
        for (final Step<Item> s : page.steps()) {
            step(widgets, s, y);
            y += high(s);
        }
        if (!page.machines()) text(widgets, Component.translatable("handandhearth.page.by_hand"), 0, y, WIDE, FAINT);
    }

    private static void stock(final WidgetHolder widgets, final Filled filled, final int y) {
        final Stock<Item> stock = filled.stock();
        final List<Component> all = new ArrayList<>();
        for (final Fill<Item> f : stock.fills()) {
            all.add(Component.translatable("handandhearth.page.fills", f.item().is().map(Item::getDescription, tag -> Component.literal("#" + tag)), Telling.number(f.gives()), Telling.number(stock.holds())));
        }
        stock.handles().forEach((name, handle) -> all.add(Component.translatable("handandhearth.page.turns", Telling.handle(name), Telling.number(handle.gives()), Telling.number(stock.holds()))));
        int x = 0;
        if (!filled.things().isEmpty()) {
            // one after the other in one slot
            widgets.addSlot(EmiIngredient.of(filled.things()), x, y).catalyst(true);
            x += SLOT + GAP;
        }
        text(widgets, Telling.measure(stock.pool()), x, y + 5, WIDE - x, PLAIN);
        widgets.addTooltipText(all, x, y, WIDE - x, SLOT);
    }

    /** How many things a stage may give in all, however it stands. */
    private static int gives(final Step<Item> step) {
        return step.gives().values().stream().mapToInt(g -> made(g.thing()).size()).sum();
    }

    private static int high(final Step<Item> step) {
        return ROW + (rows(gives(step), OUT) - 1) * SLOT;
    }

    private void step(final WidgetHolder widgets, final Step<Item> step, final int y) {
        // too little, right and too much, from the left
        final int across = Math.min(OUT, gives(step));
        int k = 0;
        for (final Map.Entry<Fit, Lift.Gives<Yield<Item>>> g : step.gives().entrySet()) {
            for (final EmiStack made : made(g.getValue().thing())) {
                final SlotWidget slot = widgets.addSlot(made, WIDE - (across - k % OUT) * SLOT, y + k / OUT * SLOT).recipeContext(this);
                slot.appendTooltip(Words.off(page.process(), step, g.getKey()));
                g.getValue().then().ifPresent(then -> slot.appendTooltip(Component.translatable("handandhearth.page.then", Telling.stage(page.process().toString(), then))));
                k++;
            }
        }
        final List<Component> all = new ArrayList<>(Words.step(page.process(), step));
        step.airs().forEach(a -> all.add(Words.air(gas(a).getName(), a.spoils())));
        step.falls().ifPresent(f -> made(f).forEach(one -> all.add(Component.translatable("handandhearth.page.falls", one.getName()))));
        if (step.drops()) all.add(Component.translatable("handandhearth.page.drops"));
        if (!step.machines()) all.add(Component.translatable("handandhearth.page.by_hand"));
        final int wide = WIDE - across * SLOT - GAP;
        text(widgets, all.getFirst(), 0, y, wide, PLAIN);
        if (!step.wants().isEmpty()) text(widgets, all.get(1), 0, y + LINE, wide, FAINT);
        widgets.addTooltipText(all, 0, y, wide, ROW);
    }

    /** As much of a line as there is room for; the tooltip has all of it. */
    private static void text(final WidgetHolder widgets, final Component line, final int x, final int y, final int wide, final int colour) {
        final FormattedText cut = font().width(line) <= wide ? line : FormattedText.composite(font().substrByWidth(line, wide - font().width("...")), FormattedText.of("..."));
        widgets.addText(Language.getInstance().getVisualOrder(cut), x, y, colour, true);
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }
}
