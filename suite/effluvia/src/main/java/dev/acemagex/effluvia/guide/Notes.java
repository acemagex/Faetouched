package dev.acemagex.effluvia.guide;

import dev.acemagex.effluvia.data.Condition;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Pieces of text both kinds of page use. */
final class Notes {

    private static final double TICKS = 20.0;

    private Notes() {
    }

    static MutableComponent line(final String key, final Object... with) {
        return Component.translatable("effluvia.page." + key, with);
    }

    static Component list(final List<Component> parts) {
        final MutableComponent all = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            all.append(i == 0 ? "" : ", ").append(parts.get(i));
        }
        return all;
    }

    /** What must hold, or null if that is nothing. */
    static Component when(final List<Condition> all) {
        final List<Component> asked = all.stream().filter(c -> c != Condition.ALWAYS).<Component>map(c -> line("when." + c.key())).toList();
        return asked.isEmpty() ? null : line("when", list(asked));
    }

    static String seconds(final int ticks) {
        return number(ticks / TICKS);
    }

    /** With no more than two decimals, and none that say nothing. */
    static String number(final double n) {
        final double rounded = Math.round(n * 100) / 100.0;
        return rounded == Math.rint(rounded) ? Long.toString((long) rounded) : Double.toString(rounded);
    }
}
