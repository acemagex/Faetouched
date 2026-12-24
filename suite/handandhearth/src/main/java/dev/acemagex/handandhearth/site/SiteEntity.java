package dev.acemagex.handandhearth.site;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.host.SlotsBlock;
import dev.acemagex.handandhearth.host.SlotsParts;
import dev.acemagex.handandhearth.surface.SurfaceEntity;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Part;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What a process site keeps: a surface's things, and what its handles have wound up. */
public final class SiteEntity extends SurfaceEntity {

    /** Who asks, in Heddle's touch questions; and the kind of Helve's surface. */
    public static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("handandhearth", "site");

    public SiteEntity(final BlockPos pos, final BlockState state) {
        super(HearthBlocks.SITE.get(), pos, state, ASKER);
    }

    private Layout layout() {
        return ((SiteBlock) getBlockState().getBlock()).layout();
    }

    /** At the site itself, which light and water get into. */
    @Override
    protected BlockPos from() {
        return worldPosition;
    }

    // ---- its handles ---------------------------------------------------------------------------------------------------

    /** The block's own model shows them; a part is what the crosshair meets. */
    @Override
    protected Map<String, Part> handles() {
        final Direction front = getBlockState().getValue(SiteBlock.FACING);
        final Map<String, Part> out = new TreeMap<>();
        layout().handles().forEach((name, spot) -> out.put(name,
                new Part(SlotsParts.handle(name), spot.box(front), Optional.empty(), new PropPose(spot.at(front), new Vector3f(), 1, Vec3.ZERO), 1, false)));
        return out;
    }

    /** One turn of the first handle that a machine may work with what it holds; whether there was one. */
    boolean clicked(final ServerPlayer machine) {
        return layout().handles().keySet().stream().filter(name -> mayTurn(machine, name).yes()).findFirst().filter(name -> SlotsBlock.turn(machine, this, name)).isPresent();
    }

    /** Whether any handle's pool still holds something, as of the last look. */
    private boolean working() {
        return file().filter(f -> f.handles().values().stream().anyMatch(h -> in(h.fills()) > 0)).isPresent();
    }

    @Override
    protected void show() {
        super.show();
        final BlockState is = getBlockState();
        if (is.getValue(SiteBlock.WORKING) != working()) level.setBlock(worldPosition, is.setValue(SiteBlock.WORKING, working()), Block.UPDATE_ALL);
    }
}
