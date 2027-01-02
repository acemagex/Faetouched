package dev.acemagex.cotter.contraption;

import com.google.common.collect.MapMaker;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The values of placed blocks go along with a contraption of Create's (suite/cotter/docs/contraptions.md): taken up just before Create
 * takes the block, saved with the contraption, and laid down where the block stands again. The patches of
 * {@code Contraption} and {@code AbstractContraptionEntity} call in here.
 *
 * <p>Where it can't be told whether a value would be lost or come twice, it is lost: a block that drops as an item because
 * it finds no room drops plain.
 *
 * <p>On the server's thread alone. What Create tells the clients of a contraption leaves the values out.
 */
public final class Riding {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String KEY = "cotter:placed";

    /** By the contraption itself, never by what it equals, and only for as long as somebody holds it. */
    private static final Map<Contraption, Cargo> ABOARD = new MapMaker().weakKeys().makeMap();

    private Riding() {
    }

    /**
     * Create is about to take this block out of the world.
     *
     * @param offset what the machine adds to the contraption's own place; only the mechanical piston does
     * @param byItself whether the contraption sees to this block itself: a piston and a cart assembler stay where they are
     */
    public static void taken(final Contraption contraption, final Level world, final BlockPos pos, final BlockPos offset, final BlockState block, final boolean byItself) {
        final Keeper keeper = Keepers.current();
        if (byItself || keeper == null || !(world instanceof ServerLevel level)) return;
        final CompoundTag kept = keeper.lift(level, pos);
        // Another block may have come there since: Create takes that one away too, and leaves it out of the contraption.
        if (kept != null && level.getBlockState(pos).is(block.getBlock())) ABOARD.computeIfAbsent(contraption, c -> new Cargo()).put(pos.subtract(contraption.anchor).subtract(offset), kept);
    }

    /** Create has written a contraption down; what goes to the clients stays as it is. */
    public static CompoundTag saved(final Contraption contraption, final CompoundTag nbt, final boolean forClients) {
        final Cargo cargo = forClients ? null : ABOARD.get(contraption);
        if (cargo != null) nbt.put(KEY, cargo.write());
        return nbt;
    }

    /** Create reads a contraption. Without Qualia too, so that what is saved stays until Qualia is back. */
    public static void read(final Contraption contraption, final CompoundTag nbt, final boolean forClients) {
        if (forClients || !nbt.contains(KEY, Tag.TAG_COMPOUND)) return;
        final Cargo cargo = Cargo.read(nbt.getCompound(KEY));
        if (cargo == null) LOG.warn("Cotter: a contraption's {} can't be read, so its blocks lose their values", KEY);
        else ABOARD.put(contraption, cargo);
    }

    /** Before Create sets the blocks down: what rides along, or null if it has set them down already and will do nothing. */
    @Nullable
    public static Cargo unload(final Contraption contraption) {
        if (contraption.disassembled) return null;
        final Cargo cargo = ABOARD.remove(contraption);
        return cargo == null ? new Cargo() : cargo;
    }

    /** After it: each block that stands where it should has its own again, and a plain one nothing that was left there. */
    public static void setDown(final Contraption contraption, @Nullable final Cargo cargo, final Level world, final StructureTransform transform) {
        final Keeper keeper = Keepers.current();
        if (cargo == null || keeper == null || !(world instanceof ServerLevel level)) return;
        for (final StructureBlockInfo block : contraption.getBlocks().values()) {
            final BlockPos to = transform.apply(block.pos());
            final BlockState there = level.getBlockState(to);
            if (there.is(block.state().getBlock()) && !stoodThere(block.state(), there, level, to)) keeper.lay(level, to, cargo.get(block.pos()));
        }
    }

    /**
     * Create drops a block that nothing bumps into where one stands that has a shape, as an open gate where a closed one
     * is. That one never moved, and what it has is its own.
     */
    private static boolean stoodThere(final BlockState rode, final BlockState there, final ServerLevel level, final BlockPos at) {
        return rode.getCollisionShape(level, at).isEmpty() && !there.getCollisionShape(level, at).isEmpty();
    }
}
