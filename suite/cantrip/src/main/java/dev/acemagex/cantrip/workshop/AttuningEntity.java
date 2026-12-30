package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Part;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** An attuning stone. It holds nothing: the staff stays in the hand. */
public final class AttuningEntity extends WorkshopEntity {

    static final String STONE = "stone";

    private static final ResourceLocation KIND = Cantrip.id("attuning_stone");
    private static final double TOP = 14 / 16.0;

    private final AttuningHands hands = new AttuningHands(this);

    public AttuningEntity(final BlockPos pos, final BlockState state) {
        super(Workshop.ATTUNING.get(), pos, state);
    }

    @Override
    protected ResourceLocation kind() {
        return KIND;
    }

    @Override
    public AttuningHands hands() {
        return hands;
    }

    /** Its whole block is the stone, and a hold is a hold only on a part: a click beside it does nothing. */
    @Override
    protected Optional<String> beside(final ServerPlayer player) {
        return Optional.empty();
    }

    @Override
    protected List<Part> parts() {
        // A placeholder: a small block of amethyst over the stone.
        final Vec3 at = new Vec3(0, TOP + 0.2, 0);
        return List.of(new Part(STONE, AABB.ofSize(at, 0.6, 0.4, 0.6), Optional.of(new PropModel.Block(Blocks.AMETHYST_BLOCK.defaultBlockState())), new PropPose(at, new Vector3f(0, 45, 0), 0.4F, new Vec3(0.5, 0.5, 0.5)), 1, false));
    }

    @Override
    protected List<ItemStack> fall() {
        return List.of();
    }
}
