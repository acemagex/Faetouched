package dev.acemagex.effluvia.gear;

import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.engine.Collecting;
import dev.acemagex.effluvia.engine.Reading;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

/**
 * What one data load says of the blocks and items that work with gas. A gas that Effluvia does not run is left out of each.
 *
 * @param fluids    the fluid of each gas, by the gas's number
 * @param sources   the blocks a collector draws gas from
 * @param sensors   the blocks that read gas
 * @param detectors the items that give a signal near gas: the signal of each gas, by its number
 */
public record Gear(List<Fluid> fluids, List<Collecting.Source> sources, Map<Block, List<Sensor>> sensors, Map<Item, Map<Integer, String>> detectors) {

    /** @param rounds a reading every so many rounds of {@link Sensing} */
    record Sensor(String id, Reading.Ask ask, int rounds, String property) {
    }

    public static Gear of(final Definitions d, final List<Fluid> fluids) {
        final Map<Block, List<Sensor>> sensors = new HashMap<>();
        for (final Definitions.Sensor s : d.sensors()) {
            final IntSet gases = numbers(d, s.gases());
            if (!gases.isEmpty()) {
                sensors.computeIfAbsent(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(s.block())), b -> new ArrayList<>())
                        .add(new Sensor(s.id(), new Reading.Ask(gases, s.faces(), s.minLayers(), s.minFaces(), s.spend()), Sensing.rounds(s.every()), s.property()));
            }
        }
        final Map<Item, Map<Integer, String>> detectors = new HashMap<>();
        for (final Definitions.Detector t : d.detectors()) {
            final Map<Integer, String> signals = new HashMap<>();
            t.signals().forEach((gas, signal) -> {
                final int number = d.gasIndex(gas);
                if (number >= 0) {
                    signals.put(number, signal);
                }
            });
            detectors.put(BuiltInRegistries.ITEM.get(ResourceLocation.parse(t.item())), signals);
        }
        return new Gear(List.copyOf(fluids), Collecting.sources(d), sensors, detectors);
    }

    private static IntSet numbers(final Definitions d, final Set<String> gases) {
        final IntSet numbers = new IntOpenHashSet();
        for (final String gas : gases) {
            final int number = d.gasIndex(gas);
            if (number >= 0) {
                numbers.add(number);
            }
        }
        return numbers;
    }
}
