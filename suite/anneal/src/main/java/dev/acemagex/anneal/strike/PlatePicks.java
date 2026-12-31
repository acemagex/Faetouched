package dev.acemagex.anneal.strike;

import dev.acemagex.anneal.Anneal;
import dev.acemagex.anneal.data.Plate;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.StationBlock;
import dev.acemagex.anneal.station.TurnPlate;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A press of the attack key on a plate that lies on an anvil ({@code anneal:plate}): the point the client's crosshair met, taken
 * into the plate's frame by the turn the server knows. The scene's place is the three blocks each way about the anvil, since only
 * a point in such a zone is told exactly.
 */
public final class PlatePicks implements PickHandler {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Anneal.MOD_ID, "plate");
    public static final String VOLUME = "plate";
    private static final Vec3i ABOUT = new Vec3i(1, 0, 1);
    private static final Vec3i SIZE = new Vec3i(3, 3, 3);

    public static TargetIdentity target(final ResourceKey<Level> dimension, final BlockPos anvil) {
        return TargetIdentity.of(ID, dimension, new TargetId.Zone(anvil.subtract(ABOUT), SIZE));
    }

    /** The anvil a scene is about. */
    public static Optional<BlockPos> anvil(final TargetIdentity target) {
        return target.id() instanceof TargetId.Zone zone && zone.size().equals(SIZE) ? Optional.of(zone.corner().offset(ABOUT)) : Optional.empty();
    }

    /** A place in the world as the scene about this anvil tells it, and back. */
    public static Vec3 inScene(final BlockPos anvil, final Vec3 world) {
        return world.subtract(Vec3.atLowerCornerOf(anvil.subtract(ABOUT)));
    }

    private static Vec3 inWorld(final BlockPos anvil, final Vec3 scene) {
        return scene.add(Vec3.atLowerCornerOf(anvil.subtract(ABOUT)));
    }

    /** Within the scene's own place. */
    private static boolean inside(final Vec3 at) {
        return at.x >= 0 && at.x <= SIZE.getX() && at.y >= 0 && at.y <= SIZE.getY() && at.z >= 0 && at.z <= SIZE.getZ();
    }

    @Override
    public void picked(final PickEvent event) {
        final ServerPlayer player = event.player();
        final Optional<BlockPos> pos = anvil(event.report().target());
        if (event.report().button() != PickButton.ATTACK || !event.report().volume().equals(VOLUME) || pos.isEmpty() || StationBlock.machine(player)) return;
        // Heddle vouches for the point, not for the anvil: a changed client may name any with an offset that ends before its own nose
        if (!TurnPlate.near(player, pos.get())) return;
        if (!player.level().isLoaded(pos.get()) || !(player.level().getBlockEntity(pos.get()) instanceof AnvilEntity anvil)) return;
        final Optional<Plate> plate = anvil.plate();
        if (plate.isEmpty() || !(event.report().samples().getFirst().at().orElse(null) instanceof Anchor.ZonePoint at) || !inside(at.offset())) return;
        if (!player.getMainHandItem().is(AnnealItems.HAMMERS)) Visits.end(player, pos.get());
        else if (player.isCreative()) StationBlock.say(player, Component.translatable("anneal.strike.creative"));
        else Visits.strike(player, pos.get(), anvil.onPlate(plate.get(), inWorld(pos.get(), at.offset()), anvil.turn()));
    }
}
