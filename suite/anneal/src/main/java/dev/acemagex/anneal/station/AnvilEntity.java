package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Plate;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Piece.Blow;
import dev.acemagex.anneal.rules.Piece.Struck;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The smith's anvil: the piece lies on it, cooling, and takes the blows. A plate lies on a stake there, turned as its smith last left it. */
public final class AnvilEntity extends StationEntity {

    /**
     * A blow as it landed: the piece as it was struck and as the blow left it, and what the blow did. {@code next} is the piece it goes
     * on as, if the last blow made one; {@code did} what it did to a plate's marks, if that was hot.
     */
    public record Landed(Reading struck, Reading after, Blow blow, Optional<MarkPlan.Did> did, Optional<Reading> next) { }

    /** The client's half: told each tick of an anvil with a plate on it. */
    public static volatile Consumer<AnvilEntity> onPlate = anvil -> { };

    /** When the last blow landed; never saved, since it only holds blows apart. */
    private long lastBlow = Long.MIN_VALUE / 2;
    /** How far a plate is turned on its stake, in degrees, to the left as seen from above. */
    private float turn;

    public AnvilEntity(final BlockPos pos, final BlockState state) {
        super(AnnealBlocks.ANVIL.get(), pos, state);
    }

    @Override
    protected Course course(final Metal metal, final Piece piece) {
        return metal.cooling(piece.degrees());
    }

    /** Whether a blow this soon after the last still counts as one of its own. */
    public boolean ready(final int interval) {
        return now() - lastBlow >= interval || now() < lastBlow;
    }

    /** One blow (server): the piece takes shape, cracks, is finished or is lost; empty when no piece lies here. */
    public Optional<Landed> strike(final ServerPlayer player) {
        return strike(player, Optional.empty());
    }

    /** The same on a plate, at a place in its own frame. */
    public Optional<Landed> strike(final ServerPlayer player, final Optional<Vec3> at) {
        final Optional<Reading> reading = reading();
        if (reading.isEmpty()) return Optional.empty();
        final Reading r = reading.get();
        final Optional<MarkPlan.Hit> hit = r.band().works() ? r.work().plate().flatMap(p -> at.map(a -> p.plan().strike(r.state().marks(), a, onPlate(p, player.getEyePosition(), turn)))) : Optional.empty();
        final Struck s = hit.map(h -> r.now().struck(r.metal(), r.work().shaping(), h.did().good(), h.did() == MarkPlan.Did.LAST))
                .orElseGet(() -> r.now().struck(r.metal(), r.work().shaping()));
        final MarkState marks = s.blow().lost() ? r.state().marks() : hit.map(MarkPlan.Hit::after).orElse(r.state().marks());
        final Reading after = r.with(s.piece(), marks);
        lastBlow = now();
        switch (s.blow()) {
            case SHAPED, FORGED, ASTRAY, CRACKED -> write(s.piece().warned(r.work().shaping()), marks);
            case FINISHED -> {
                write(s.piece(), marks);
                lay(AnnealItems.goesOn(AnnealData.of(level), made(player, after), held()));
            }
            case BROKEN -> lose(r.work().brokenLeaves());
            case CRUMBLED -> lose(r.work().burntLeaves());
        }
        final Optional<Reading> next = s.blow() == Blow.FINISHED ? reading() : Optional.empty();
        next.ifPresent(on -> write(on.now().warned(on.work().shaping())));
        return Optional.of(new Landed(r, after, s.blow(), hit.map(MarkPlan.Hit::did), next));
    }

    private void write(final Piece piece, final MarkState marks) {
        final ItemStack held = held();
        final PieceState state = held.get(AnnealItems.PIECE_STATE.get());
        // before the piece is written, which copies the stack and tells the clients
        if (!state.marks().equals(marks)) held.set(AnnealItems.PIECE_STATE.get(), state.with(marks));
        write(piece);
    }

    // ---------------------------------------------------------------- a plate on its stake

    /** The plate that lies here, on either side. */
    public Optional<Plate> plate() {
        final PieceState state = level == null ? null : held().get(AnnealItems.PIECE_STATE.get());
        return state == null ? Optional.empty() : Optional.ofNullable(AnnealData.of(level).works().get(state.work())).flatMap(w -> w.plate());
    }

    public float turn() {
        return turn;
    }

    /** Its smith turned the plate (server). */
    public void turn(final float degrees) {
        turn = Mth.wrapDegrees(degrees);
        changed();
    }

    /** How far from the world's own directions a plate turned so far lies: a new one is square to the anvil. */
    public float heading(final float turned) {
        return turned - getBlockState().getValue(StationBlock.FACING).toYRot();
    }

    /** Where the middle of a plate's upper side is, with its underside on the stake. */
    public Vec3 rest(final Plate plate) {
        return Vec3.upFromBottomCenterOf(worldPosition, 1 + plate.stake().height() + plate.plan().form().thick());
    }

    /** A place in the world in the frame of the plate that lies here, turned so far. */
    public Vec3 onPlate(final Plate plate, final Vec3 world, final float turned) {
        return world.subtract(rest(plate)).yRot((float) -Math.toRadians(heading(turned)));
    }

    /** What is laid down anew lies square. */
    @Override
    public void lay(final ItemStack piece) {
        turn = 0;
        super.lay(piece);
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (turn != 0) tag.putFloat("turn", turn);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        turn = Mth.wrapDegrees(tag.getFloat("turn"));
    }
}
