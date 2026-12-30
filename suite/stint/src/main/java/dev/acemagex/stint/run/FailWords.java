package dev.acemagex.stint.run;

import com.mojang.logging.LogUtils;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.data.Defs.StepDef;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

/**
 * What the player reads when a step fails its stint (0.22.0). Up to 0.21.0 it was the step's ID, a word from the data file:
 * "the step carve failed". A step's own words ({@code fail_text}) are about its work, so they are not said when the time ran
 * out or the work was left.
 */
final class FailWords {

    private static final Logger LOG = LogUtils.getLogger();

    private FailWords() {
    }

    static Component of(final StepDef d, final StepReason how) {
        if (how == StepReason.DEADLINE_PASSED) return Component.translatable("stint.failed.time");
        if (how == StepReason.LEFT) return Component.translatable("stint.failed.left");
        return d.failText().<Component>map(t -> Component.translatable(t)).orElseGet(() -> ofType(d));
    }

    /** The step type's words. A type of another mod that has none to give must not keep the stint from ending. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Component ofType(final StepDef d) {
        Component words = null;
        try {
            words = ((StepType) d.type()).failText(d.settings());
        } catch (final RuntimeException ex) {
            LOG.error("Stint: step type {} threw when asked for its words on failing: {}", d.typeId(), ex.toString());
        }
        return Optional.ofNullable(words).orElseGet(() -> Component.translatable("stint.failed.work"));
    }
}
