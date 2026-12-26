package dev.acemagex.haftandhelm.mend;

import dev.acemagex.haftandhelm.api.block.BenchHooks;
import dev.acemagex.haftandhelm.data.Build;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Mend;
import dev.acemagex.haftandhelm.data.Piece;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.make.Making;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.haftandhelm.wear.Wearing;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * How a click works a mending bench. What a stroke does is {@link Mending}'s, what pieces come to is {@link Making}'s, and where
 * all of it is kept is {@link LaidTools}'; this only brings them hands, sounds and words. A machine's click passes it by: a tool
 * it laid would be in nobody's save. So does the click of one who has just died: what they took up would be gone with the hand
 * that took it.
 */
public final class BenchWork implements BenchHooks {

    /** How often a player's tools are looked after, and how often one is told that there is no room, in ticks. */
    private static final int LOOKS = 10;
    private static final int REMINDS = 100;
    /** How many of the tools that some pieces could still become are told by name. */
    private static final int TOLD = 4;
    /** Up to so many items that fit a place are all told by name, of more only the first: the game cuts a line that is too long. */
    private static final int FITTING = 2;

    private final Wearing wearing;
    private final Making making;
    private final Supplier<BlockEntityType<MendingBenchEntity>> type;
    private final Supplier<AttachmentType<LaidTools>> laid;
    private final HeldUse uses = new HeldUse();

    public BenchWork(final Wearing wearing, final Making making, final Supplier<BlockEntityType<MendingBenchEntity>> type, final Supplier<AttachmentType<LaidTools>> laid) {
        this.wearing = wearing;
        this.making = making;
        this.type = type;
        this.laid = laid;
    }

    @Override
    public BlockEntity entity(final BlockPos pos, final BlockState state) {
        return new MendingBenchEntity(type.get(), pos, state);
    }

    // ---- a click ----

