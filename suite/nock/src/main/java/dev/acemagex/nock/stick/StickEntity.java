package dev.acemagex.nock.stick;

import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.LongbowItem;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Bow.Scraped;
import dev.acemagex.nock.rules.Bow.Stroke;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Grade;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.rules.Pull;
import dev.acemagex.nock.rules.Pull.Wood;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.rules.Stringing;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * What a tillering stick keeps (in its lower half): the bow on it, and for the moment the pull at its string, or the bending for a string of its own. It never ticks:
 * while somebody draws, the block asks for its next tick each time, and nothing is asked once they let go. The bow keeps all
 * that was done to it, so a stick can be left at any moment and gone on with by anyone.
 */
public final class StickEntity extends BlockEntity implements Clearable {

    /** What is left of a cracked bow. */
    public static final ResourceKey<LootTable> CRACKED = ResourceKey.create(Registries.LOOT_TABLE, Nock.id("gameplay/cracked_bow"));
    /** The client's own work on a stick that holds a bow, once a tick; set by the client half. */
    public static Consumer<StickEntity> clientTick = stick -> { };

    /** A use key held down presses again every 4 ticks: presses of one player closer than this are one. */
    private static final int HELD = 6;
    /** Ticks between two creaks. */
    private static final int CREAKING = 8;
    /** Ticks the drawing takes to follow a stroke or a letting go. */
    private static final int SETTLES = 4;
    /**
     * A hand that holds the string is heard from about every 2 ticks. After this many ticks without a word the string is let go: a
     * lost release must not break a bow. Well below the ticks between the first creak and the crack.
     */
    private static final int SILENT = 10;
    /** How much farther than their reach a puller may step back before the string slips from their hand. */
    private static final double SLACK = 2;

    private ItemStack held = ItemStack.EMPTY;
    /** The pull going on; never saved, so a stick that was unloaded in the middle of one has its string in the last notch. */
    private Pull pull;
    /** Or the bow being bent for its own string; there is never both. */
    private Stringing stringing;
    /** Whose hand is on either. */
    private ServerPlayer puller;
    private long heard;
    /** The deepest notch this pull passed, the ticks it has creaked, and whether it reached a full draw. */
    private int passed;
    private int creaked;
    private boolean full;
    private final Map<UUID, Long> presses = new HashMap<>();

    /** The client's own: what was seen before the last change, and when that was. */
    private double drawBefore;
    private Limbs limbsBefore;
    private long changedAt = Long.MIN_VALUE / 2;
    private Word word;
    private int wordPart;
    private long wordAt;

    public StickEntity(final BlockPos pos, final BlockState state) {
        super(NockBlocks.STICK.get(), pos, state);
    }

    public ItemStack held() {
        return held;
    }

    /** The bow as it lies here. Of a finished one only its weight is known any more, so its limbs are taken to bend alike. */
    public Optional<Bow> bow() {
        if (!finished()) return Optional.ofNullable(held.get(NockItems.BOW.get()));
        final Shot shot = held.get(NockItems.SHOT.get());
        return Optional.of(new Bow(Limbs.even(shot == null ? 1 : shot.weight()), 0, 0));
    }

    /** Whether what lies here is a finished bow that lost its string: it is not drawn or scraped any more, only strung. */
    public boolean finished() {
        return held.is(NockItems.LONGBOW);
    }

    /** What may be laid on a stick. */
    static boolean takes(final ItemStack stack) {
        return stack.is(NockItems.ROUGH_BOW) || stack.is(NockItems.LONGBOW) && LongbowItem.unstrung(stack);
    }

    public Optional<Pull> pull() {
        return Optional.ofNullable(pull);
    }

    public Optional<Stringing> stringing() {
        return Optional.ofNullable(stringing);
    }

    /** Whether somebody draws the bow or bends it for its string. */
    public boolean busy() {
        return pull != null || stringing != null;
    }

    public Direction facing() {
        return getBlockState().getValue(StickBlock.FACING);
    }

    private static Figures figures() {
        return Figures.PLACEHOLDER;
    }

    private long now() {
        return level.getGameTime();
    }

    // ---- laying and lifting (server) ---------------------------------------------------------------------------------

