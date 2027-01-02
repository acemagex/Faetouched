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
 * @param giving    the blocks that give off gas
 */
public record Gear(List<Fluid> fluids, List<Collecting.Source> sources, Map<Block, List<Sensor>> sensors, Map<Item, Map<Integer, String>> detectors,
                   Map<Block, Giving> giving) {

    /** @param rounds a reading every so many rounds of {@link Sensing} */
    record Sensor(String id, Reading.Ask ask, int rounds, String property) {
    }

    /**
     * {@link Definitions.Emission} with the game's own things.
     *
     * @param turnsInto null if it stays
     */
    public record Giving(int gas, boolean rising, int layers, double chance, Block turnsInto, double turnChance) {
    }

    public static Gear of(final Definitions d, final List<Fluid> fluids) {
        final Map<Block, List<Sensor>> sensors = new HashMap<>();
        for (final Definitions.Sensor s : d.sensors()) {
            final IntSet gases = numbers(d, s.gases());
            if (!gases.isEmpty()) {
                sensors.computeIfAbsent(block(s.block()), b -> new ArrayList<>())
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
        final Map<Block, Giving> giving = new HashMap<>();
        for (final Definitions.Emission e : d.emissions()) {
            final int number = d.gasIndex(e.gas());
            if (number >= 0) {
                giving.put(block(e.block()), new Giving(number, d.gases().get(number).motion().rising(), e.layers(), e.chance(),
                        e.turnsInto() == null ? null : block(e.turnsInto()), e.turnChance()));
            }
        }
        return new Gear(List.copyOf(fluids), Collecting.sources(d), sensors, detectors, giving);
    }

    private static Block block(final String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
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
