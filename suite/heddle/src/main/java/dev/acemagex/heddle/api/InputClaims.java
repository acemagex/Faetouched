package dev.acemagex.heddle.api;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/**
 * Claims on places for a player's input (H-C6 (a), the author's rule of 2026-12-12: a stint's input comes before a
 * spell's). A mod registers the places that take a player's input (a set of blocks, a box, an entity) and the kinds of
 * block or entity that offer it, each in a band; any mod asks, on either side, whether a place is claimed above its own
 * band, and steps aside if so. Where several claims take the button at one place, the answer is the one with the highest
 * band; a tie goes to the claim made first. Implemented by Heddle only; reached through {@link HeddleApi#inputClaims()}.
 *
 * <p>Each side answers from its own table: the server from the claims made, a client from what the server sent it (its
 * own dimension only). A side is told by the level ({@code isClientSide()}), never by the dist.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 2). Documentation: suite/heddle/docs/claims.md.
 */
public interface InputClaims {
    /** The band a spell asks from (activities.md: 10 to 19, beside a knack's mode). */
    int SPELL_BAND = 10;
    /** The band a stint claims in (activities.md: 20 to 29). */
    int STINT_BAND = 20;

    /** Claims a place for a player's input. Server thread. Sent to every player in the level's dimension, now and as they arrive. */
    InputClaim claim(InputClaimRequest request);

    /**
     * Claims, by kind, every block whose block is in {@code kinds.blocks()} and every entity whose type is in
     * {@code kinds.entities()}, in every dimension. One set per owner: a later call replaces the owner's earlier one, an
     * empty one clears it. A running server's thread; sent to every player, now and as they join. Kind claims are not
     * saved: they are cleared when the server stops, and a mod claims again when its server starts. Logged once per owner
     * when it holds more than 64 blocks or an entity type whose category is not {@code MISC} (creatures, villagers and
     * golems among them), since it then keeps spells off much of what a player stands near.
     */
    void claimKinds(KindClaim kinds);

    /**
     * The strongest claim, taking {@code button}, on the block or entity under this player's crosshair, within the player's
     * reach: the game's own pick (blocks by their outline shape to the block range, entities within the entity range and
     * nearer than the block). On a client it answers for the local player only (another player: empty), from the frame's
     * crosshair, and a pick volume of a scene under the crosshair now and taking {@code button} counts as a claim (source
     * {@link ClaimSource#SCENE}). Server or client thread, by the player's level.
     */
    Optional<ClaimedInput> under(Player player, PickButton button);

    /**
     * The strongest claim, taking {@code button}, on what the asker's own aim ray hit, only when the hit is within the
     * asker's reach ({@code canInteractWithBlock(pos, 0)} or {@code canInteractWithEntity(entity, 0)}): a hit beyond reach,
     * or a miss, answers nothing, so a bolt aimed at a far vein is never refused.
     */
    Optional<ClaimedInput> atHit(Player asker, HitResult hit, PickButton button);

    /** The strongest claim, taking {@code button}, on that block, at any distance (for a mod that measures reach itself). */
    Optional<ClaimedInput> at(Level level, BlockPos pos, PickButton button);

    /** The strongest claim, taking {@code button}, on that entity, at any distance. */
    Optional<ClaimedInput> at(Entity entity, PickButton button);
}