    /** Lays a bow here, its string slack. A bow nobody has looked at yet gets its wood now. */
    public void lay(final ItemStack stack) {
        held = stack.copyWithCount(1);
        if (!finished()) held = NockItems.with(held, bow().map(Bow::slack).orElseGet(() -> Bow.rough(new Random(level.getRandom().nextLong()), figures())));
        NockSounds.play(level, worldPosition, NockSounds.LAID, 0.8f, 1);
        changed();
    }

    /** What would be lifted off now. Nothing changes: the caller empties the stick once it is safe elsewhere. */
    public ItemStack lifted() {
        return finished() ? held.copy() : bow().map(b -> NockItems.with(held, b.slack())).orElseGet(held::copy);
    }

    public void clear() {
        held = ItemStack.EMPTY;
        pull = null;
        stringing = null;
        puller = null;
        changed();
    }

    /** This player's use key laid a bow here or lifted it off. */
    void pressed(final Player player) {
        presses.values().removeIf(at -> now() - at >= HELD || now() < at);
        presses.put(player.getUUID(), now());
    }

    /** Whether this is still that press, held down a little long: it does nothing more, however long it is held. */
    boolean stillHeld(final Player player) {
        final Long at = presses.get(player.getUUID());
        if (at == null || now() - at >= HELD || now() < at) return false;
        pressed(player);
        return true;
    }

    // ---- drawing (server) --------------------------------------------------------------------------------------------

    /** This player takes the string in hand and draws, until they let go. */
    public void draw(final ServerPlayer player) {
        if (bow().isEmpty() || taken(player) || wantsString(player)) return;
        pull = Pull.begin(bow().get(), figures(), now());
        begun(player);
        passed = bow().get().notch();
        creaked = 0;
        full = false;
        changed();
    }

    /** Whether the bow is finished, and nothing is done to it but to string it; whoever tries is told so. */
    private boolean wantsString(final ServerPlayer player) {
        if (finished()) say(player, Word.WANTS_STRING, 0);
        return finished();
    }

    /** Whether a hand is on the bow already; whoever else tries is told so. */
    private boolean taken(final ServerPlayer player) {
        if (!busy()) return false;
        if (puller != player) say(player, Word.BUSY, 0);
        return true;
    }

