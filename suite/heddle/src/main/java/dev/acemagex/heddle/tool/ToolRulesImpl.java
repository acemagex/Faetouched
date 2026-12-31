package dev.acemagex.heddle.tool;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.RuleWords;
import dev.acemagex.heddle.api.ToolRules;
import dev.acemagex.heddle.api.Verdict;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.slf4j.Logger;

/**
 * Heddle's {@link ToolRules} and the condition {@code heddle:tool_can} (suite/heddle/docs/actions-and-guards.md). Internal.
 */
public final class ToolRulesImpl implements ToolRules {

    private static final Logger LOG = LogUtils.getLogger();

    static {
        // 0.26.1: NeoForge makes its own abilities when their class is first used. On a server where nobody swung a tool yet
        // that is after the first rule asks, and a pickaxe could not dig (found by Knack's first server rows).
        ItemAbilities.PICKAXE_DIG.name();
    }

    @Override
    public boolean can(final ItemStack stack, final ItemAbility ability) {
        Objects.requireNonNull(ability, "ability");
        return stack != null && !stack.isEmpty() && stack.canPerformAction(ability);
    }

    @Override
    public boolean correctFor(final ItemStack stack, final BlockState state) {
        Objects.requireNonNull(state, "state");
        return stack != null && !stack.isEmpty() && stack.isCorrectToolForDrops(state);
    }

    @Override
    public Optional<ItemAbility> ability(final String name) {
        Objects.requireNonNull(name, "name");
        for (final ItemAbility a : ItemAbility.getActions()) {
            if (a.name().equals(name)) return Optional.of(a);
        }
        return Optional.empty();
    }

    /**
     * {@code {"type": "heddle:tool_can", "ability": "pickaxe_dig"}}: whether the context's item stack (or its subject's)
     * can perform the ability. The name is kept and looked up each time the rule is tested, since a mod may make its
     * ability late; while no mod has made it, the rule answers no and logs once. It answers on a client (it reads only
     * the stack).
     */
    public ConditionType toolCan() {
        return new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject settings, final RuleReader reader) {
                final JsonElement e = settings.get("ability");
                if (e == null) return DataResult.error(() -> "ability: missing (an item ability's name, such as pickaxe_dig)");
                if (!(e instanceof JsonPrimitive p) || !p.isString() || p.getAsString().isBlank()) {
                    return DataResult.error(() -> "ability: an item ability's name, such as pickaxe_dig, not " + e);
                }
                final String name = p.getAsString();
                final AtomicBoolean logged = new AtomicBoolean();
                return DataResult.success(new ToolCan(settings, ctx -> {
                    final Optional<ItemStack> held = ctx.item();          // never ItemStack.EMPTY here: it would load the item registry in a plain test
                    final ItemStack stack = held.orElse(null);
                    if (stack == null || stack.isEmpty()) return Verdict.no(Component.translatableWithFallback("heddle.condition.tool_can.none", "No item here"));
                    final Optional<ItemAbility> ability = ability(name);
                    if (ability.isEmpty()) {
                        if (logged.compareAndSet(false, true)) LOG.warn("Heddle: heddle:tool_can names the ability {}, which no loaded mod has made; it answers no", name);
                        return Verdict.no(Component.translatableWithFallback("heddle.condition.tool_can.unknown", "No tool can do %s", name));
                    }
                    return can(stack, ability.get()) ? Verdict.yes()
                            : Verdict.no(Component.translatableWithFallback("heddle.condition.tool_can", "%s cannot do %s", stack.getHoverName(), name));
                }, () -> Component.translatableWithFallback("heddle.condition.tool_can.says", "the item can do \"%s\"", RuleWords.plain(name))));
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }

            @Override
            public boolean readsStackAlone(final JsonObject settings) {
                return true;
            }
        };
    }

    /** A tool_can rule: its settings as read, and its test. */
    private record ToolCan(JsonElement source, java.util.function.Function<dev.acemagex.heddle.api.RuleContext, Verdict> fn,
            java.util.function.Supplier<Component> words) implements Condition {
        @Override
        public Component says() {
            return words.get();
        }

        @Override
        public Verdict test(final dev.acemagex.heddle.api.RuleContext ctx) {
            return fn.apply(ctx);
        }

        @Override
        public boolean answersOnClient() {
            return true;
        }
    }
}
