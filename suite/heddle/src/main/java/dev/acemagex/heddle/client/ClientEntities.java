package dev.acemagex.heddle.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The client's entities by UUID (suite/heddle/docs/scenes-props-and-drawings.md): {@code ClientLevel} has no public lookup by UUID, so
 * Heddle keeps a map from the join and leave events of the client's level. A level replaced at travel posts no leave
 * event for its entities, only {@code LevelEvent.Unload}, so that drops the level's entries, and a lookup answers only
 * with an entity of the level the player is in now. Another mod may keep a second server's levels open beside the one
 * that is played, and let the player change over: their entities joined long before that login, and no event says them
 * again. So a logout and a login drop by session, never all. A session's levels share its connection's one
 * {@code RegistryAccess}. Client thread. Internal.
 */
final class ClientEntities {

    private final Map<UUID, Entity> byUuid = new ConcurrentHashMap<>();

    void onJoin(final EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide()) byUuid.put(e.getEntity().getUUID(), e.getEntity());
    }

    void onLeave(final EntityLeaveLevelEvent e) {
        if (e.getLevel().isClientSide()) byUuid.remove(e.getEntity().getUUID(), e.getEntity());
    }

    void onUnload(final LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) byUuid.values().removeIf(x -> x.level() == e.getLevel());
    }

    /** At a logout: what belongs to the session this player leaves. With no player, everything. */
    void onLogout(final Player leaving) {
        if (leaving == null) {
            byUuid.clear();
            return;
        }
        final RegistryAccess session = leaving.level().registryAccess();
        byUuid.values().removeIf(x -> x.level().registryAccess() == session);
    }

    /** At a login: whatever is not of this player's session, should no logout have been said before. */
    void onLogin(final Player arriving) {
        final RegistryAccess session = arriving.level().registryAccess();
        byUuid.values().removeIf(x -> x.level().registryAccess() != session);
    }

    /** The entity with this UUID in the level the player is in now, if loaded and not removed. */
    Entity get(final UUID uuid) {
        final Entity e = byUuid.get(uuid);
        if (e == null || e.isRemoved()) return null;
        return e.level() == Minecraft.getInstance().level ? e : null;
    }
}
