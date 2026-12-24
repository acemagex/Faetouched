package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Embers;
import dev.acemagex.anneal.rules.Fire;
import dev.acemagex.anneal.rules.Fire.Blaze;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The forge hearth: its fire heats the piece in it, and the bellows drive the fire higher for a while. The fire uses fuel only
 * while something lies here, and out of fuel the piece cools as in still air. Both are worked out from the last reading, on either
 * side; the server only looks whether the next fuel catches.
 */
public final class HearthEntity extends StationEntity implements Fuelled {

    /** What a pull of the bellows came to. */
    public enum Pull {
        /** The last stroke is not over, or the hearth has no fire. */
        NOTHING,
        /** The piece's work is not loaded, so what a hotter fire does to it could not be worked out. */
        UNKNOWN,
        /** The fire is out of fuel. */
        STARVED,
        PULLED,
        /** The piece was burning at its limit, as the smith had been told: it burnt away. */
        BURNT_AWAY
    }

    /** The ticks between two looks at whether the block shows its fire. */
    private static final int LOOKS = 20;

    /** What a use key held down here can go on doing, beside what every station knows of ({@link #pressed}). */
    private enum Key { FUEL }

    private final Presses<Key> keys = new Presses<>();
    private final IItemHandler machines = new FuelSlot(this);
    private ItemStack fuel = ItemStack.EMPTY;
    /** The ticks still in the fuel that is burning, at the moment {@link #at}. */
    private long left;
    private long at;
    private Blaze blaze = Blaze.NONE;
    /** The piece was hard as it was laid here, so it lies beside the fire to be tempered, and stays there also once it is soft again. */
    private boolean beside;

    public HearthEntity(final BlockPos pos, final BlockState state) {
        super(AnnealBlocks.HEARTH.get(), pos, state);
    }

