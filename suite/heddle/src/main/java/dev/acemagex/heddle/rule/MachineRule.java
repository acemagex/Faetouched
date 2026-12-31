package dev.acemagex.heddle.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * A condition rule kept as JSON text, asked about a machine's block (0.36.0): what a machine mod's recipe condition holds.
 * The text is read once for the level that asks and once for the words a client shows, and apart: in single-player both
 * sides share one recipe, and a rule read against the client's registries must never be tested on the server. A text that
 * does not read never holds, forwards or reversed, and says so once in the log. Internal.
 */
public final class MachineRule {

    private static final Logger LOG = LogUtils.getLogger();

    /** A rule as read against one level's registries; null when it does not read. */
    private record Read(HolderLookup.Provider registries, Condition rule) {
    }

    private final String text;
    private final Function<HolderLookup.Provider, RuleReader> readers;
    private volatile Read tested;
    private volatile Read worded;

    public MachineRule(final String text, final Function<HolderLookup.Provider, RuleReader> readers) {
        this.text = text;
        this.readers = readers;
    }

    public String text() {
        return text;
    }

    /** Whether the recipe may run here: the rule holds, or with {@code reversed} it does not. */
    public boolean allows(final HolderLookup.Provider registries, final Level level, final BlockPos pos, final BlockState state, final boolean reversed) {
        Read r = tested;
        if (r == null || r.registries() != registries) tested = r = read(registries);
        if (r.rule() == null) return false;
        return r.rule().test(RuleContext.of(level).position(pos).block(state).build()).passed() != reversed;
    }

    /** "Needs: the light is at least 8", in the words the rule says itself with. */
    public Component words(final HolderLookup.Provider registries, final boolean reversed) {
        Read r = worded;
        if (r == null || r.registries() != registries) worded = r = read(registries);
        if (r.rule() == null) return Component.translatableWithFallback("heddle.recipe.unreadable", "This rule cannot be read (see the log)");
        return reversed ? Component.translatableWithFallback("heddle.recipe.needs_not", "Must not be: %s", r.rule().says())
                : Component.translatableWithFallback("heddle.recipe.needs", "Needs: %s", r.rule().says());
    }

    private Read read(final HolderLookup.Provider registries) {
        String error;
        try {
            final JsonElement json = JsonParser.parseString(text);
            final DataResult<Condition> r = readers.apply(registries).condition(json);
            if (r.result().isPresent()) return new Read(registries, r.result().get());
            error = r.error().orElseThrow().message();
        } catch (final RuntimeException e) {
            error = String.valueOf(e.getMessage());
        }
        LOG.error("Heddle: a machine recipe's rule does not read, so the recipe never runs: {} ({})", error, text);
        return new Read(registries, null);
    }
}
