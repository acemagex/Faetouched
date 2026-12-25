package dev.acemagex.anneal.station;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.ChargeFile;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.FuelFile;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.ChargeState;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Bloomery;
import dev.acemagex.anneal.rules.Burn;
import dev.acemagex.anneal.rules.Burn.Pull;
import dev.acemagex.anneal.rules.Charge;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Smelt;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What a bloomery keeps: its fuel, and one of four things. Ore laid in layers; a half-smelted charge laid in; a lit charge; or the
 * pieces it gave. A lit charge is the one thing of Anneal's that ticks on the server ({@link Burn#step}). It is saved and sent only
 * when something happens to it, and whoever has it, a client or a chunk that comes back, steps on from there to the same flame.
 */
public final class BloomeryEntity extends BlockEntity implements Clearable, Liftable, Fuelled {

    /** What the use key can do here. */
    enum Key { FUEL, ORE, CHARGE, LIGHT, PULL, LIFT }

    /** What came of laying something in or lighting it; each but the first has a line that says why not. */
    enum Laid {
        LAID(""),
        FULL("anneal.bloomery.full"),
        FUEL_FULL("anneal.bloomery.fuel_full"),
        OTHER_FUEL("anneal.bloomery.other_fuel"),
        OTHER_ORE("anneal.bloomery.other_ore"),
        TOO_FEW("anneal.bloomery.too_few"),
        NO_BED("anneal.bloomery.no_bed"),
        LIT("anneal.bloomery.already_lit"),
        PIECES("anneal.bloomery.pieces_first"),
        CHARGED("anneal.bloomery.charged"),
        UNSUITED("anneal.bloomery.unsuited"),
        UNKNOWN("anneal.bloomery.unknown");

        final String key;

        Laid(final String key) {
            this.key = key;
        }
    }

    /** The files a charge burns by here. */
    public record Rules(Bloomery furnace, ChargeFile<Item> file, Metal metal, Smelt smelt) { }

    private static final Codec<Burn> BURN = RecordCodecBuilder.create(i -> i.group(
            ChargeState.CHARGE.fieldOf("charge").forGetter(Burn::charge),
            Codec.DOUBLE.fieldOf("extra").forGetter(Burn::extra),
            Codec.INT.fieldOf("stroke").forGetter(Burn::stroke),
            Codec.INT.fieldOf("idle").forGetter(Burn::idle),
            Codec.INT.fieldOf("burnt").forGetter(Burn::burnt),
            Codec.INT.fieldOf("told").forGetter(Burn::told),
            Codec.INT.fieldOf("fuel").forGetter(Burn::fuel),
            Codec.DOUBLE.optionalFieldOf("drift", 0.0).forGetter(Burn::drift)
    ).apply(i, Burn::new));

    final Presses<Key> keys = new Presses<>();
    private final IItemHandler machines = new FuelSlot(this);
    private ItemStack fuel = ItemStack.EMPTY;
    /** The ticks still in the fuel that was burning as the fire went out. */
    private int embers;
    /** How far the flame drifts on that fuel. */
    private double drift;
    /** The charge file of whatever is in here but fuel; null with nothing else in here. */
    private ResourceLocation file;
    /** The layers of ore laid in, before they are lit. */
    private final List<ItemStack> ore = new ArrayList<>();
    /** A half-smelted charge that is not lit, or what the pieces came of. */
    private Charge charge;
    private Burn burn;
    /** The moment {@link #burn} stands at. */
    private long at;
    private final List<ItemStack> pieces = new ArrayList<>();
    /** Whether the made notice for the pieces has gone out: once for a charge, however many times they are lifted in. */
    private boolean announced;
    /** Who has been told in this burning that a layer can go. Not saved: after a restart everyone is told again. */
    private final Set<UUID> heard = new HashSet<>();
    /** The client's own: what was last seen of the flame, for its signs. */
    private BloomeryCues.Seen seen = BloomeryCues.Seen.NOTHING;

    public BloomeryEntity(final BlockPos pos, final BlockState state) {
        super(AnnealBlocks.BLOOMERY_ENTITY.get(), pos, state);
    }

    // ---- what is in here -------------------------------------------------------------------------------------------

