package net.faetouched.faults;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Gives one Create item the fault named by {@code -Dfaetouched.fault} (hash, key, absent, tail or half), just before
 * Create builds its advancements, so {@code create_item_rescue} can be proved on a real server. For tests only.
 */
@Mod("faetouched_faults")
public final class FaultMod {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_faults");
    private static final String FAULT = System.getProperty("faetouched.fault", "none");
    private static final ResourceLocation ITEM =
            ResourceLocation.parse(System.getProperty("faetouched.fault.item", "create:chocolate_bucket"));
    private static final Set<ResourceLocation> SKIPPED = new HashSet<>();
    private static boolean reached;

    public FaultMod(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, FaultMod::beforeAdvancements);
    }

    /** Whether Registrate must skip this entry now; each entry is skipped once, so a later try goes through. */
    public static boolean skip(ResourceKey<?> kind, ResourceLocation name) {
        if (kind != Registries.ITEM || !name.getNamespace().equals(ITEM.getNamespace())) {
            return false;
        }
        reached |= name.equals(ITEM);
        boolean chosen = FAULT.equals("absent") && name.equals(ITEM) || FAULT.equals("tail") && reached;
        return chosen && SKIPPED.add(name);
    }

    private static void beforeAdvancements(RegisterEvent event) {
        if (event.getRegistry() != BuiltInRegistries.TRIGGER_TYPES) {
            return;
        }
        MappedRegistry<Item> items = (MappedRegistry<Item>) BuiltInRegistries.ITEM;
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ITEM);
        try {
            switch (FAULT) {
                case "hash" -> Faults.hash(items, key);
                case "key" -> Faults.secondKey(items, key);
                case "half" -> Faults.halfRemoved(items, key);
                default -> {
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the fault could not be made", e);
        }
        LOG.info("fault {} on {}: found by key {}, by name {}, skipped {}", FAULT, ITEM, items.containsKey(key),
                items.containsKey(ITEM), SKIPPED.size());
    }
}
