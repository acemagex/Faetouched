package dev.acemagex.effluvia.guide;

import static dev.acemagex.effluvia.guide.Notes.line;
import static dev.acemagex.effluvia.guide.Notes.number;
import static dev.acemagex.effluvia.guide.Notes.seconds;

import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** What a recipe viewer says of one gas: how it moves, what it does to who stands in it, and the blocks and items that know it. */
public final class GasPage {

    private GasPage() {
    }

    public static List<Component> of(final GasFile gas, final Definitions all, final Names names) {
        final List<Component> out = new ArrayList<>();
        out.add(line(gas.motion().rising() ? "rises" : "sinks"));
        if (gas.settlesInto() != null) {
            out.add(line("settles", names.fluid(gas.settlesInto()), seconds(gas.motion().settleAfter())));
        }
        for (final GasFile.Effect effect : gas.effects()) {
            out.add(switch (effect) {
                case final GasFile.Potion p -> line("gives", names.effect(p.effect()), p.amplifier() + 1, p.seconds());
                case final GasFile.Damage d -> line("hurts", number(d.amount()), seconds(d.every()));
            });
        }
        all.masks().stream().filter(m -> m.gases().contains(gas.id())).forEach(m -> out.add(line("mask", names.item(m.item()))));
        all.detectors().stream().filter(d -> d.signals().containsKey(gas.id())).forEach(d -> out.add(line("detector", names.item(d.item()))));
        all.sensors().stream().filter(s -> s.gases().contains(gas.id())).forEach(s -> out.add(line("sensor", names.block(s.block()))));
        all.emissions().stream().filter(e -> e.gas().equals(gas.id())).forEach(e -> out.add(line("emission", names.block(e.block()))));
        all.intakes().stream().filter(i -> i.gas().equals(gas.id())).forEach(i -> {
            final Component when = Notes.when(i.when());
            final Component from = line("intake", names.block(i.block()));
            out.add(when == null ? from : Component.empty().append(from).append(" ").append(when));
        });
        return out;
    }
}
