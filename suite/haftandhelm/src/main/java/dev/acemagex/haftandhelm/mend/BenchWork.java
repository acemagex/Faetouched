package dev.acemagex.haftandhelm.mend;

import dev.acemagex.haftandhelm.api.block.BenchHooks;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Mend;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.haftandhelm.wear.Wearing;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
 * How a click works a mending bench. What a stroke does is {@link Mending}'s, and where the tool is kept is {@link LaidTools}';
 * this only brings them hands, sounds and words. A machine's click passes it by: a tool it laid would be in nobody's save. So
 * does the click of one who has just died: what they took up would be gone with the hand that took it.
 */
public final class BenchWork implements BenchHooks {

    /** How often a player's tools are looked after, and how often one is told that there is no room, in ticks. */
    private static final int LOOKS = 10;
    private static final int REMINDS = 100;

    private final Wearing wearing;
    private final Supplier<BlockEntityType<MendingBenchEntity>> type;
    private final Supplier<AttachmentType<LaidTools>> laid;
    private final HeldUse uses = new HeldUse();

    public BenchWork(final Wearing wearing, final Supplier<BlockEntityType<MendingBenchEntity>> type, final Supplier<AttachmentType<LaidTools>> laid) {
        this.wearing = wearing;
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
            if (bench.bare() && wearing.toolOf(held, level).isEmpty()) return false;
            if (uses.goesOn(who)) return true;
            if (bench.bare()) lay(server, at, bench, who, held);
            else if (wearing.catalog(level).mends().values().stream().anyMatch(m -> m.where() == Mend.Where.BENCH && with(m, held))) stroke(server, at, bench, who, held);
            else take(server, at, bench, who);
            return true;
        }
        return !bench.bare() || wearing.toolOf(held, level).isPresent();
    }

    private static boolean with(final Mend mend, final ItemStack held) {
        return mend.with().isPresent() && mend.with().get().test(held);
    }

    /** What a player's save says is so, and the picture follows: after a crash the block may be older or newer than they are. */
    private void agree(final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer owner) {
        final ItemStack tool = owner.getData(laid).at(at);
        if (tool.isEmpty() && !bench.bare()) bench.clear();
        if (!tool.isEmpty() && !ItemStack.matches(bench.shown(), tool)) bench.show(owner, tool);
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
        final ItemStack tool = held.split(1);
        who.getData(laid).lay(at, tool);
        bench.show(who, tool);
        level.playSound(null, at.pos(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
        uses.done(who);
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
        bench.clear();
        level.playSound(null, at.pos(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 1);
        uses.done(who);
    }

    private void stroke(final ServerLevel level, final GlobalPos at, final MendingBenchEntity bench, final ServerPlayer who, final ItemStack held) {
        final ServerPlayer owner = owner(bench, who);
        if (owner == null) {
            say(who, Component.translatable("haftandhelm.bench.owner_away", bench.ownerName()));
            return;
        }
        final ItemStack lying = owner.getData(laid).at(at);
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
            case Mending.Stroke.Done all -> {
                struck(level, at.pos(), all.offer().mend(), held);
                wearing.setWear(lying, all.wear());
                bench.show(owner, lying);
                Spend.on(all.offer().mend(), held, who, InteractionHand.MAIN_HAND);
                say(who, wearing.line(tool.orElseThrow(), all.wear(), all.offer().place()));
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
            final int slot = who.getInventory().getFreeSlot();
            if (slot < 0) {
                if (who.tickCount % REMINDS == 0) who.displayClientMessage(Component.translatable("haftandhelm.bench.no_room", mine.at(at).getHoverName()), true);
                continue;
            }
            who.displayClientMessage(Component.translatable("haftandhelm.bench.back", mine.at(at).getHoverName()), true);
            who.getInventory().setItem(slot, mine.take(at));
        }
        if (mine.isEmpty()) who.removeData(laid);
    }
}
