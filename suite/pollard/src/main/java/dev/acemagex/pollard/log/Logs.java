package dev.acemagex.pollard.log;

import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import com.dtteam.dynamictrees.tree.species.Species;
import dev.acemagex.pollard.Pollard;
import dev.acemagex.pollard.rules.Carrying;
import dev.acemagex.pollard.rules.Split;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.WoodShare;
import dev.acemagex.pollard.tree.Felling;
import dev.acemagex.pollard.tree.Graded;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Pollard's felled logs: their kind of entity, and what Dynamic Trees knows of their wood. */
public final class Logs {

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Pollard.MOD_ID);
    private static final String NAME = "felled_log";

    public static final Supplier<EntityType<FelledLog>> FELLED_LOG = ENTITIES.register(NAME, () -> EntityType.Builder.<FelledLog>of(FelledLog::new, MobCategory.MISC)
            .sized(0.5F, 0.5F).fireImmune().clientTrackingRange(10).updateInterval(20).setShouldReceiveVelocityUpdates(false).build(NAME));

    /** How a log is moved by hand ({@code data/pollard/data_maps/entity_type/carrying.json}); with no entry for it nobody can move one. */
    static final DataMapType<EntityType<?>, Carrying> CARRYING = DataMapType.builder(ResourceLocation.fromNamespaceAndPath(Pollard.MOD_ID, "carrying"), Registries.ENTITY_TYPE, Carrying.CODEC).build();

    private Logs() {
    }

    public static void register(final IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(RegisterDataMapTypesEvent.class, e -> e.register(CARRYING));
    }

    /** Its wood as a block of a branch: what splinters fly, and what a tool is measured against. */
    static BlockState bark(final Timber timber) {
        final BranchBlock branch = Species.findSpecies(timber.species()).getFamily().getValidBranchBlock(0);
        return branch == null ? Blocks.OAK_LOG.defaultBlockState() : branch.defaultBlockState();
    }

    /** What its stem comes to, split so with this tool. */
    static Timber.Riven riven(final Level level, final Timber timber, final Split into, final ItemStack tool) {
        final Species species = Species.findSpecies(timber.species());
        return timber.riven(into.length(), into.radius(), Felling.worked(level, species, tool), Felling.least(species));
    }

    /** So much of its wood comes off, for this tool as much as chopping the tree would have given, and drops here. */
    static void drop(final ServerLevel level, final Timber timber, final WoodShare.Piece off, final Vec3 at, final ItemStack tool) {
        drop(level, timber, off, new Timber.Riven(0, new int[0]), List.of(), at, tool);
    }

    /** The same, but for what was made of it, which is given in its place. */
    static void drop(final ServerLevel level, final Timber timber, final WoodShare.Piece off, final Timber.Riven riven, final List<ItemStack> made, final Vec3 at, final ItemStack tool) {
        final BlockPos here = BlockPos.containing(at);
        final List<ItemStack> all = new ArrayList<>(made);
        all.addAll(Felling.wood(level, Species.findSpecies(timber.species()), off, tool, riven.paid()));
        for (final ItemStack stack : Graded.wood(level, here, timber.soundness(), all)) FallingTreeEntity.spawnItemAsEntity(level, here, stack);
    }
}
