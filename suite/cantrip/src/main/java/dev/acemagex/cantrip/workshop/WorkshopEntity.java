package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.block.WorkshopBlock;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/**
 * What stands behind each block of the workshop: its parts, which are Helve's, are in the world while it is loaded, and one door asks
 * whether a player may touch it. What lies on it is told to clients by its parts alone.
 */
public abstract class WorkshopEntity extends BlockEntity implements Clearable {

    private static final ResourceLocation ASKER = Cantrip.id("workshop");

    /** The keys of the parts that are there now. */
    private final Set<String> there = new HashSet<>();
    @Nullable
    private SurfaceHandle handle;

    protected WorkshopEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    /** Which of the workshop's surfaces this is. */
    protected abstract ResourceLocation kind();

    /** Its parts as they are now, measured from the middle of the block's bottom. */
    protected abstract List<Part> parts();

    /** Who answers for its parts. */
    protected abstract SurfaceOwner hands();

    /** The part that a click on the block itself stands for with what this player holds; none, and it does nothing. */
    protected abstract Optional<String> beside(ServerPlayer player);

    /** All that lies on it, taken off. */
    protected abstract List<ItemStack> fall();

    protected final ServerLevel server() {
        return (ServerLevel) level;
    }

    /** The side it was placed from, or was turned to since. */
    public final Direction front() {
        return getBlockState().getValue(WorkshopBlock.FACING);
    }

    /** Where its parts are measured from. */
    protected final Vec3 origin() {
        return Vec3.atBottomCenterOf(worldPosition);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null || level.isClientSide() || isRemoved()) return;
        final List<Part> parts = parts();
        there.clear();
        parts.forEach(p -> there.add(p.key()));
        handle = HelveApi.surfaces().put(server(), new SurfaceId(kind(), worldPosition), origin(), parts, hands());
    }

    /** A command that puts another block here, or moves this one, empties it first: without this, a moved staff would be there twice. */
    @Override
    public final void clearContent() {
        fall();
        show(part -> true);
    }

    /** Its parts turn with the block, whoever turns it. */
    @Override
    public void setBlockState(final BlockState state) {
        final Direction was = front();
        super.setBlockState(state);
        if (handle != null && front() != was) show(part -> false);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (handle != null) handle.remove();
        handle = null;
    }

    /**
     * Shows its parts as they are now, and saves.
     *
     * @param changed which of them hold another thing than before: a click by a player who saw the one before is then refused
     */
    protected final void show(final Predicate<String> changed) {
        setChanged();
        if (handle == null) return;
        final List<Part> now = parts();
        for (final String key : List.copyOf(there)) if (now.stream().noneMatch(p -> p.key().equals(key))) {
            there.remove(key);
            handle.drop(key);
        }
        for (final Part p : now) {
            there.add(p.key());
            if (changed.test(p.key())) handle.changed(p);
            else handle.draw(p);
        }
    }

    /** A click on the block itself, beside every part. */
    final void clicked(final ServerPlayer player) {
        final Optional<String> part = beside(player);
        if (part.isEmpty()) return;
        final Use use = new Use(player, new SurfaceId(kind(), worldPosition), part.get(), Use.Phase.PRESS);
        final Answer may = hands().mayUse(use);
        may.reason().ifPresent(why -> player.displayClientMessage(why, true));
        if (!may.yes()) return;
        hands().used(use);
        hands().used(use.at(Use.Phase.END));
        player.swing(InteractionHand.MAIN_HAND, true);                                        // the client could not tell that something came of it
    }

    /** Into the hand if it is free, else the pack, else at their feet. */
    final void give(final ServerPlayer player, final ItemStack what) {
        ItemHandlerHelper.giveItemToPlayer(player, what, player.getInventory().selected);
    }

    /** Every sound of the workshop is a placeholder. */
    final void sound(final SoundEvent sound) {
        server().playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.8F, 1);
    }

    /**
     * The one door to what lies here: the game's own protection of a place, which a click on a part never meets, then a stint that
     * has claimed it, then whoever guards the land.
     */
    public final Answer mayTouch(final ServerPlayer player, final TouchKind kind) {
        if (!server().mayInteract(player, worldPosition)) return Answer.no(Component.translatable("cantrip.workshop.protected"));
        if (HeddleApi.inputClaims().at(level, worldPosition, PickButton.USE).filter(c -> c.outranks(InputClaims.SPELL_BAND)).isPresent()) {
            return Answer.no(Component.translatable("cantrip.workshop.claimed"));
        }
        final Verdict v = HeddleApi.actions().mayTouch(new TouchActor.Player(player), server(), worldPosition, kind, ASKER);
        return v.passed() ? Answer.YES : v.reason().map(Answer::no).orElse(Answer.NO);
    }
}
