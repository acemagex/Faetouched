package net.faetouched.faults;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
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
                    case "boat_leash" -> boatLeash(event.getServer().overworld());
                    case "fermenter" -> FermenterLoss.run(event.getServer().overworld());
                    default -> LOG.error("LOSS {}: no such test", loss);
                }
            } catch (RuntimeException | LinkageError e) {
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
        int before = kept(chest, chest);

        CompoundTag saved = new CompoundTag();
        boat.save(saved);
        Entity loaded = EntityType.create(saved, world).orElseThrow();
        report("chest_boat reloaded", before, kept(chest, (Container) loaded));

        Entity unopened = type.create(world);
        ((ContainerEntity) unopened).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        ((ContainerEntity) unopened).setLootTableSeed(7);
        CompoundTag savedUnopened = new CompoundTag();
        unopened.save(savedUnopened);
        ContainerEntity again = (ContainerEntity) EntityType.create(savedUnopened, world).orElseThrow();
        report("chest_boat with a loot table, reloaded", 1,
                again.getLootTable() == BuiltInLootTables.SIMPLE_DUNGEON && again.getLootTableSeed() == 7 ? 1 : 0);

        ServerLevel nether = server.getLevel(Level.NETHER);
        SimpleContainer sent = new SimpleContainer(chest.getContainerSize());
        for (int slot = 0; slot < sent.getContainerSize(); slot++) {
            sent.setItem(slot, chest.getItem(slot).copy());
        }
        Entity there = boat.changeDimension(new DimensionTransition(nether, boat, DimensionTransition.DO_NOTHING));
        report("chest_boat through a portal", before, kept(sent, (Container) there));
    }

    /** Boats tied to a fence, unloaded, loaded and ticked once. The game's own boat must keep its lead in every start. */
    private static void boatLeash(ServerLevel world) {
        BlockPos post = world.getSharedSpawnPos().above(2);
        for (String id : new String[] {"minecraft:boat", "biomesoplenty:boat", "biomesoplenty:chest_boat"}) {
            LeashFenceKnotEntity knot = LeashFenceKnotEntity.getOrCreateKnot(world, post);
            Entity boat = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id)).create(world);
            boat.setPos(post.east(2).getCenter());
            world.addFreshEntity(boat);
            ((Leashable) boat).setLeashedTo(knot, true);
            int before = ((Leashable) boat).getLeashHolder() == knot ? 1 : 0;

            CompoundTag saved = new CompoundTag();
            boat.save(saved);
            boat.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            Entity loaded = EntityType.create(saved, world).orElseThrow();
            if (!world.addFreshEntity(loaded)) {
                throw new IllegalStateException(id + ": the loaded boat did not get into the world");
            }
            loaded.tick();
            report("boat_leash, lead of " + id, before, ((Leashable) loaded).getLeashHolder() == knot ? 1 : 0);
            loaded.discard();
        }
    }

    /** How many items lie in {@code after} in the slot they had, unchanged. */
    private static int kept(Container before, Container after) {
        int items = 0;
        for (int slot = 0; slot < before.getContainerSize(); slot++) {
            if (ItemStack.matches(before.getItem(slot), after.getItem(slot))) {
                items += after.getItem(slot).getCount();
            }
        }
        return items;
    }

    static void report(String what, int before, int after) {
        LOG.info("LOSS {}: {} items before, {} after: {}", what, before, after, before > 0 && before == after ? "KEPT" : "LOST");
    }

    /** A test that ended in neither, so no line of it passes for a pass. */
    static void fail(String what, String why) {
        LOG.error("LOSS {}: FAILED: {}", what, why);
    }

    private Losses() {
    }
}