    @Override
    public ItemInteractionResult useWith(final ItemStack held, final Level level, final BlockPos pos, final Player player) {
        return click(held, level, pos, player) ? ItemInteractionResult.sidedSuccess(level.isClientSide()) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult use(final Level level, final BlockPos pos, final Player player) {
        return click(player.getMainHandItem(), level, pos, player) ? InteractionResult.sidedSuccess(level.isClientSide()) : InteractionResult.PASS;
    }

    /** Whether the bench took the click. It takes every one while a tool lies there, so nothing is placed or poured on it. */
    private boolean click(final ItemStack held, final Level level, final BlockPos pos, final Player player) {
        if (player.isFakePlayer() || !player.isAlive() || !(level.getBlockEntity(pos) instanceof MendingBenchEntity bench)) return false;
        if (level instanceof ServerLevel server && player instanceof ServerPlayer who) {
            final GlobalPos at = GlobalPos.of(server.dimension(), pos);
            if (!bench.bare() && owner(bench, who) != null) agree(at, bench, owner(bench, who));
            if (bench.bare()) agree(at, bench, who);
            if (bench.bare() && !belongs(held, level)) return false;
            if (uses.goesOn(who)) return true;
            if (bench.bare()) lay(server, at, bench, who, held);
            else work(server, at, bench, who, held);
            return true;
        }
        return !bench.bare() || belongs(held, level);
    }

    /** Whether a bare bench takes it: a tool of parts, or a piece of one. */
    private boolean belongs(final ItemStack held, final Level level) {
        return wearing.toolOf(held, level).isPresent() || wearing.catalog(level).pieceOf(held).isPresent();
    }

    /** What the hand does to what lies there: puts a piece to it, knocks one out, mends it, or takes it up. */
    private void work(final ServerLevel level, final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer who, final ItemStack held) {
        final Catalog catalog = wearing.catalog(level);
        final List<ItemStack> lying = bench.isOf(who) ? who.getData(laid).at(at) : List.of();
        final Optional<Piece> piece = bench.isOf(who) ? catalog.pieceOf(held) : Optional.empty();
        final Making.Join join = piece.isPresent() ? making.join(catalog, lying, held) : new Making.Join.Nothing();
        if (join instanceof Making.Join.Fits fits) {
            put(level, at, bench, who, held, fits.pieces());
            return;
        }
        final Making.Knocked knocked = making.knocked(catalog, lying, held);
        if (!knocked.out().isEmpty()) {
            knock(level, at, bench, who, knocked);
        } else if (catalog.mends().values().stream().anyMatch(m -> m.where() == Mend.Where.BENCH && with(m, held))) {
            stroke(level, at, bench, who, held);
        } else if (piece.isPresent()) {
            say(who, join instanceof Making.Join.Taken taken ? Component.translatable("haftandhelm.make.taken", place(taken.place()))
                    : Component.translatable("haftandhelm.make.nothing", held.getHoverName()));
        } else {
            take(level, at, bench, who);
        }
    }

    private static boolean with(final Mend mend, final ItemStack held) {
        return mend.with().isPresent() && mend.with().get().test(held);
    }

    /** What a player's save says is so, and the picture follows: after a crash the block may be older or newer than they are. */
    private void agree(final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer owner) {
        final List<ItemStack> lying = owner.getData(laid).at(at);
        if (lying.isEmpty() && !bench.bare()) bench.clear();
        if (!lying.isEmpty() && !ItemStack.listMatches(bench.shown(), lying)) bench.show(owner, lying);
    }

    /** From now on this is what lies there, in the owner's save and to be seen. */
    private void lies(final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer owner, final List<ItemStack> now) {
        owner.getData(laid).lay(at, now);
        if (now.isEmpty()) bench.clear();
        else bench.show(owner, now);
    }

    /** Whose tool lies there; null while they are away. */
    @Nullable
    private static ServerPlayer owner(final MendingBenchEntity bench, final ServerPlayer who) {
        return bench.isOf(who) ? who : who.server.getPlayerList().getPlayer(bench.owner());
    }

    private void lay(final ServerLevel level, final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer who, final ItemStack held) {
        if (!LaidTools.canKeep(held, level.registryAccess())) {
            say(who, Component.translatable("haftandhelm.bench.cannot_keep", held.getHoverName()));
            return;
        }
        final boolean piece = wearing.toolOf(held, level).isEmpty();
        final List<ItemStack> now = making.settled(wearing.catalog(level), List.of(held.split(1)));
        lies(at, bench, who, now);
        level.playSound(null, at.pos(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
        if (piece) say(who, becomes(level, now));
        else uses.done(who);
    }

    private void put(final ServerLevel level, final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer who, final ItemStack held, final List<ItemStack> now) {
        if (!now.stream().allMatch(s -> LaidTools.canKeep(s, level.registryAccess()))) {
            say(who, Component.translatable("haftandhelm.bench.cannot_keep", held.getHoverName()));
            return;
        }
        heard(level, at.pos(), wearing.catalog(level).pieceOf(held));
        held.shrink(1);                                                                    // it lies there now, in creative too
        lies(at, bench, who, now);
        say(who, becomes(level, now));
    }

    /** What is knocked out goes to its owner's pack: what still holds together stays a tool. */
    private void knock(final ServerLevel level, final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer who, final Making.Knocked knocked) {
        if (who.getInventory().items.stream().filter(ItemStack::isEmpty).count() < knocked.out().size()) {
            say(who, Component.translatable("haftandhelm.make.no_room"));
            return;
        }
        lies(at, bench, who, knocked.left());
        for (final ItemStack out : knocked.out()) {
            heard(level, at.pos(), wearing.catalog(level).pieceOf(out));
            who.getInventory().setItem(who.getInventory().getFreeSlot(), out);
        }
        say(who, Component.translatable("haftandhelm.make.out", Wearing.listed(knocked.out().stream().map(ItemStack::getHoverName).toList())));
    }

    /** What loose pieces are now, or could still become and what that lacks: the one line that teaches it. */
    private Component becomes(final ServerLevel level, final List<ItemStack> now) {
        final Catalog catalog = wearing.catalog(level);
        if (now.size() == 1 && !wearing.madeOf(now.getFirst()).isEmpty()) return Component.translatable("haftandhelm.make.made", now.getFirst().getHoverName());
        final List<Build> builds = making.builds(catalog, now, Build.Fit.BEGUN);
        if (builds.isEmpty()) return Component.translatable("haftandhelm.make.nothing", now.getLast().getHoverName());
        final List<Component> names = builds.stream().map(b -> new ItemStack(BuiltInRegistries.ITEM.get(b.makes())).getHoverName()).distinct().toList();
        if (names.size() > 1) {
            final MutableComponent some = Wearing.listed(names.stream().limit(TOLD).toList());
            return Component.translatable("haftandhelm.make.becomes", names.size() > TOLD ? some.append(", ...") : some);
        }
        // several may make this one tool, and what any of them takes will do
        return Component.translatable("haftandhelm.make.lacks", names.getFirst(),
                Wearing.listed(making.lacks(catalog, now, builds.getFirst()).stream().map(place -> lacking(catalog, builds, place)).toList()));
    }

    /** A place with what would fit there: by its word alone nobody knows that a joint is a wedge. */
    private Component lacking(final Catalog catalog, final List<Build> builds, final String place) {
        final List<Component> fits = making.fitting(catalog, builds, place).stream().map(ItemStack::getHoverName).distinct().toList();
        if (fits.isEmpty()) return place(place);
        return Component.translatable("haftandhelm.make.fits", place(place), fits.size() > FITTING ? Component.empty().append(fits.getFirst()).append(", ...")
                : ComponentUtils.formatList(fits, Component.translatable("haftandhelm.make.or"), c -> c));
    }

    /** A place's name: a pack's translation, or the word its files use. */
    private static Component place(final String place) {
        return Component.translatableWithFallback("haftandhelm.place." + place, place.replace('_', ' '));
    }

    private static void heard(final ServerLevel level, final BlockPos pos, final Optional<Piece> piece) {
        level.playSound(null, pos, piece.flatMap(Piece::sound).map(Wearing::sound).orElse(SoundEvents.WOOD_HIT), SoundSource.BLOCKS, 0.8F, 1);
    }

    private void take(final ServerLevel level, final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer who) {
        if (!bench.isOf(who)) {
            say(who, Component.translatable("haftandhelm.bench.not_yours", bench.ownerName()));
            return;
        }
        if (!who.getMainHandItem().isEmpty()) {
            say(who, Component.translatable("haftandhelm.bench.hand_full"));
            return;
        }
        who.setItemInHand(InteractionHand.MAIN_HAND, who.getData(laid).take(at));
        final List<ItemStack> left = making.settled(wearing.catalog(level), who.getData(laid).at(at));
        lies(at, bench, who, left);
        level.playSound(null, at.pos(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 1);
        if (left.isEmpty()) uses.done(who);
        else say(who, becomes(level, left));
    }

    private void stroke(final ServerLevel level, final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer who, final ItemStack held) {
        final ServerPlayer owner = owner(bench, who);
        if (owner == null) {
            say(who, Component.translatable("haftandhelm.bench.owner_away", bench.ownerName()));
            return;
        }
        final List<ItemStack> all = owner.getData(laid).at(at);
        final ItemStack lying = all.size() == 1 ? all.getFirst() : ItemStack.EMPTY;         // loose pieces are mended once they are a tool
        final Catalog catalog = wearing.catalog(level);
        final Optional<Tool> tool = wearing.toolOf(lying, level);
        final Wear wear = wearing.wearOf(lying);
        final Predicate<Mend> has = m -> with(m, held) && Spend.enough(m, held, who);
        switch (tool.isEmpty() ? new Mending.Stroke.Nothing() : Mending.stroke(catalog, tool.get(), wear, bench.begun(), has)) {
            case Mending.Stroke.Nothing none -> say(who, tool.flatMap(t -> Mending.best(catalog, t, wear, Mend.Where.BENCH, m -> with(m, held)))
                    .map(few -> Component.translatable("haftandhelm.mend.too_few", few.mend().uses()))
                    .orElseGet(() -> Component.translatable("haftandhelm.mend.nothing", held.getHoverName())));
            case Mending.Stroke.Going going -> {
                bench.begun(Optional.of(going.begun()));
                struck(level, at.pos(), going.offer().mend(), held);
                who.displayClientMessage(Component.translatable("haftandhelm.mend.stroke", Wearing.words(going.offer().mend().name()),
                        going.begun().strokes(), going.offer().mend().takes()), true);
            }
            case Mending.Stroke.Done done -> {
                struck(level, at.pos(), done.offer().mend(), held);
                wearing.setWear(lying, done.wear());
                bench.show(owner, all);
                Spend.on(done.offer().mend(), held, who, InteractionHand.MAIN_HAND);
                say(who, wearing.line(tool.orElseThrow(), done.wear(), done.offer().place()));
            }
        }
    }

    /** What a press comes to: it is said once, and the press does no more. */
    private void say(final ServerPlayer who, final Component line) {
        who.displayClientMessage(line, true);
        uses.done(who);
    }

    private static void struck(final ServerLevel level, final BlockPos pos, final Mend mend, final ItemStack held) {
        mend.sound().ifPresent(s -> level.playSound(null, pos, Wearing.sound(s), SoundSource.BLOCKS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.2F));
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, held.copyWithCount(1)), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 5, 0.2, 0.05, 0.2, 0.03);
    }

    // ---- a tool whose bench is gone ----

    /** Brings back a tool whose bench was broken, blown up or carried off, once its place is loaded with its owner in the game. */
    public void tick(final PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer who) || who.tickCount % LOOKS != 0 || !who.isAlive() || !who.hasData(laid)) return;
        final LaidTools mine = who.getData(laid);
        for (final GlobalPos at : mine.places()) {
            final ServerLevel level = who.server.getLevel(at.dimension());
            if (level != null && !level.isOutsideBuildHeight(at.pos())) {
                if (level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(at.pos().getX()), SectionPos.blockToSectionCoord(at.pos().getZ())) == null) continue;
                if (level.getBlockEntity(at.pos()) instanceof MendingBenchEntity bench && (bench.bare() || bench.isOf(who))) {
                    agree(at, bench, who);
                    continue;
                }
            }
            while (!mine.at(at).isEmpty()) {
                final int slot = who.getInventory().getFreeSlot();
                final Component name = mine.at(at).getLast().getHoverName();
                if (slot < 0) {
                    if (who.tickCount % REMINDS == 0) who.displayClientMessage(Component.translatable("haftandhelm.bench.no_room", name), true);
                    break;
                }
                who.displayClientMessage(Component.translatable("haftandhelm.bench.back", name), true);
                who.getInventory().setItem(slot, mine.take(at));
            }
        }
        if (mine.isEmpty()) who.removeData(laid);
    }
}
