package dev.acemagex.trellis.wiring;

import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.trellis.core.rules.BeginCheck;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.world.Boards;
import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.SeedItem;
import dev.acemagex.trellis.core.world.TrellisData;
import dev.acemagex.trellis.core.world.Unlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** Beginning a garden, however it was asked for: by hand in {@link SeedSockets}, or by the test host's command. Server thread. */
public final class GardenBegins {

    /** A holder farther than this from the plot loses their place (Stint's rule for a session), so nobody begins one from there. */
    private static final double NEAR = 8;

    private GardenBegins() {
    }

    /**
     * Begins a garden on the ground between two corners with four of the player's own seeds. Empty when it began, the
     * seeds taken; else why not, with nothing changed: no block, no seed, no record, nobody's place.
     */
    public static Optional<Component> begin(final ServerPlayer player, final BlockPos a, final BlockPos b, final List<String> four) {
        final ServerLevel level = player.serverLevel();
        final BlockPos o = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
        final int width = Math.abs(a.getX() - b.getX()) + 1;
        final int depth = Math.abs(a.getZ() - b.getZ()) + 1;
        if (new AABB(o.getX(), o.getY(), o.getZ(), o.getX() + width, o.getY() + 3, o.getZ() + depth).distanceToSqr(player.position()) > NEAR * NEAR) {
            return no("trellis.refuse.begin.far");
        }
        // begun on a garden's own rectangle, Stint would take the player into it
        if (Boards.at(level, o).isPresent()) return no("trellis.refuse.begin.overlap");
        final String stake = GardeningTool.stakeProblem(level, a, b);
        if (stake != null) return no(stake);
        final GardenData data = TrellisData.get();
        final BeginCheck.Result check = BeginCheck.check(four, width, depth, data);
        if (!check.ok()) return no(check.refused());
        if (BeginCheck.locked(four, Unlocks.get(player), data)) return no("trellis.refuse.begin.locked");
        final List<ItemStack> seeds = new ArrayList<>();
        for (final String species : four) {
            final Optional<ItemStack> s = player.getInventory().items.stream().filter(i -> !i.isEmpty() && species.equals(SeedItem.species(i))).findFirst();
            if (s.isEmpty()) return no("trellis.refuse.begin.seeds");
            seeds.add(s.get());
        }
        // a plot staked again is another board: the world's seed, the corner, and when
        final long seed = level.getSeed() ^ o.asLong() * 0x9E3779B97F4A7C15L ^ level.getGameTime() * 0xC2B2AE3D27D4EB4FL;
        final BoundingBox box = BoundingBox.fromCorners(o, o.offset(width - 1, 2, depth - 1));
        return switch (StintApi.stints().begin(player, TrellisWiring.PLOT, new Touched.Box(box), new GardenBegin(four, seed))) {
            case StintStart.Begun begun -> {
                // consumed by the garden, and never given back, won or lost (C14)
                for (final ItemStack s : seeds) s.shrink(1);
                yield Optional.empty();
            }
            case StintStart.Refused r -> Optional.of(r.reason());
            default -> no("trellis.refuse.begin.overlap");
        };
    }

    private static Optional<Component> no(final String key) {
        return Optional.of(Component.translatable(key));
    }
}