    /** This hearth's fire: the fire file named as its block is. */
    public Optional<Fire> fire() {
        return level == null ? Optional.empty() : Optional.ofNullable(AnnealData.of(level).fires().get(BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock())));
    }

    /** How much hotter than by itself the fire is now, in degrees. */
    public double extra() {
        return fire().map(f -> f.extra(blaze, now())).orElse(0.0);
    }

    // ---- the fuel ----------------------------------------------------------------------------------------------------

    @Override
    public ItemStack fuel() {
        return fuel;
    }

    @Override
    public void setFuel(final ItemStack stack) {
        advance();
        fuel = stack;
        changed();
        show();
    }

    /** Takes out all the fuel that lies ready (server). The one that is burning burns on. */
    ItemStack takeFuel() {
        advance();
        final ItemStack out = fuel;
        setFuel(ItemStack.EMPTY);
        return out;
    }

    @Override
    public int worth(final ItemStack stack) {
        return fire().map(f -> f.worth(stack.getBurnTime(RecipeType.SMELTING))).orElse(0);
    }

    /** What machines reach: fuel in, and what a fuel leaves behind out. */
    IItemHandler machines() {
        return machines;
    }

    private Embers embers() {
        final int worth = worth(fuel);
        return new Embers(left, worth > 0 ? fuel.getCount() : 0, worth, at);
    }

    /** For how many ticks the fire can still heat a piece. */
    public long lasts() {
        return level == null ? 0 : held().isEmpty() ? embers().lasts() : Math.max(0, embers().out() - now());
    }

    /** Uses up the fuel that burnt since it was last reckoned: none with nothing in the fire. Before anything here changes. */
    private void reckon() {
        final Embers was = embers();
        final Embers is = held().isEmpty() ? was.idle(now()) : was.burnt(now());
        fuel = Fuelled.caught(level, worldPosition, fuel, was.more() - is.more());
        left = is.left();
        at = is.at();
    }

    /** Reckons the fire up to now (server), and reads the piece again with it, so that fuel laid in now burns from now on. */
    @Override
    public void advance() {
        if (level == null || level.isClientSide()) return;
        if (at != now()) {
            reading().ifPresentOrElse(r -> write(r.now()), () -> {
                reckon();
                changed();
            });
        }
        show();
    }

    /** Shows the block lit or out; not where something else stands already, or a hearth taken away would stand there again. */
    private void show() {
        final boolean lit = lasts() > 0;
        if (getBlockState().getValue(HearthBlock.LIT) == lit || !level.getBlockState(worldPosition).is(getBlockState().getBlock())) return;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(HearthBlock.LIT, lit));
    }

    /**
     * On the server: the next fuel catches, or the fire goes out. And once a second it looks whether the block shows what its fire
     * does: it may have been placed with fuel in it, or its fire file may have come back.
     */
    static void tick(final Level level, final BlockPos pos, final BlockState state, final HearthEntity hearth) {
        final boolean lit = state.getValue(HearthBlock.LIT);
        final boolean next = lit && !hearth.held().isEmpty() && hearth.now() > hearth.at + hearth.left;
        if (next || hearth.now() % LOOKS == 0 && lit != hearth.lasts() > 0) hearth.advance();
    }

    /** This player's use key lays fuel in now (server). */
    void feeds(final Player player) {
        keys.goesOn(player.getUUID(), Key.FUEL, now());
    }

    /** Whether the key this player holds down laid fuel in. It goes on doing that, and nothing else once the hand holds no more. */
    boolean feeding(final Player player) {
        if (keys.down(player.getUUID(), now()) == null) return false;
        feeds(player);
        return true;
    }

    @Override
    public boolean stillHeld(final Player player) {
        return feeding(player) || super.stillHeld(player);
    }

    // ---- the piece ---------------------------------------------------------------------------------------------------

    @Override
    public void lay(final ItemStack piece) {
        reckon();
        final PieceState state = piece.get(AnnealItems.PIECE_STATE.get());
        beside = state != null && state.piece().quenched().hard();
        super.lay(piece);
    }

    @Override
    protected void write(final Piece piece) {
        reckon();
        super.write(piece);
    }

    @Override
    public void clear() {
        reckon();
        super.clear();
    }

    @Override
    public boolean liftable() {
        return super.liftable() || !fuel.isEmpty();
    }

    /** Heated for as long as there is fuel, and from then on in still air. */
    @Override
    protected Optional<Reading> readingAt(final long time) {
        final long out = embers().out();
        return time <= out ? super.readingAt(time) : super.readingAt(out).map(r -> r.cooled(time));
    }

    /** In the fire or beside it; in still air when the hearth's fire file did not load. */
    @Override
    protected Course course(final Metal metal, final Piece piece) {
        return fire().map(f -> beside ? f.tempering(metal, piece) : f.heating(metal, piece, blaze)).orElseGet(() -> metal.cooling(piece.degrees()));
    }

    @Override
    protected Reading taken(final Reading r) {
        return r.with(r.now().fromFire());
    }

    /** One pull of the bellows (server). The piece is read again first, since the pull changes its course from here on. */
    public Pull pull() {
        final Optional<Fire> fire = fire();
        if (fire.isEmpty() || !fire.get().ready(blaze, now())) return Pull.NOTHING;
        if (lasts() <= 0) return Pull.STARVED;
        final Optional<Reading> reading = reading();
        if (reading.isEmpty() && !held().isEmpty()) return Pull.UNKNOWN;
        blaze = fire.get().pulled(blaze, now());
        if (reading.isPresent() && reading.get().now().taken(reading.get().metal(), reading.get().work().shaping())) {
            lose(reading.get().work().burntLeaves());
            return Pull.BURNT_AWAY;
        }
        reading.ifPresentOrElse(r -> write(r.warned().now()), this::changed);
        return Pull.PULLED;
    }

    @Override
    public void clearContent() {
        super.clearContent();
        fuel = ItemStack.EMPTY;
        left = 0;
        changed();
    }

    /** Copied here from a world whose clock is ahead (server): what it was driven to there would never sink until this clock had caught up. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (level.isClientSide() || blaze.on(now()).equals(blaze)) return;
        blaze = Blaze.NONE;
        changed();
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("fuel", fuel.saveOptional(registries));
        tag.putLong("left", left);
        tag.putLong("at", at);
        tag.putDouble("extra", blaze.extra());
        tag.putLong("pulled", blaze.at());
        tag.putBoolean("beside", beside);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = ItemStack.parseOptional(registries, tag.getCompound("fuel"));
        left = tag.getLong("left");
        at = tag.getLong("at");
        blaze = tag.contains("pulled") ? new Blaze(tag.getDouble("extra"), tag.getLong("pulled")) : Blaze.NONE;
        beside = tag.getBoolean("beside");
    }
}
