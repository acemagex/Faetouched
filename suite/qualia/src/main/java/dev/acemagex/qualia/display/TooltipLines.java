package dev.acemagex.qualia.display;

import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.recipe.Demand;
import dev.acemagex.qualia.recipe.Demands;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The item tooltip: the formatter's lines right under the item's name, wherever a stack's tooltip is built. Listens in
 * common code, since {@code ItemStack.getTooltipLines} posts the event on whichever side calls it (Jade's dropped-item
 * view calls it with no player; a server-side test calls it the same way). Tolerates no player: it is only the
 * context's optional actor.
 */
public final class TooltipLines {

    private final QualiaCore core;
    private final BooleanSupplier threadIsClient;

    public TooltipLines(final QualiaCore core, final BooleanSupplier threadIsClient) {
        this.core = core;
        this.threadIsClient = threadIsClient;
    }

    public void onTooltip(final ItemTooltipEvent e) {
        final ItemStack stack = e.getItemStack();
        if (stack.isEmpty()) return;
        // 0.8.0: a recipe viewer's example stack carries the ingredient's requirements; drawn with no level, from the
        // definitions of the calling side, right under the name ("Purity: 90 or more")
        final Demands demands = stack.get(Qualia.demandType());
        if (demands != null) {
            final List<Component> tooltip = e.getToolTip();
            int at = Math.min(1, tooltip.size());
            for (final Demand d : demands.list()) tooltip.add(at++, Lines.demand(core.threadSet().get(d.quale()), d.quale(), d.test(), d.written()));
        }
        if (core.stacks().get(stack) == null) return;   // most stacks: no Qualia data, nothing to do
        final Level level = DisplayLevel.of(e.getContext(), threadIsClient);
        if (level == null) return;
        final RuleContext ctx = RuleContext.of(level).item(stack).actor(e.getEntity()).build();
        final List<Component> lines = core.lines(ctx, Carrier.ITEM);
        if (lines.isEmpty()) return;
        final List<Component> tooltip = e.getToolTip();
        tooltip.addAll(Math.min(1, tooltip.size()), lines);
        final boolean kept = switch (LineStyle.KEPT_LINE) {
            case ALWAYS -> true;
            case ADVANCED -> e.getFlags().isAdvanced();
            case NEVER -> false;
        };
        if (kept) tooltip.add(Math.min(1, tooltip.size()) + lines.size(), keptLine());
    }

    /** "Kept only by the pack's own recipes", dim. */
    public static Component keptLine() {
        return Component.empty().append(Component.translatableWithFallback("qualia.tooltip.kept", "Kept only by the pack's own recipes").withStyle(LineStyle.KEPT));
    }
}
