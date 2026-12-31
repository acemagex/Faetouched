package dev.acemagex.handandhearth.page;

import dev.acemagex.handandhearth.host.Telling;
import dev.acemagex.handandhearth.page.Page.Step;
import dev.acemagex.handandhearth.page.Page.Want;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Lasting;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.When;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.LongFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/** What a page says, as texts. */
public final class Words {

    private Words() {
    }

    /** What a dose wants. */
    public static MutableComponent want(final Want want) {
        return switch (want) {
            case Want.Takes(Lasting time, List<When> given, boolean best) -> with(time(time, best), given);
            case Want.Eats(String pool, OptionalLong least, OptionalLong most, List<When> given) ->
                    with(Component.translatable("handandhearth.page.eats", range(least, most, Telling::number, n -> Component.literal(Telling.number(n))), Telling.measure(pool)), given);
            case Want.Lacks(List<String> pools, Lasting time, List<When> given, boolean best) ->
                    with(Component.translatable("handandhearth.page.lacks", time(time, best), pools.stream().map(Telling::measure).reduce((a, b) -> Component.translatable("handandhearth.page.or", a, b)).orElseThrow()), given);
            case Want.Over(Want all, Lasting time, boolean best) -> Component.translatable("handandhearth.page.over", want(all), time(time, best));
            case Want.Carried(Want all) -> Component.translatable("handandhearth.page.carried", want(all));
        };
    }

    private static MutableComponent with(final MutableComponent what, final List<When> given) {
        final Optional<MutableComponent> all = given.stream().map(Words::when).reduce((a, b) -> Component.translatable("handandhearth.page.and", a, b));
        return all.isEmpty() ? what : Component.translatable("handandhearth.page.with", what, all.get());
    }

    /**
     * From so much to so much; the least alone where nothing is too much.
     *
     * @param bare a number without its unit, which the second has
     */
    private static MutableComponent range(final OptionalLong least, final OptionalLong most, final LongFunction<String> bare, final LongFunction<MutableComponent> each) {
        if (most.isEmpty()) return each.apply(least.orElse(0));
        if (least.isEmpty()) return Component.translatable("handandhearth.page.at_most", each.apply(most.getAsLong()));
        return least.equals(most) ? each.apply(most.getAsLong()) : Component.translatable("handandhearth.page.from_to", bare.apply(least.getAsLong()), each.apply(most.getAsLong()));
    }

    /** Going as fast as it can is the best where it has to take long enough, and the worst where it only must not take too long. */
    private static MutableComponent time(final Lasting time, final boolean best) {
        return best ? Component.translatable(time.least().isEmpty() ? "handandhearth.page.worst" : "handandhearth.page.best", time(time)) : time(time);
    }

    private static MutableComponent time(final Lasting time) {
        return range(time.least(), time.most(), String::valueOf, n -> Component.translatable("handandhearth.page.time." + time.unit(), n));
    }

    private static MutableComponent when(final When when) {
        final MutableComponent name = Telling.measure(when.of());
        final Span in = when.in();
        if (in.equals(Span.ANY)) return name;
        if (in.equals(Span.NONE)) return Component.translatable("handandhearth.page.none", name);
        if (in.max() == Long.MAX_VALUE) return Component.translatable("handandhearth.page.least", name, Telling.number(in.min()));
        if (in.min() == Long.MIN_VALUE) return Component.translatable("handandhearth.page.most", name, Telling.number(in.max()));
        return Component.translatable("handandhearth.page.within", name, Telling.number(in.min()), Telling.number(in.max()));
    }

    /** What a thing that comes off a stage was: how that stood, where it can stand one way or another. What comes off early is done, not short of anything. */
    public static MutableComponent off(final ResourceLocation process, final Step<?> step, final Fit fit) {
        return step.measured() && fit != Fit.TOO_LITTLE ? Telling.stands(process.toString(), step.name(), fit) : Telling.stage(process.toString(), step.name());
    }

    /** What a stage gives off, and that it has to get out where it spoils the work. */
    public static MutableComponent air(final Component gas, final boolean spoils) {
        return Component.translatable(spoils ? "handandhearth.page.gives_off.out" : "handandhearth.page.gives_off", gas);
    }

    /** All there is to say of a stage: its name, what it wants, and what it becomes by itself. */
    public static List<Component> step(final ResourceLocation process, final Step<?> step) {
        final List<Component> out = new ArrayList<>();
        out.add(Telling.stage(process.toString(), step.name()));
        step.wants().forEach(w -> out.add(want(w)));
        for (final Fit fit : Fit.values()) {
            if (step.goes().containsKey(fit)) out.add(Component.translatable(fit == Fit.TOO_MUCH ? "handandhearth.page.past" : "handandhearth.page.becomes", Telling.stage(process.toString(), step.goes().get(fit))));
        }
        return out;
    }
}
