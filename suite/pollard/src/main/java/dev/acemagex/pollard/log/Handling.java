package dev.acemagex.pollard.log;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.pollard.item.PollardSounds;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.WoodShare;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What a player does to a lying log with their hands: begin to work it up, or chop it to pieces the ordinary way. Server thread. */
final class Handling {

    /**
     * What a log's worth of wood holds out against, in a tool's speed times the strength of a blow: an iron axe takes one off
     * with each full blow. A placeholder.
     */
    private static final double HOLDS = 6;

    private Handling() {
    }

    /** Whether the click was for Stint, which finds the log by its target file; a no is told to whoever clicked. */
    static boolean begin(final FelledLog log, final ServerPlayer player) {
        return switch (StintApi.stints().touch(player, new Touched.OfEntity(log))) {
            case StintStart.NotThis n -> false;
            case StintStart.Refused no -> {
                player.displayClientMessage(no.reason(), true);
                yield true;
            }
            default -> true;
        };
    }

    /** Why this player may not cut it up or take it; asked before the work begins, before each cut, at a blow, and before it is lifted. */
    static Optional<Component> refusal(final FelledLog log, final ServerPlayer player) {
        if (log.held()) return Optional.of(Component.translatable("pollard.log.carried"));
        return HeddleApi.actions().mayTouch(new TouchActor.Player(player), player.serverLevel(), log.blockPosition(), TouchKind.BREAK, LogKind.ID).reason();
    }

    /** The same for what is done to all of it at once: nor while another works on it. */
    static Optional<Component> refused(final FelledLog log, final ServerPlayer player) {
        final Set<UUID> workers = StintApi.records(player.server).get(LogKind.identity(log)).map(stint -> stint.holders()).orElse(Set.of());
        return !workers.isEmpty() && !workers.contains(player.getUUID()) ? Optional.of(Component.translatable("pollard.log.worked")) : refusal(log, player);
    }

    /** One blow. Blows add up, whoever strikes them, until it comes apart; a creative player is rid of it at once, for nothing. */
    static void strike(final FelledLog log, final ServerPlayer player) {
        final Optional<Timber> wood = log.timber();
        final ItemStack tool = player.getMainHandItem();
        if (wood.isEmpty() || log.isRemoved() || !player.isCreative() && !tool.is(ItemTags.AXES)) return;
        final Optional<Component> no = refused(log, player);
        if (no.isPresent()) {
            player.displayClientMessage(no.get(), true);
            return;
        }
        final Timber timber = wood.get();
        final double blow = player.getAttackStrengthScale(0.5F) * tool.getDestroySpeed(Logs.bark(timber));
        player.resetAttackStrengthTicker();
        splinters(player.serverLevel(), timber, middle(log, timber));
        if (player.isCreative()) {
            log.discard();
            return;
        }
        final ItemStack with = tool.copy();
        tool.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        final double holds = HOLDS * Arrays.stream(timber.voxels(b -> true)).sum() / WoodShare.LOG;
        if (!log.chopped(blow / holds)) return;
        Logs.drop(player.serverLevel(), timber, timber.wood(), middle(log, timber), with);
        log.discard();
    }

    private static Vec3 middle(final FelledLog log, final Timber timber) {
        return log.position().add(timber.lying(new Vec3(0, timber.length() / 2.0, 0)));
    }

    /** What is heard and seen of a cut or a blow. */
    static void splinters(final ServerLevel level, final Timber timber, final Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, PollardSounds.CHOP.get(), SoundSource.BLOCKS, 0.8F, 0.9F + 0.2F * level.random.nextFloat());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Logs.bark(timber)), at.x, at.y + 0.3, at.z, 12, 0.25, 0.1, 0.25, 0.05);
    }
}
