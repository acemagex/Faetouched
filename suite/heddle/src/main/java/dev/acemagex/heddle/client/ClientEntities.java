package dev.acemagex.heddle.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The client's entities by UUID (suite/heddle/docs/scenes-props-and-drawings.md): {@code ClientLevel} has no public lookup by UUID, so
 * Heddle keeps a map from the join and leave events of the client's level. A level replaced at travel posts no leave
 * event for its entities, only {@code LevelEvent.Unload}, so that drops the level's entries, and a lookup answers only
 * with an entity of the level the player is in now. Client thread. Internal.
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

    void clear() {
        byUuid.clear();
    }

    /** The entity with this UUID in the level the player is in now, if loaded and not removed. */
    Entity get(final UUID uuid) {
        final Entity e = byUuid.get(uuid);
        if (e == null || e.isRemoved()) return null;
        return e.level() == Minecraft.getInstance().level ? e : null;
    }
}
