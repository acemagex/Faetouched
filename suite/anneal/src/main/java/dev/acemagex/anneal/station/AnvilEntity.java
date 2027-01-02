package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.Plate;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Piece.Blow;
import dev.acemagex.anneal.rules.Piece.Struck;
import dev.acemagex.heddle.api.PatternPeg;
import dev.acemagex.heddle.api.PatternStation;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The smith's anvil: the piece lies on it, cooling, and takes the blows. A plate lies on a stake there, turned as its smith last left it. */
public final class AnvilEntity extends StationEntity implements PatternStation {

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
    /** What stands at its foot and picks what a blank becomes here; empty for none. */
    private ItemStack pattern = ItemStack.EMPTY;
    /** The peg on a board nearby where it hangs, if it was picked there: then only a copy stands here. */
    private Optional<PatternPeg> from = Optional.empty();
    /** The side it stands on: where whoever laid it stood. */
    private Direction side = Direction.NORTH;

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
        decide();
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
                lay(AnnealItems.goesOn(AnnealData.of(level), made(player, after), held(), picks()));
            }
            case BROKEN -> lose(r.work().brokenLeaves());
            case CRUMBLED -> lose(r.work().burntLeaves());
        }
        final Optional<Reading> next = s.blow() == Blow.FINISHED ? reading() : Optional.empty();
        next.ifPresent(on -> write(on.now().warned(on.work().shaping())));
        return Optional.of(new Landed(r, after, s.blow(), hit.map(MarkPlan.Hit::did), next));
    }

    // ---------------------------------------------------------------- the pattern at its foot

    public ItemStack pattern() {
        return pattern;
    }

    /** The side the pattern stands on. */
    public Direction side() {
        return side;
    }

    /** Where on a board it was picked; empty for one that stands here itself. */
    public Optional<PatternPeg> picked() {
        return from;
    }

    /** What stands here itself and would be lost: never the copy of one that hangs on a board. */
    ItemStack own() {
        return from.isPresent() ? ItemStack.EMPTY : pattern;
    }

    /** Stands a pattern at the foot, in place of any there (server). */
    public void setPattern(final ItemStack stack, final Direction at) {
        setPattern(stack, at, Optional.empty());
    }

    private void setPattern(final ItemStack stack, final Direction at, final Optional<PatternPeg> peg) {
        pattern = stack;
        from = peg;
        side = at;
        changed();
    }

    /** Takes the pattern away (server). Nothing comes of a copy. */
    ItemStack takePattern() {
        final ItemStack out = own();
        setPattern(ItemStack.EMPTY, side);
        return out;
    }

    // ---- picked on a board nearby

    @Override
    public boolean takes(final ItemStack stack) {
        return !stack.isEmpty() && AnnealData.of(level).isPattern(stack.getItem());
    }

    @Override
    public boolean pick(final ServerPlayer player, final PatternPeg peg, final ItemStack stack) {
        settle();
        if (StationBlock.machine(player) || !takes(stack) || !StationBlock.may(player, worldPosition, TouchKind.INSERT)) return false;
        if (!goesBy(peg)) {
            final ItemStack old = own();
            if (!old.isEmpty() && !Hands.room(player)) {
                StationBlock.say(player, Component.translatable("anneal.pattern.no_room"));
                return false;
            }
            setPattern(stack.copyWithCount(1), SmithsAnvilBlock.side(player, worldPosition), Optional.of(peg));
            if (!old.isEmpty()) Hands.give(player, old);
            AnnealSounds.play(level, worldPosition, AnnealSounds.PATTERN, 0.6f, 1);
        }
        StationBlock.say(player, pattern.getHoverName());
        return true;
    }

    @Override
    public boolean mayTake(final ServerPlayer player, final PatternPeg peg) {
        return !goesBy(peg) || StationBlock.may(player, worldPosition, TouchKind.EXTRACT);
    }

    @Override
    public boolean goesBy(final PatternPeg peg) {
        settle();
        return from.filter(peg::equals).isPresent();
    }

    @Override
    public void gone(final PatternPeg peg) {
        if (goesBy(peg)) setPattern(ItemStack.EMPTY, side);
    }

    /** A pick from a board counts only for as long as that pattern hangs there (server). */
    void settle() {
        if (level != null && !level.isClientSide() && from.filter(peg -> peg.still(level, pattern) == StillThere.GONE).isPresent()) setPattern(ItemStack.EMPTY, side);
    }

    /** Carried away and back, or loaded after its board was broken, it finds out here what became of the pattern. */
    @Override
    public void onLoad() {
        super.onLoad();
        settle();
    }

    private Optional<Item> picks() {
        settle();
        return pattern.isEmpty() ? Optional.empty() : Optional.of(pattern.getItem());
    }

    /**
     * Why the hammer does nothing yet: it is open what this piece, or what its last blow makes of it, becomes, and the pattern does not say.
     * Empty for a piece that has been begun, and where there is only one thing to make.
     */
    public Optional<Component> undecided() {
        final Definitions<Item> defs = AnnealData.of(level);
        return reading().flatMap(r -> defs.open(r.work(), r.now().blows()) ? Optional.of(r.work().blank()) : defs.next(r.work()).map(next -> r.work().result().item()))
                .filter(blank -> defs.chosen(blank, picks()).isEmpty())
                .map(blank -> pattern.isEmpty() ? Component.translatable("anneal.pattern.none") : Component.translatable("anneal.pattern.unsuited", pattern.getHoverName()));
    }

    /** What is still open goes by the pattern that stands here as the blow falls. It is written with the blow. */
    private void decide() {
        final Definitions<Item> defs = AnnealData.of(level);
        final PieceState state = held().get(AnnealItems.PIECE_STATE.get());
        reading().filter(r -> defs.open(r.work(), r.now().blows())).flatMap(r -> defs.chosen(r.work().blank(), picks()))
                .ifPresent(id -> held().set(AnnealItems.PIECE_STATE.get(), state.with(id)));
    }

    @Override
    public boolean liftable() {
        return super.liftable() || !pattern.isEmpty();
    }

    @Override
    public void clearContent() {
        pattern = ItemStack.EMPTY;
        from = Optional.empty();
        super.clearContent();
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
        if (pattern.isEmpty()) return;
        final CompoundTag foot = new CompoundTag();
        foot.put("item", pattern.save(registries));
        foot.putString("side", side.getSerializedName());
        from.ifPresent(peg -> {
            foot.putLong("board", peg.board().asLong());
            foot.putByte("peg", (byte) peg.peg());
            // where the anvil stood as it was picked: moved with its board or without, it is to be picked anew
            foot.putLong("at", worldPosition.asLong());
        });
        tag.put("pattern", foot);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        turn = Mth.wrapDegrees(tag.getFloat("turn"));
        final CompoundTag foot = tag.getCompound("pattern");
        pattern = ItemStack.parseOptional(registries, foot.getCompound("item"));
        final Direction stands = Direction.byName(foot.getString("side"));
        side = stands != null && stands.getAxis().isHorizontal() ? stands : Direction.NORTH;
        from = foot.contains("board") && !pattern.isEmpty() ? Optional.of(new PatternPeg(BlockPos.of(foot.getLong("board")), Math.max(0, foot.getByte("peg")))) : Optional.empty();
        if (from.isPresent() && foot.getLong("at") != worldPosition.asLong()) {
            pattern = ItemStack.EMPTY;
            from = Optional.empty();
        }
    }
}
