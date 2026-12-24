package net.faetouched.faults;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Does in a real server what loses a player's items, and counts them before and after ({@code -Dfaetouched.loss}, a
 * name or several with commas). It uses no code of Fixes, so that a start without the fix shows the loss.
 */
final class Losses {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_losses");
    static final String ASKED = System.getProperty("faetouched.loss", "");

    static void run(ServerStartedEvent event) {
        for (String loss : ASKED.split(",")) {
            try {
                switch (loss) {
                    case "chest_boat" -> chestBoat(event.getServer());
                    case "fermenter" -> FermenterLoss.run(event.getServer().overworld());
                    case "deployer" -> DeployerLoss.run(event.getServer().overworld());
                    default -> LOG.error("LOSS {}: no such test", loss);
                }
            } catch (Exception | LinkageError e) {
                LOG.error("LOSS {}: the test itself failed", loss, e);
            }
        }
    }

    /** One boat saved and loaded as its chunk would do it, then the same boat sent through to the Nether. */
    private static void chestBoat(MinecraftServer server) {
        ServerLevel world = server.overworld();
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("biomesoplenty:chest_boat"));
        Entity boat = type.create(world);
        boat.setPos(world.getSharedSpawnPos().above(2).getCenter());
        Container chest = (Container) boat;
        chest.setItem(0, new ItemStack(Items.DIAMOND, 64));
        chest.setItem(26, new ItemStack(Items.NETHERITE_PICKAXE));
        world.addFreshEntity(boat);
        int before = count(chest);

        CompoundTag saved = new CompoundTag();
        boat.save(saved);
        Entity loaded = EntityType.create(saved, world).orElseThrow();
        report("chest_boat reloaded", before, count((Container) loaded));

        ServerLevel nether = server.getLevel(Level.NETHER);
        Entity there = boat.changeDimension(new DimensionTransition(nether, boat, DimensionTransition.DO_NOTHING));
        report("chest_boat through a portal", before, count((Container) there));
    }

    private static int count(Container container) {
        int items = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            items += container.getItem(slot).getCount();
        }
        return items;
    }

    static void report(String what, int before, int after) {
        LOG.info("LOSS {}: {} items before, {} after: {}", what, before, after, before == after ? "KEPT" : "LOST");
    }

    private Losses() {
    }
}
