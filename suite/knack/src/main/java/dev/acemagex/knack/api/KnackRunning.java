package dev.acemagex.knack.api;

import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** A player's runs, cooldowns and each knack's small data. Implemented by Knack only; reached through
 *  {@link KnackApi#running()}. The server writes; either side reads (by the player's level). Since 0.1.0. */
public interface KnackRunning {

    Optional<KnackRun> run(ServerPlayer player, ResourceLocation knack);

    /** A list: more than one may run. */
    List<KnackRun> runs(ServerPlayer player);

    /** Either side, by the player's level. */
    KnackView view(Player player, ResourceLocation knack);

    /** Either side; 0 when none. On the player's clock. */
    long cooldownUntil(Player player, ResourceLocation knack);

    /** Until the player's clock + ticks. */
    void startCooldown(ServerPlayer player, ResourceLocation knack, long ticks);

    void clearCooldown(ServerPlayer player, ResourceLocation knack);

    /** Either side; a copy, empty when none. On the server, during a fall's margin, the value before the fall. */
    CompoundTag data(Player player, ResourceLocation knack);

    /**
     * Server: replaces a knack's small data for a RISE, on both sides at once, sent to the player when it differs.
     * Never every tick. A knack's data is Knack's to clear: at death, at a reload and on leaving survival every knack's
     * data is cleared, so data is for state that should not outlive those; cooldowns are kept through all three.
     */
    void updateData(ServerPlayer player, ResourceLocation knack, UnaryOperator<CompoundTag> change);

    /**
     * Server: replaces it for a FALL the server decides: sent to the client at once, while the server's own reads keep
     * the value before it for {@link KnackRuns#MARGIN_TICKS}, so the client falls first. A fall inside an open margin
     * replaces the client's value (sent only if it differs) and keeps the held value and its end; a rise
     * ({@link #updateData}) inside a margin ends it.
     */
    void fallData(ServerPlayer player, ResourceLocation knack, UnaryOperator<CompoundTag> change);
}