    private void begun(final ServerPlayer player) {
        puller = player;
        heard = now();
        level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    /** This player's hand is still on it. */
    public void holds(final ServerPlayer player) {
        if (puller == player) heard = now();
    }

    /** Lets go of the string, which falls back into the last notch it passed; nothing when somebody else holds it. */
    public void letGo(final ServerPlayer player) {
        if (puller != player) return;
        if (stringing != null) strung(player);
        else if (pull != null) letGo();
    }

    /** Their hand is off it without their meaning to, as when their client loses sight of the stick: a string slips off then, however far the bow was bent. */
    public void loses(final ServerPlayer player) {
        if (busy() && puller == player) lost();
    }

    private void lost() {
        if (stringing != null) slippedOff();
        else letGo();
    }

    private void letGo() {
        final int notch = pull.notch(now(), figures());
        pull = null;
        puller = null;
        bow().ifPresent(b -> held = NockItems.with(held, b.hooked(notch)));
        changed();
    }

    /** One tick of a pull, or of bending the bow for its string; asks for the next one while it lasts. */
    void pulled(final ServerLevel level) {
        if (!busy()) return;
        if (now() - heard > SILENT || puller.isRemoved() || !puller.isAlive() || puller.level() != level || !puller.canInteractWithBlock(worldPosition.above(), SLACK)) {
            lost();
            return;
        }
        level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        if (stringing != null) return;
        final Wood wood = pull.wood(now(), figures());
        if (wood == Wood.CRACKED) {
            crack(level);
            return;
        }
        final int notch = pull.notch(now(), figures());
        if (notch > passed) NockSounds.play(level, worldPosition, NockSounds.NOTCH, 0.6f, 0.8f + 0.1f * notch);
        passed = Math.max(passed, notch);
        if (wood == Wood.CREAKS) {
            if (creaked == 0) say(puller, Word.CREAKS, 0);
            if (creaked++ % CREAKING == 0) NockSounds.play(level, worldPosition, NockSounds.CREAK, 1, 0.7f);
        } else if (wood == Wood.FULL && !full) {
            full = true;
            NockSounds.play(level, worldPosition, NockSounds.FULL_DRAW, 1, 1);
            say(puller, Word.FULL, 0);
        }
    }

    private void crack(final ServerLevel level) {
        final ServerPlayer who = puller;
        clear();
        NockSounds.play(level, worldPosition, NockSounds.CRACK, 1, 0.8f);
        final Vec3 at = StickFrame.world(worldPosition, facing(), 0, 0, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STRIPPED_OAK_LOG.defaultBlockState()), at.x, at.y, at.z, 30, 0.5, 0.2, 0.5, 0.05);
        say(who, Word.CRACKED, 0);
        final LootTable table = level.getServer().reloadableRegistries().getLootTable(CRACKED);
        table.getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY)).forEach(stack -> fall(level, worldPosition, stack));
    }

    // ---- stringing (server) ------------------------------------------------------------------------------------------

    /** This player bends the bow against the stick for the bowstring in their main hand, until they let go. */
    public void string(final ServerPlayer player) {
        if (bow().isEmpty() || taken(player)) return;
        if (!bow().get().tillered(figures())) {
            say(player, Word.ROUGH, 0);
            return;
        }
        // the stick's own string comes off
        held = lifted();
        stringing = new Stringing(now());
        begun(player);
        changed();
    }

    /**
     * Lets go of the bow: the loop goes into the notch if the tip was there, and the finished bow into their hand. What they saw was as
     * old as their messages take to come and go, so that much is taken off. A bow that was finished before is what it was, however far it is bent now.
     */
    private void strung(final ServerPlayer player) {
        final long held = Stringing.seen(now() - stringing.start(), player.connection.latency(), figures());
        final ItemStack string = player.getMainHandItem();
        final Stringing.End end = string.is(NockItems.BOWSTRINGS) ? Stringing.end(held, figures()) : Stringing.End.SLIPPED;
        if (end == Stringing.End.SLIPPED) {
            slippedOff();
            return;
        }
        final ItemStack bow;
        final Word word;
        if (finished()) {
            bow = LongbowItem.restrung(this.held);
            word = Word.RESTRUNG;
        } else {
            final Shot shot = Shot.of(bow().orElseThrow(), figures()).strained(Stringing.strain(held, figures()));
            bow = NockItems.strung(this.held, shot);
            word = end == Stringing.End.STRAINED ? Word.STRAINED : Word.strung(Grade.of(shot.trueness()));
        }
        string.consume(1, player);
        clear();
        NockSounds.play(level, worldPosition, NockSounds.STRING_ON, 1, 1);
        if (word == Word.STRAINED) NockSounds.play(level, worldPosition, NockSounds.CREAK, 0.7f, 1);
        say(player, word, 0);
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        else ItemHandlerHelper.giveItemToPlayer(player, bow); // the inventory's own add loses it when a creative player's is full
    }

    private void slippedOff() {
        final ServerPlayer who = puller;
        stringing = null;
        puller = null;
        NockSounds.play(level, worldPosition, NockSounds.STRING_OFF, 0.8f, 1);
        say(who, Word.LOOSE, 0);
        changed();
    }

    // ---- scraping (server) -------------------------------------------------------------------------------------------

    /** One stroke of what is in the main hand on a part of the limbs. */
    public void scrape(final ServerPlayer player, final int part) {
        if (bow().isEmpty() || part < 0 || part >= Limbs.PARTS) return;
        if (busy()) {
            say(player, Word.BUSY, 0);
            return;
        }
        if (wantsString(player)) return;
        final ItemStack knife = player.getMainHandItem();
        if (!knife.is(NockItems.SCRAPERS)) {
            say(player, Word.KNIFE, part);
            return;
        }
        final StickFrame.Place place = StickFrame.part(bow().get().limbs(), part, bow().get().draw(figures()));
        final Scraped s = bow().get().scraped(part, figures());
        if (s.stroke() == Stroke.THIN) {
            say(player, Word.THIN, part);
            return;
        }
        held = NockItems.with(held, s.bow());
        knife.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        NockSounds.play(level, worldPosition, NockSounds.SCRAPE, 0.7f, 0.9f + 0.2f * level.getRandom().nextFloat());
        final Vec3 at = StickFrame.world(worldPosition, facing(), place.x(), place.y(), 0);
        ((ServerLevel) level).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STRIPPED_OAK_LOG.defaultBlockState()), at.x, at.y, at.z, 6, 0.05, 0.02, 0.05, 0.02);
        if (s.stroke() == Stroke.SLIPPED) {
            NockSounds.play(level, worldPosition, NockSounds.CREAK, 1, 1);
            say(player, Word.SLIPPED, 0);
        }
        changed();
    }

    // ---- words ------------------------------------------------------------------------------------------------------

    /**
     * Stands a word beside the bow for the one whose hand it answers (server). Others near see and hear the work, and read nothing (the author,
     * 2027-01-01). It goes the way of the game's own block events, which are for everybody near.
     */
    void say(final ServerPlayer to, final Word what, final int part) {
        triggerEvent(what.ordinal(), part);
        to.connection.send(new ClientboundBlockEventPacket(worldPosition, getBlockState().getBlock(), what.ordinal(), part));
    }

    @Override
    public boolean triggerEvent(final int id, final int part) {
        if (id < 0 || id >= Word.values().length) return super.triggerEvent(id, part);
        word = Word.values()[id];
        wordPart = part;
        wordAt = now();
        return true;
    }

    /** The word standing here now, if any: on a client, one that was said to this player. */
    public Optional<Word> word() {
        return word == null || now() - wordAt >= word.ticks || now() < wordAt ? Optional.empty() : Optional.of(word);
    }

    public int wordPart() {
        return wordPart;
    }

    // ---- what is seen (client) -----------------------------------------------------------------------------------------

    /** Whether the drawing still moves. */
    public boolean moves(final double time) {
        return busy() || time - changedAt < SETTLES;
    }

    public double shownDraw(final double time) {
        if (pull != null) return pull.draw(time, figures());
        if (stringing != null) return stringing.draw(time, figures());
        final double to = bow().map(b -> b.draw(figures())).orElse(0.0);
        return Mth.lerp(settled(time), drawBefore, to);
    }

    public Limbs shownLimbs(final double time) {
        final Limbs to = bow().orElseThrow().limbs();
        final double s = settled(time);
        if (s >= 1 || limbsBefore == null || limbsBefore.equals(to)) return to;
        final List<Double> out = new ArrayList<>(Limbs.PARTS);
        for (int i = 0; i < Limbs.PARTS; i++) out.add(Mth.lerp(s, limbsBefore.stiffness().get(i), to.stiffness().get(i)));
        return new Limbs(out);
    }

    private double settled(final double time) {
        return Mth.clamp((time - changedAt) / SETTLES, 0, 1);
    }

    // ---- keeping and sending ----------------------------------------------------------------------------------------

    static void fall(final Level level, final BlockPos pos, final ItemStack stack) {
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public void clearContent() {
        clear();
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // empty too: a client passes over an update with nothing in it, and would go on showing the bow
        tag.put("held", held.saveOptional(registries));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        final boolean seen = level != null && level.isClientSide() && bow().isPresent();
        final double draw = seen ? shownDraw(now()) : 0;
        final Limbs limbs = seen ? bow().get().limbs() : null;
        held = ItemStack.parseOptional(registries, tag.getCompound("held"));
        if (level == null || !level.isClientSide()) {
            // what somebody began was on the bow that lay here before (/data changes it under their hand), and a save knows of no hand
            pull = null;
            stringing = null;
            puller = null;
            return;
        }
        pull = tag.contains("pulled", Tag.TAG_LONG) && bow().isPresent() ? Pull.begin(bow().get(), figures(), tag.getLong("pulled")) : null;
        stringing = tag.contains("bent", Tag.TAG_LONG) && bow().isPresent() ? new Stringing(tag.getLong("bent")) : null;
        if (!seen) return;
        drawBefore = draw;
        limbsBefore = limbs;
        changedAt = now();
    }

    /** What a client is told: what is saved, and since when the string is being drawn or the bow bent for its own. */
    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = saveCustomOnly(registries);
        if (pull != null) tag.putLong("pulled", pull.start());
        if (stringing != null) tag.putLong("bent", stringing.start());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
