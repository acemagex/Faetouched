package dev.acemagex.qualia.carry;

import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualeValue;
import dev.acemagex.qualia.value.StackValues;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Runs carry rules on real stacks: the one function {@link dev.acemagex.qualia.api.QualiaApi#carry}, the made notice's
 * listener and the script binding all reach. Inputs are read through the context (each input put in it as its item or
 * fluid), so a value that changes over time arrives here too; outputs are written in place by Qualia's ordinary write.
 */
public final class Carrying {

    private final QualiaCore core;
    private final CarryRules rules;

    public Carrying(final QualiaCore core, final CarryRules rules) {
        this.core = core;
        this.rules = rules;
    }

    public CarryRules rules() {
        return rules;
    }

    /** Whether an ID selector names a registered item or fluid. */
    public static boolean isRegistered(final Selector s) {
        return s.kind() == Carrier.ITEM ? BuiltInRegistries.ITEM.containsKey(s.id()) : BuiltInRegistries.FLUID.containsKey(s.id());
    }

    /** The made notice: runs the rule whose target is the notice's process. */
    public void onMade(final MadeEvent e) {
        run(e.process(), e.consumedItems(), e.consumedFluids(), e.outputs(), e.context());
    }

    /**
     * Runs the target's rule on the outputs, in place.
     *
     * @return how many output stacks received a value (0: no rule, or nothing matched)
     */
    public int run(final ResourceLocation target, final List<ItemStack> inputItems, final List<FluidStack> inputFluids, final Outputs outputs, final RuleContext ctx) {
        final Optional<CarryRule> found = rules.forTarget(target);
        if (found.isEmpty()) return 0;
        final CarryRule rule = found.get();
        final List<Object> inputs = new ArrayList<>(inputItems);
        inputs.addAll(inputFluids);
        final List<Object> outs = new ArrayList<>(outputs.items());
        outs.addAll(outputs.fluids());
        // a caller's named slots are outputs too (0.4.0), reached only by a {"slot": name} selector (CarryRule.anyMatch)
        final java.util.IdentityHashMap<Object, String> slots = new java.util.IdentityHashMap<>();
        for (final String name : outputs.names()) {
            final Object s = outputs.item(name).<Object>map(x -> x).or(() -> outputs.fluid(name).map(x -> x)).orElse(null);
            if (s == null || slots.containsKey(s)) continue;
            slots.put(s, name);
            outs.add(s);
        }
        return rule.run(inputs, outs, units(ctx, slots), (entry, why) -> rules.warnOnce(rule, entry, why));
    }

    private CarryRule.Units<Object> units(final RuleContext ctx, final java.util.Map<Object, String> slots) {
        return new CarryRule.Units<>() {
            @Override
            public Optional<String> slotOf(final Object stack) {
                return Optional.ofNullable(slots.get(stack));
            }

            @Override
            public double draw() {
                return ctx.random().nextDouble();
            }

            @Override
            public java.util.OptionalDouble evaluate(final dev.acemagex.heddle.api.Quantity number, final java.util.Map<String, Object> named) {
                final RuleContext.Builder b = ctx.toBuilder();
                for (final java.util.Map.Entry<String, Object> n : named.entrySet()) {
                    if (ctx.subject(n.getKey()).isPresent()) continue;   // the caller's own name wins
                    if (n.getValue() instanceof ItemStack i) b.itemSubject(n.getKey(), i);
                    else if (n.getValue() instanceof FluidStack f) b.fluidSubject(n.getKey(), f);
                }
                final double v = number.value(b.build());
                return Double.isFinite(v) ? java.util.OptionalDouble.of(v) : java.util.OptionalDouble.empty();
            }

            @Override
            public Carrier kind(final Object stack) {
                return StackValues.carrierOf(stack).orElseThrow(() -> new IllegalArgumentException("not an item or a fluid stack: " + stack));
            }

            @Override
            public boolean isEmpty(final Object stack) {
                return StackValues.isEmptyStack(stack);
            }

            @Override
            public boolean matches(final Selector s, final Object stack) {
                if (s.match() == Selector.Match.ANY) return true;
                if (stack instanceof ItemStack i) {
                    return s.match() == Selector.Match.ID ? BuiltInRegistries.ITEM.getKey(i.getItem()).equals(s.id()) : i.is(TagKey.create(Registries.ITEM, s.id()));
                }
                final FluidStack f = (FluidStack) stack;
                return s.match() == Selector.Match.ID ? BuiltInRegistries.FLUID.getKey(f.getFluid()).equals(s.id()) : f.is(TagKey.create(Registries.FLUID, s.id()));
            }

            @Override
            public long amount(final Object stack) {
                return stack instanceof ItemStack i ? i.getCount() : ((FluidStack) stack).getAmount();
            }

            @Override
            public int read(final Object stack, final Quale quale) {
                final RuleContext.Builder b = ctx.toBuilder().item(null).fluid(null);
                final Carrier kind = kind(stack);
                if (stack instanceof ItemStack i) b.item(i);
                else b.fluid((FluidStack) stack);
                return core.value(b.build(), kind, quale.id()).map(QualeValue::value).orElse(quale.defaultValue());
            }

            @Override
            public DataResult<Unit> write(final Object stack, final Quale quale, final int value) {
                return core.set(stack, kind(stack), quale.id(), value);
            }
        };
    }
}
