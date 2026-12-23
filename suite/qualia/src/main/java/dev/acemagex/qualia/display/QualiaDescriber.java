package dev.acemagex.qualia.display;

import dev.acemagex.heddle.api.Describer;
import dev.acemagex.heddle.api.Describing;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/**
 * Qualia's lines for whoever asks Heddle (0.10.0): a mod that must not name Qualia shows a stack's values through
 * {@code HeddleApi.describers()}, drawn by the formatter the tooltip uses. As in the tooltip, there are no lines on a
 * client outside a world, where it holds no quale definitions.
 */
public final class QualiaDescriber implements Describer<QualiaValues> {

    private final QualiaCore core;

    public QualiaDescriber(final QualiaCore core) {
        this.core = core;
    }

    @Override
    public List<Component> describe(final Describing<QualiaValues> d) {
        final Level level = DisplayLevel.of(d.context(), core::threadIsClient);
        if (level == null) return List.of();
        return QualiaCore.lines(d.value(), here(d.stack().isPresent()), core.definitions().side(level.isClientSide()));
    }

    /** Which qualia belong on the holder: an item's on a stack; on a bare component map (a fluid stack's, say), an item's or a fluid's. */
    static Predicate<Quale> here(final boolean item) {
        return q -> q.carries(Carrier.ITEM) || !item && q.carries(Carrier.FLUID);
    }
}
