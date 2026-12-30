package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.workshop.ReadingBook.Chapter;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.helve.api.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A reading stand. The book on it looks the same to everybody; at which page it is open, its {@link ReadingHands} keep for each reader. */
public final class ReadingEntity extends WorkshopEntity {

    static final String LEFT = "left";
    static final String RIGHT = "right";

    private static final ResourceLocation KIND = Cantrip.id("reading_stand");
    /** A placeholder: one half of an open book, 11 by 15 sixteenths. */
    private static final PropModel HALF = new PropModel.Model(Cantrip.id(PropModel.FOLDER + "/book_half"));
    private static final double TOP = 14 / 16.0;
    private static final float HALF_SCALE = 0.55F;
    private static final double HALF_WIDE = HALF_SCALE * 11 / 16;
    private static final double HALF_DEEP = HALF_SCALE * 15 / 16;
    private static final double MARK_WIDE = 0.16;

    private final ReadingHands hands = new ReadingHands(this);

    public ReadingEntity(final BlockPos pos, final BlockState state) {
        super(Workshop.READING.get(), pos, state);
    }

    @Override
    protected ResourceLocation kind() {
        return KIND;
    }

    @Override
    public ReadingHands hands() {
        return hands;
    }

    /** A click beside the book turns a leaf too. */
    @Override
    protected Optional<String> beside(final ServerPlayer player) {
        return Optional.of(RIGHT);
    }

    /** The two halves before the reader, and the bookmarks at the far edge. */
    @Override
    protected List<Part> parts() {
        final List<Part> out = new ArrayList<>(List.of(half(LEFT, -HALF_WIDE / 2), half(RIGHT, HALF_WIDE / 2)));
        final Block[] looks = {Blocks.RED_WOOL, Blocks.YELLOW_WOOL, Blocks.BLUE_WOOL};
        for (final Chapter c : Chapter.values()) {
            final Vec3 at = CuttingShape.at(front(), (c.ordinal() - 1) * 0.26, TOP + MARK_WIDE / 2, -0.36);
            out.add(Part.at(mark(c), at, MARK_WIDE, MARK_WIDE).showing(new PropModel.Block(looks[c.ordinal()].defaultBlockState())).posed(new PropPose(at, new Vector3f(), (float) MARK_WIDE, new Vec3(0.5, 0.5, 0.5))));
        }
        return out;
    }

    private Part half(final String key, final double right) {
        final Vec3 at = CuttingShape.at(front(), right, TOP, 0.02);
        final boolean along = front().getAxis() == Direction.Axis.Z;
        final AABB box = AABB.ofSize(at.add(0, 0.03, 0), along ? HALF_WIDE : HALF_DEEP, 0.06, along ? HALF_DEEP : HALF_WIDE);
        return new Part(key, box, Optional.of(HALF), new PropPose(at, new Vector3f(0, along ? 0 : 90, 0), HALF_SCALE, new Vec3(0.5, 0, 0.5)), 1, false);
    }

    static String mark(final Chapter chapter) {
        return "mark_" + chapter.ordinal();
    }

    @Override
    protected List<ItemStack> fall() {
        return List.of();
    }
}
