package dev.acemagex.heddle.api;

import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Posted on {@code NeoForge.EVENT_BUS}, on the server thread, when a real player's fresh right-click found nothing to
 * do with either hand: the game's own right-click ran on the player's client and ended with nothing used and nothing
 * refused (or, with the server setting {@code input.while_mining} on, the press came while a block was being mined,
 * which the game ignores). Heddle's client reports it and the server checks what it can first (alive, not a spectator,
 * no menu open, no item in use, the same hotbar slot, in reach, a rate limit, the sneaking setting).
 *
 * <p>Not cancellable: it is a notice. Mods that share it (a knack's activation, a stint's mark in phase 2b) take turns
 * by listener priority; the first that acts calls {@link #setHandled()}, and a listener that finds it handled steps
 * aside. A mod that gives a right-click a meaning of its own through the game's events uses it up on the client too, so
 * that click never reaches this event (suite/README.md, the rules for a suite mod).
 *
 * <p>What the server cannot check is that the client's click really found nothing: a modified client can claim one.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 6); notes are one {@code long} per mod since 0.9.0 (api-sketch-0.9.md, section 9).
 * Documentation: suite/heddle/docs/actions.md.
 */
public final class UnusedUseEvent extends PlayerEvent {

    private final HitResult hit;
    private final boolean whileMining;
    private final Map<ResourceLocation, Long> notes;
    private boolean handled;

    /** Made by Heddle. */
    public UnusedUseEvent(final ServerPlayer player, final HitResult hit, final boolean whileMining, final Map<ResourceLocation, Long> notes) {
        super(player);
        this.hit = Objects.requireNonNull(hit, "hit");
        this.whileMining = whileMining;
        this.notes = Map.copyOf(notes);
    }

    @Override
    public ServerPlayer getEntity() {
        return (ServerPlayer) super.getEntity();
    }

    /** The player who clicked. */
    public ServerPlayer getPlayer() {
        return getEntity();
    }

    /** What the click was aimed at, rebuilt on the server: a block hit, an entity hit, or a miss. */
    public HitResult getHit() {
        return hit;
    }

    public ItemStack getMainHand() {
        return getEntity().getMainHandItem();
    }

    public ItemStack getOffhand() {
        return getEntity().getOffhandItem();
    }

    /** Whether the press came while a block was being mined. */
    public boolean whileMining() {
        return whileMining;
    }

    /** A mod's client note ({@code UnusedUseClientHandler}), if its client attached one. */
    public OptionalLong note(final ResourceLocation id) {
        final Long n = notes.get(id);
        return n == null ? OptionalLong.empty() : OptionalLong.of(n);
    }

    public boolean isHandled() {
        return handled;
    }

    /** Marks the click as acted on, so later listeners step aside. */
    public void setHandled() {
        this.handled = true;
    }
}
