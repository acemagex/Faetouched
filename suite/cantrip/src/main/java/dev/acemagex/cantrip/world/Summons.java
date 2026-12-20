package dev.acemagex.cantrip.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.cantrip.engine.Arena;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** A creature made into a summon [contract 3.5]: its place, its health, its mark and its goals. */
final class Summons {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<ResourceLocation> TOLD = new HashSet<>();

    private Summons() {
    }

    static void notACreature(final ResourceLocation type) {
        if (TOLD.add(type)) LOG.error("Cantrip: a spell summons {}, which is no creature that can fight", type);
    }

    /** Room for its body at a place, or within two blocks of it: several of one cast stand beside each other. */
    static Optional<Vec3> room(final ServerLevel level, final Mob m, final Vec3 at) {
        for (int ring = 0; ring <= 2; ring++) {
            for (int k = 0; k < (ring == 0 ? 1 : 8); k++) {
                final double turn = Math.PI / 4 * k;
                final Optional<Vec3> g = Aim.ground(level, at.add(Math.cos(turn) * ring, 0.1, Math.sin(turn) * ring));
                if (g.isEmpty()) continue;
                final var box = m.getDimensions(m.getPose()).makeBoundingBox(g.get());
                if (level.noCollision(m, box) && level.getEntitiesOfClass(Mob.class, box).isEmpty()) return g;
            }
        }
        return Optional.empty();
    }

    static void prepare(final World world, final Mob m, final Arena.SummonRequest r, final Vec3 at) {
        final float yaw = world.living(r.owner()).map(o -> o.getYRot()).orElse(0F);
        m.moveTo(at.x, at.y, at.z, yaw, 0);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        final AttributeInstance health = m.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(Math.max(1, r.health()));
        m.setHealth(m.getMaxHealth());
        m.setPersistenceRequired();                                                       // it ends when the spell says, not when nobody is near
        m.setCanPickUpLoot(false);
        m.setData(CantripEntities.SUMMON.get(), r.owner());
        SummonGoals.give(m, world, r.owner());
    }
}
