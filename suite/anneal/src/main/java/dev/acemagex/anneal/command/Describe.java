package dev.acemagex.anneal.command;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Charge;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.BloomeryEntity;
import dev.acemagex.anneal.station.HearthEntity;
import dev.acemagex.anneal.station.StationEntity;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** A piece in one line of figures, worked out on the side that asks: the server's and a client's lines should be the same. */
public final class Describe {

    private Describe() {
    }

    /** The piece on the station a player looks at, else the one in their main hand. */
    public static Component looked(final Player player, final String side) {
        if (player == null) return Component.translatable("anneal.look.nothing");
        final HitResult hit = player.pick(player.blockInteractionRange(), 1, false);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            final BlockPos pos = block.getBlockPos();
            if (player.level().getBlockEntity(pos) instanceof StationEntity station) return Component.literal(side + ": " + station(station));
            if (player.level().getBlockEntity(pos) instanceof BloomeryEntity furnace) return Component.literal(side + ": " + bloomery(furnace));
        }
        return Reading.inAir(AnnealData.of(player.level()), player.getMainHandItem(), player.level().getGameTime())
                .<Component>map(r -> Component.literal(side + ": " + piece(r))).orElseGet(() -> Component.translatable("anneal.look.nothing"));
    }

    public static String station(final StationEntity station) {
        final Optional<Reading> r = station.reading();
        final String fire = station instanceof HearthEntity hearth
                ? String.format(Locale.ROOT, "; the fire is %.0f degrees above its own, with fuel for %d ticks, %s ready", hearth.extra(), hearth.lasts(), hearth.fuel())
                : station instanceof AnvilEntity anvil && !anvil.pattern().isEmpty() ? "; the pattern " + anvil.pattern() + " stands on its " + anvil.side() + " side" : "";
        return r.map(Describe::piece).orElseGet(() -> station.held().isEmpty() ? "empty" : station.held().toString()) + fire;
    }

    /** What a bloomery holds and how its fire stands. */
    public static String bloomery(final BloomeryEntity furnace) {
        final String holds = furnace.burn().map(burn -> {
            final Charge c = burn.charge();
            return furnace.rules().map(rules -> String.format(Locale.ROOT, "%s burning at %.0f degrees, %s (%s)", furnace.file().orElseThrow(), burn.flame(rules.furnace(), rules.smelt()),
                            rules.metal().band(burn.flame(rules.furnace(), rules.smelt())).name(), burn.resting(rules.furnace(), rules.smelt()) ? "resting" : burn.starved() ? "out of fuel" : "at work"))
                    .orElse("burning, its files not loaded") + String.format(Locale.ROOT, ", layers %d/%d, the next at %d ticks, purity %d, burnt %d ticks, told %d, fuel for %d ticks, drifting by %.0f degrees",
                    c.made(), c.layers(), c.formed(), c.purity(), burn.burnt(), burn.told(), burn.fuel(), burn.drift());
        }).orElseGet(() -> furnace.file().map(f -> f + " not lit, layers to smelt " + furnace.unformed() + ", pieces " + furnace.pieces().size()).orElse("empty"));
        return holds + "; fuel slot " + furnace.fuel();
    }

    public static String piece(final Reading r) {
        return String.format(Locale.ROOT, "%s at %.0f degrees, %s (colour #%06X, glow %.2f), blows %d/%d, heats %d, cracks %d/%d, burnt %d/%d ticks, forged so far %.2f of at most %.2f%s",
                r.state().work(), r.now().degrees(), r.band().name(), r.metal().colour(r.now().degrees()), r.metal().glow(r.now().degrees()),
                r.now().blows(), r.work().shaping().blows(), r.now().heats(), r.now().cracks(), r.work().shaping().crack().most(),
                r.now().burnt(), r.work().shaping().burn().most(), r.forging(), r.metal().best().at(r.purity()), quenched(r));
    }

    /** Nothing for a piece that was never in a bath. */
    private static String quenched(final Reading r) {
        final Quenched q = r.now().quenched();
        if (q.equals(Quenched.NEVER)) return "";
        return String.format(Locale.ROOT, ", hard %.2f, warp %.2f, temper %s", q.hardness(), q.warp(), r.temper() < 0 ? "none" : r.metal().temper().colours().get(r.temper()).name());
    }
}
