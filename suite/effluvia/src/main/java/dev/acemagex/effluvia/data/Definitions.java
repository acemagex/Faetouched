package dev.acemagex.effluvia.data;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Everything the loaded data files say. It never changes; a reload makes a new one.
 *
 * @param gases     by id; a gas's place here is its number in cell codes, which are never saved
 * @param reactions in the order they are tried
 * @param bleaches  in the order they are tried
 */
public record Definitions(List<GasFile> gases, List<Reaction> reactions, List<Intake> intakes, List<Sensor> sensors,
                          List<Mask> masks, List<Detector> detectors, List<Bleach> bleaches, List<Emission> emissions) {

    public static final Definitions EMPTY = new Definitions(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());

    public Definitions {
        gases = List.copyOf(gases);
        reactions = reactions.stream().sorted(Comparator.comparingInt(Reaction::order).thenComparing(Reaction::id)).toList();
        intakes = List.copyOf(intakes);
        sensors = List.copyOf(sensors);
        masks = List.copyOf(masks);
        detectors = List.copyOf(detectors);
        bleaches = bleaches.stream().sorted(Comparator.comparingInt(Bleach::order).thenComparing(Bleach::id)).toList();
        emissions = List.copyOf(emissions);
    }

    /** A gas's number, or -1. */
    public int gasIndex(final String id) {
        for (int i = 0; i < gases.size(); i++) {
            if (gases.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    /** The rule a blast sets off in a gas, whatever else that rule asks for: its first with an explosion. Null if it has none. */
    public Reaction ignition(final String gas) {
        return reactions.stream().filter(r -> r.gas().equals(gas) && r.burst() instanceof Reaction.Explosion).findFirst().orElse(null);
    }

    /** These definitions with only some of the gases, and only the reactions that need no other. */
    public Definitions only(final Predicate<GasFile> kept) {
        final List<GasFile> some = gases.stream().filter(kept).toList();
        final Set<String> ids = some.stream().map(GasFile::id).collect(Collectors.toSet());
        return new Definitions(some, reactions.stream().filter(r -> ids.containsAll(r.gases())).toList(), intakes, sensors, masks, detectors, bleaches,
                emissions);
    }

    /**
     * A collector touching {@code block} draws {@code gas} from it, a layer every {@code every} ticks on average for each
     * face, where all of {@code when} holds at the block.
     */
    public record Intake(String id, String gas, String block, int every, List<Condition> when) {
        public Intake {
            when = List.copyOf(when);
        }
    }

    /**
     * A block that reads the gas against it.
     *
     * @param faces     the faces read, by name
     * @param minLayers layers a face's cell needs to count
     * @param minFaces  faces that must count
     * @param spend     layers a reading that is met takes, fullest cell first
     * @param every     ticks between two readings
     * @param property  a boolean property of the block that shows the reading, or null
     */
    public record Sensor(String id, String block, Set<String> gases, List<String> faces, int minLayers, int minFaces, int spend,
                         int every, String property) {
        public Sensor {
            gases = Set.copyOf(gases);
            faces = List.copyOf(faces);
        }
    }

    /**
     * What a block that gives off gas does at each random tick.
     *
     * @param layers     put into the cells against it
     * @param chance     that it gives them
     * @param turnsInto  the block it is in the end, or null if it stays
     * @param turnChance that it becomes that now
     */
    public record Emission(String id, String block, String gas, int layers, double chance, String turnsInto, double turnChance) {
    }

    /** An item that, worn on the head, spares its wearer everything these gases do. */
    public record Mask(String id, String item, Set<String> gases) {
        public Mask {
            gases = Set.copyOf(gases);
        }
    }

    /** An item that, held, gives a signal for each of these gases nearby: gas id to signal name. */
    public record Detector(String id, String item, Map<String, String> signals) {
        public Detector {
            signals = Map.copyOf(signals);
        }
    }

    /** Bleaching turns {@code from} (an id or a tag) into {@code to}, but never a block in {@code except}. The first that fits decides. */
    public record Bleach(String id, int order, String from, String to, Set<String> except) {
        public Bleach {
            except = Set.copyOf(except);
        }
    }
}