    public Optional<Bloomery> furnace() {
        return level == null ? Optional.empty() : Optional.ofNullable(AnnealData.of(level).bloomeries().get(BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock())));
    }

    /** The files what is in here goes by; empty when one of them is not loaded, and then it waits as it is. */
    public Optional<Rules> rules() {
        return file == null ? Optional.empty() : rules(file);
    }

    private Optional<Rules> rules(final ResourceLocation id) {
        if (level == null) return Optional.empty();
        final Definitions<Item> defs = AnnealData.of(level);
        final ChargeFile<Item> of = defs.charges().get(id);
        final Metal metal = of == null ? null : defs.metals().get(of.metal());
        return metal == null ? Optional.empty() : furnace().map(f -> new Rules(f, of, metal, of.smelt(metal)));
    }

    /** The charge file an item is the ore of. */
    static Optional<ResourceLocation> ofOre(final Definitions<Item> defs, final ItemStack stack) {
        return naming(defs.charges(), ChargeFile::ore, stack);
    }

    /** The file that is about an item: one that names it, before one that names a tag it is in; of several tags the first by its file's ID. */
    private static <F> Optional<ResourceLocation> naming(final Map<ResourceLocation, F> files, final Function<F, ChargeFile.Ore<Item>> names, final ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        return files.entrySet().stream()
                .filter(e -> names.apply(e.getValue()).is().map(tag -> stack.is(TagKey.create(Registries.ITEM, tag)), item -> stack.is(item)))
                .min(Comparator.<Map.Entry<ResourceLocation, F>, Boolean>comparing(e -> names.apply(e.getValue()).is().left().isPresent()).thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getKey);
    }

    /** The lit charge as it was last stepped. */
    public Optional<Burn> burn() {
        return Optional.ofNullable(burn);
    }

    public Optional<ResourceLocation> file() {
        return Optional.ofNullable(file);
    }

    @Override
    public ItemStack fuel() {
        return fuel;
    }

    /** The layers of ore laid in, never lit. */
    public List<ItemStack> ore() {
        return List.copyOf(ore);
    }

    public List<ItemStack> pieces() {
        return List.copyOf(pieces);
    }

    /** The layers that are not metal yet. */
    public int unformed() {
        return burn != null ? burn.charge().ore() : !ore.isEmpty() ? ore.size() : charge == null ? 0 : charge.ore();
    }

    /** Whether it waits only for a light. */
    boolean unlit() {
        return !ore.isEmpty() || burn == null && charge != null && !charge.over();
    }

    /** Whether the fuel is all there is to lift out. */
    boolean onlyFuel() {
        return pieces.isEmpty() && burn == null && charge == null && ore.isEmpty();
    }

    /** What machines reach: fuel in, and what a fuel leaves behind out. */
    public IItemHandler machines() {
        return machines;
    }

    // ---- laying in and lighting (server) ---------------------------------------------------------------------------

    @Override
    public int worth(final ItemStack stack) {
        return furnace().map(f -> f.worth(stack.getBurnTime(RecipeType.SMELTING))).orElse(0);
    }

    /** How far the flame drifts up and down on a fuel here, at most, in degrees. */
    public double drift(final ItemStack stack) {
        final Definitions<Item> defs = AnnealData.of(level);
        return naming(defs.fuels(), FuelFile::fuel, stack).map(id -> defs.fuels().get(id).drift()).orElseGet(() -> furnace().map(Bloomery::drift).orElse(0.0));
    }

    @Override
    public void setFuel(final ItemStack stack) {
        fuel = stack;
        changed();
    }

    /** Lays one layer of ore in. */
    Laid layOre(final ItemStack stack) {
        if (burn != null) return Laid.LIT;
        if (!pieces.isEmpty()) return Laid.PIECES;
        if (charge != null) return Laid.CHARGED;
        final Definitions<Item> defs = AnnealData.of(level);
        final ResourceLocation id = ofOre(defs, stack).orElse(null);
        final Rules rules = id == null ? null : rules(id).orElse(null);
        if (rules == null) return Laid.UNKNOWN;
        if (file != null && !file.equals(id)) return Laid.OTHER_ORE;
        if (!rules.furnace().suits(rules.smelt())) return Laid.UNSUITED;
        if (ore.size() >= rules.furnace().layers()) return Laid.FULL;
        if (stack.getCount() < rules.file().count()) return Laid.TOO_FEW;
        if (embers + (long) worth(fuel) * fuel.getCount() < (ore.size() + 1L) * rules.file().forms()) return Laid.NO_BED;
        ore.add(stack.split(rules.file().count()));
        file = id;
        changed();
        return Laid.LAID;
    }

    /** Lays a half-smelted charge in. */
    Laid layCharge(final ItemStack stack) {
        final ChargeState state = stack.get(AnnealItems.CHARGE_STATE.get());
        if (burn != null) return Laid.LIT;
        if (!pieces.isEmpty()) return Laid.PIECES;
        if (charge != null || !ore.isEmpty()) return Laid.CHARGED;
        final Rules rules = state == null || state.charge().over() ? null : rules(state.file()).orElse(null);
        if (rules == null) return Laid.UNKNOWN;
        if (!rules.furnace().suits(rules.smelt())) return Laid.UNSUITED;
        stack.shrink(1);
        file = state.file();
        charge = state.charge();
        changed();
        return Laid.LAID;
    }

    /**
     * Lights what was laid in; without fuel, or with its files not loaded, it stays as it is.
     *
     * @param seed what fresh ore draws by from now on; a half-smelted charge keeps its own
     */
    public Laid light(final long seed) {
        if (rules().isEmpty()) return Laid.UNKNOWN;
        if (!unlit() || embers <= 0 && worth(fuel) <= 0) return Laid.NO_BED;
        burn = Burn.lit(charge != null ? charge : Charge.of(ore.size(), seed), embers, drift);
        at = level.getGameTime();
        embers = 0;
        ore.clear();
        charge = null;
        if (burn.starved()) feed();
        show(true);
        changed();
        return Laid.LAID;
    }

    /** Puts a lit charge in as it stood at a moment: for the server's own rows. */
    public void set(final ResourceLocation charge, final Burn as, final long moment) {
        empty();
        file = charge;
        burn = as;
        at = moment;
        show(true);
        changed();
    }

    // ---- the fire --------------------------------------------------------------------------------------------------

    /** Steps the fire up to now. On a client it burns what fuel it was sent with, and waits for the server to say more. */
    @Override
    public void advance() {
        if (burn == null || level == null) return;
        final long now = level.getGameTime();
        final Rules rules = rules().orElse(null);
        boolean tell = false;
        while (burn != null && at < now) {
            if (rules == null) {
                at = now;
                break;
            }
            if (!level.isClientSide() && burn.starved() && feed()) tell = true;
            final Burn next = burn.step(rules.furnace(), rules.smelt());
            if (next.equals(burn)) {
                // at rest, or out of fuel: from here on every tick is like this one
                at = now;
                break;
            }
            at++;
            final boolean sank = next.charge().gone() > burn.charge().gone();
            burn = next;
            if (!sank || level.isClientSide()) continue;
            tell = true;
            if (burn.charge().over()) finish(rules);
            else AnnealSounds.play(level, worldPosition, AnnealSounds.BLOOMERY_SINKS, 1, 1);
        }
        if (tell) changed();
    }

    /** One pull of the bellows by somebody (server); empty when its files are not loaded. */
    Optional<Pull> pull(final UUID who) {
        advance();
        final Rules rules = rules().orElse(null);
        if (rules == null) return Optional.empty();
        if (burn == null) return Optional.of(Pull.NOTHING);
        // fuel put in just now is saved and told, whatever comes of the pull
        final boolean fed = burn.starved() && feed();
        if (burn.told() == Burn.UNTOLD) heard.clear();
        final Burn.Pulled p = burn.pulled(rules.furnace(), rules.smelt(), heard.contains(who));
        if (p.pull() == Pull.TOLD) heard.add(who);
        burn = p.burn();
        if (p.pull() == Pull.BURNT_AWAY) {
            for (final WorkFile.Portion<Item> left : rules.file().leaves()) StationEntity.fall(level, worldPosition.above(), new ItemStack(left.item(), left.count()));
            if (burn.charge().over()) finish(rules);
        }
        if (fed || p.pull() != Pull.NOTHING && p.pull() != Pull.STARVED) changed();
        return Optional.of(p.pull());
    }

    /** Puts the next fuel into the fire; false when there is none. */
    private boolean feed() {
        final int ticks = worth(fuel);
        if (ticks <= 0) return false;
        burn = burn.fuelled(ticks, drift(fuel));
        fuel = Fuelled.caught(level, worldPosition, fuel, 1);
        return true;
    }

    /** The last layer has formed or burnt away: the fire goes out, and what it made lies here, as hot as the flame was. */
    private void finish(final Rules rules) {
        final Burn last = burn;
        final double degrees = rules.smelt().kept(last.flame(rules.furnace(), rules.smelt()));
        charge = last.charge();
        glows(last);
        burn = null;
        final WorkFile.Portion<Item> gives = rules.file().result();
        final Optional<ResourceLocation> work = AnnealData.of(level).ofBlank(gives.item());
        for (int layer = 0; layer < charge.made(); layer++) {
            if (work.isPresent()) {
                for (int i = 0; i < gives.count(); i++) pieces.add(pure(AnnealItems.piece(new PieceState(work.get(), Piece.smelted(degrees, at)))));
            } else {
                // no more to a stack than the item allows
                for (final ItemStack rest = new ItemStack(gives.item(), gives.count()); !rest.isEmpty();) pieces.add(pure(rest.split(rest.getMaxStackSize())));
            }
        }
        if (pieces.isEmpty()) empty();
        show(false);
        AnnealSounds.play(level, worldPosition, pieces.isEmpty() ? AnnealSounds.RUINED : AnnealSounds.BLOOMERY_READY, 1, 1);
    }

    /** What is left of its last fuel stays in here, and burns on as that fuel does once something is lit on it. */
    private void glows(final Burn last) {
        embers = last.fuel();
        drift = last.drift();
    }

    private ItemStack pure(final ItemStack made) {
        made.set(AnnealItems.PURITY.get(), charge.purity());
        return made;
    }

    // ---- lifting out (server) --------------------------------------------------------------------------------------

    @Override
    public boolean liftable() {
        return file != null || !fuel.isEmpty();
    }

    @Override
    public boolean stillHeld(final Player player) {
        if (keys.down(player.getUUID(), level.getGameTime()) != Key.LIFT) return false;
        keys.goesOn(player.getUUID(), Key.LIFT, level.getGameTime());
        return true;
    }

    /**
     * What a sneaking hand lifts out next, as it is now: the pieces; or the charge, half smelted, as one item; or the ore; or, with
     * nothing else in here, the fuel. Nothing changes: {@link #lift} takes it.
     */
    List<ItemStack> next() {
        advance();
        if (!pieces.isEmpty()) return pieces.stream().map(this::asIs).toList();
        if (burn != null) return List.of(half(burn.charge()));
        if (charge != null) return List.of(half(charge));
        if (!ore.isEmpty()) return stacked(ore);
        return fuel.isEmpty() ? List.of() : List.of(fuel.copy());
    }

    /**
     * Takes the first {@code count} of {@link #next}, all of it but for the pieces, and gives them as they are handed over. The first
     * to lift pieces makes them: what the listeners of the made notice left of them lies here from then on.
     */
    List<ItemStack> lift(final ServerPlayer player, final int count) {
        final List<ItemStack> out = next().stream().limit(count).toList();
        if (!pieces.isEmpty()) {
            if (!announced) {
                final List<ItemStack> given = made(player, next());
                pieces.clear();
                pieces.addAll(given);
                announced = true;
            }
            final List<ItemStack> first = pieces.subList(0, Math.min(count, pieces.size()));
            final List<ItemStack> lifted = first.stream().map(this::asIs).toList();
            first.clear();
            if (pieces.isEmpty()) empty();
            changed();
            return lifted;
        }
        if (file != null) {
            if (burn != null) {
                glows(burn);
                show(false);
            }
            empty();
        } else {
            fuel = ItemStack.EMPTY;
        }
        changed();
        return out;
    }

    /** The made notice for all the pieces: used up was the charge, and its score is its Purity. */
    private List<ItemStack> made(final ServerPlayer player, final List<ItemStack> out) {
        final ItemStack from = half(charge);
        final RuleContext context = RuleContext.of(level).position(worldPosition).actor(player).item(from).score(charge.purity() / 100.0).build();
        return MadeEvent.post(file, List.of(from), List.of(), Outputs.ofItems(out), context).items().stream().filter(stack -> !stack.isEmpty()).toList();
    }

    /** Everything in here as it is now, for whatever takes the furnace away. */
    List<ItemStack> contents() {
        final List<ItemStack> all = new ArrayList<>(file == null ? List.of() : next());
        if (!fuel.isEmpty()) all.add(fuel.copy());
        return all;
    }

    /** A piece as it is now, cooled in still air since it was made; a blank again once it shows no colour. */
    private ItemStack asIs(final ItemStack stack) {
        return Reading.inAir(AnnealData.of(level), stack, level.getGameTime()).map(r -> AnnealItems.lifted(stack.copy(), r)).orElseGet(stack::copy);
    }

    private ItemStack half(final Charge of) {
        final ItemStack stack = new ItemStack(AnnealItems.HALF_SMELTED_CHARGE.get());
        stack.set(AnnealItems.CHARGE_STATE.get(), new ChargeState(file, of));
        return stack;
    }

    private static List<ItemStack> stacked(final List<ItemStack> layers) {
        final List<ItemStack> out = new ArrayList<>();
        for (final ItemStack layer : layers) {
            final ItemStack last = out.isEmpty() ? ItemStack.EMPTY : out.getLast();
            if (ItemStack.isSameItemSameComponents(last, layer) && last.getCount() + layer.getCount() <= last.getMaxStackSize()) last.grow(layer.getCount());
            else out.add(layer.copy());
        }
        return out;
    }

    /** Nothing in here but fuel. */
    private void empty() {
        file = null;
        charge = null;
        burn = null;
        announced = false;
        ore.clear();
        pieces.clear();
    }

    @Override
    public void clearContent() {
        empty();
        fuel = ItemStack.EMPTY;
        embers = 0;
        changed();
    }

    // ---- kept and shown --------------------------------------------------------------------------------------------

    /** Shows the block lit or out; not where something else stands already, or a furnace that goes out as it is taken away would stand there again. */
    private void show(final boolean lit) {
        if (getBlockState().getValue(BloomeryBlock.LIT) == lit || !level.getBlockState(worldPosition).is(getBlockState().getBlock())) return;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BloomeryBlock.LIT, lit));
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    static void tick(final Level level, final BlockPos pos, final BlockState state, final BloomeryEntity furnace) {
        furnace.advance();
        if (level.isClientSide()) furnace.seen = BloomeryCues.tick(level, pos, state, furnace, furnace.seen);
        // placed lit by a command, or emptied by one: nothing burns in it
        else if (furnace.burn == null) furnace.show(false);
    }

    /** Copied here from a world whose clock is ahead (server), it would stand still until this clock had caught up: it goes on from now. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (level.isClientSide() || burn == null || at <= level.getGameTime()) return;
        at = level.getGameTime();
        changed();
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("fuel", fuel.saveOptional(registries));
        tag.putInt("embers", embers);
        tag.putDouble("drift", drift);
        if (file != null) tag.putString("file", file.toString());
        tag.put("ore", list(ore, registries));
        tag.put("pieces", list(pieces, registries));
        tag.putBoolean("announced", announced);
        if (charge != null) ChargeState.CHARGE.encodeStart(NbtOps.INSTANCE, charge).ifSuccess(t -> tag.put("charge", t));
        if (burn != null) BURN.encodeStart(NbtOps.INSTANCE, burn).ifSuccess(t -> tag.put("burn", t));
        tag.putLong("at", at);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = ItemStack.parseOptional(registries, tag.getCompound("fuel"));
        embers = tag.getInt("embers");
        drift = tag.getDouble("drift");
        file = tag.contains("file") ? ResourceLocation.tryParse(tag.getString("file")) : null;
        fill(ore, tag.getList("ore", Tag.TAG_COMPOUND), registries);
        fill(pieces, tag.getList("pieces", Tag.TAG_COMPOUND), registries);
        charge = tag.contains("charge") ? ChargeState.CHARGE.parse(NbtOps.INSTANCE, tag.get("charge")).result().orElse(null) : null;
        burn = tag.contains("burn") ? BURN.parse(NbtOps.INSTANCE, tag.get("burn")).result().orElse(null) : null;
        at = tag.getLong("at");
        announced = tag.getBoolean("announced");
        // the ore or the pieces were of a mod that is gone: nothing is left of the charge, and the fuel is not to pass for it
        if (burn == null && ore.isEmpty() && pieces.isEmpty() && (charge == null || charge.over())) empty();
    }

    private static ListTag list(final List<ItemStack> stacks, final HolderLookup.Provider registries) {
        final ListTag out = new ListTag();
        for (final ItemStack stack : stacks) out.add(stack.save(registries));
        return out;
    }

    private static void fill(final List<ItemStack> stacks, final ListTag from, final HolderLookup.Provider registries) {
        stacks.clear();
        for (final Tag t : from) ItemStack.parse(registries, t).ifPresent(stacks::add);
    }

    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
