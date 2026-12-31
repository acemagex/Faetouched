package net.faetouched.faults;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.apache.logging.log4j.LogManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Proves {@code registrate_table_lock} and {@code create_item_rescue} on a real server, by the fault that
 * {@code -Dfaetouched.fault} names. "race" brings two threads together before Create's list is written, and leaves the
 * write alone (see {@link Race}). "absent", "tail" and "broken" have Registrate pass over an item, or every item from
 * there on, "broken" with a repair that fails; {@code -Dfaetouched.fault.kind} names another kind than
 * items. "lost" takes the item from the registry after the early check, when Create next asks its holder for it;
 * "quiet" takes it right after that check, asked for or not. Whatever the fault, what the registry lacks is
 * counted; {@code -Dfaetouched.fault.stop=true} ends the game right after that, for many starts in a row. For tests
 * only.
 */
@Mod("faetouched_faults")
public final class FaultMod {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_faults");
    private static final String FAULT = System.getProperty("faetouched.fault", "none");
    private static final ResourceLocation ITEM =
            ResourceLocation.parse(System.getProperty("faetouched.fault.item", "create:chocolate_bucket"));
    private static final ResourceLocation KIND =
            ResourceLocation.parse(System.getProperty("faetouched.fault.kind", "minecraft:item"));
    private static final boolean STOP = Boolean.getBoolean("faetouched.fault.stop");
    private static final Set<ResourceLocation> SKIPPED = new HashSet<>();
    private static boolean reached;
    private static int retried;
    private static volatile boolean armed;

    public FaultMod(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, FaultMod::beforeAdvancements);
        bus.addListener(EventPriority.LOWEST, FaultMod::afterAdvancements);
        bus.addListener(FaultMod::afterRegistration);
        NeoForge.EVENT_BUS.addListener(Trough::register);
        NeoForge.EVENT_BUS.addListener(Trough::tick);
        NeoForge.EVENT_BUS.addListener(Guest::register);
        NeoForge.EVENT_BUS.addListener(LeftRunning::register);
        if (!Losses.ASKED.isEmpty()) {
            NeoForge.EVENT_BUS.addListener(Losses::run);
        }
    }

    /**
     * Whether Registrate must skip this entry now. Each is skipped once, so a later try goes through, but with the
     * fault "broken" (a tail) the last of them fails then.
     */
    public static boolean skip(ResourceKey<?> kind, ResourceLocation name) {
        if (!kind.location().equals(KIND) || !name.getNamespace().equals(ITEM.getNamespace())) {
            return false;
        }
        reached |= name.equals(ITEM);
        boolean chosen = FAULT.equals("absent") && name.equals(ITEM) || (FAULT.equals("tail") || FAULT.equals("broken")) && reached;
        if (!chosen || SKIPPED.add(name)) {
            return chosen;
        }
        if (FAULT.equals("broken") && ++retried == SKIPPED.size()) {
            throw new IllegalStateException("made to fail: " + name);
        }
        return false;
    }

    /** Whether this holder must lose what it just looked up. Once, with the fault "lost", right after the check. */
    public static boolean forget(ResourceKey<?> key) {
        if (!armed || !key.isFor(Registries.ITEM) || !key.location().equals(ITEM)) {
            return false;
        }
        armed = false;
        unfindItem();
        return true;
    }

    private static void unfindItem() {
        try {
            Faults.unfind((MappedRegistry<Item>) BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ITEM));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the fault could not be made", e);
        }
    }

    /** Just before a Registrate table takes an entry. */
    public static void beforeWrite(String owner, ResourceKey<?> type, String name) {
        if (owner.equals("create")) {
            Race.beforeWrite(type, name, FAULT.equals("race"));
        }
    }

    private static void beforeAdvancements(RegisterEvent event) {
        if (event.getRegistry() != BuiltInRegistries.TRIGGER_TYPES) {
            return;
        }
        Race.report(LOG);
        armed = FAULT.equals("lost");
        LOG.info("fault {} on {}: in the registry {}, skipped {}", FAULT, ITEM, BuiltInRegistries.ITEM.containsKey(ITEM),
                SKIPPED.size());
    }

    /** The last to hear of it, so Create and its check are done. */
    private static void afterAdvancements(RegisterEvent event) {
        if (event.getRegistry() == BuiltInRegistries.TRIGGER_TYPES && FAULT.equals("quiet")) {
            unfindItem();
            LOG.info("fault {} on {}: after the early check, in the registry {}", FAULT, ITEM, BuiltInRegistries.ITEM.containsKey(ITEM));
        }
    }

    /** A block that was asked for its item before it had one hands out air for good. */
    private static void afterRegistration(FMLCommonSetupEvent event) {
        List<Block> wrong = BuiltInRegistries.BLOCK.stream()
                .filter(block -> block.asItem() == Items.AIR && Item.byBlock(block) != Items.AIR).toList();
        LOG.info("fault {} on {}: blocks that hand out air instead of their item: {} {}", FAULT, ITEM, wrong.size(), wrong);
        LOG.info("fault {} on {}: at setup, in the registry {}", FAULT, ITEM, BuiltInRegistries.ITEM.containsKey(ITEM));
        if (STOP) {
            LogManager.shutdown();
            Runtime.getRuntime().halt(0);
        }
    }
}
