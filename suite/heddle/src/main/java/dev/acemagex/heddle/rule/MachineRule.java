package dev.acemagex.heddle.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * A condition rule kept as JSON text, asked about a machine's block (0.36.0): what a machine mod's recipe condition holds.
 * The text is read once for the level that asks and once for its words, and apart: in single-player both sides share one
 * recipe, and a rule read against the client's registries must never be tested on the server. The finished sentence is
 * kept, since a waiting machine is asked for it at every tick. A text that does not read never holds, forwards or
 * reversed, and says so in the log. Internal.
 */
public final class MachineRule {

    private static final Logger LOG = LogUtils.getLogger();

    /** A rule as read against one level's registries; null when it does not read. */
    private record Read(HolderLookup.Provider registries, @Nullable Condition rule) {
    }

    private final String text;
    private final Function<HolderLookup.Provider, RuleReader> readers;
    /** The finished sentences: what the recipe needs, and what must not be when it is turned round. */
    private record Words(Component needs, Component mustNot) {
    }

    private volatile Read tested;
    private volatile Words words;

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
        if (r == null || r.registries() != registries) tested = r = new Read(registries, read(readers.apply(registries)));
        if (r.rule() == null) return false;
        return r.rule().test(RuleContext.of(level).position(pos).block(state).build()).passed() != reversed;
    }

    /** "Needs: the light is at least 8", in the words the rule says itself with. The registries are asked for once: some give a new object at every call. */
    public Component words(final Supplier<? extends HolderLookup.Provider> registries, final boolean reversed) {
        Words w = words;
        if (w == null) words = w = say(registries.get());
        return reversed ? w.mustNot() : w.needs();
    }

    private Words say(final HolderLookup.Provider registries) {
        final RuleReader reader = readers.apply(registries);
        final Condition rule = read(reader instanceof Reader own ? own.forWords() : reader);
        if (rule == null) {
            final Component unreadable = Component.translatableWithFallback("heddle.recipe.unreadable", "This rule cannot be read (see the log)");
            return new Words(unreadable, unreadable);
        }
        final Component said = rule.says();
        return new Words(Component.translatableWithFallback("heddle.recipe.needs", "Needs: %s", said), Component.translatableWithFallback("heddle.recipe.needs_not", "Must not be: %s", said));
    }

    @Nullable
    private Condition read(final RuleReader reader) {
        String error;
        try {
            final JsonElement json = JsonParser.parseString(text);
            final DataResult<Condition> r = reader.condition(json);
            if (r.result().isPresent()) return r.result().get();
            error = r.error().orElseThrow().message();
        } catch (final RuntimeException e) {
            error = String.valueOf(e.getMessage());
        }
        LOG.error("Heddle: a machine recipe's rule does not read, so the recipe never runs: {} ({})", error, text);
        return null;
    }
}
