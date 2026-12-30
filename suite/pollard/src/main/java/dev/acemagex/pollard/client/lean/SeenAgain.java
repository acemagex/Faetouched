package dev.acemagex.pollard.client.lean;

import com.mojang.logging.LogUtils;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * What a tooltip is to name beside a leaning tree. Jade looks for itself: from the camera to the place the game gave, which
 * is on the block as it stands, and at blocks as they stand. So it may find an upright trunk that isn't seen, or go past what
 * is. Its own classes are named under compat only, where this is asked.
 */
public final class SeenAgain {

    private static final Logger LOG = LogUtils.getLogger();
    /** Jade makes the box of a creature or an item larger by this much if it is no larger than this. */
    private static final double SMALL = 0.3;

    private static boolean asked;

    private SeenAgain() {
    }

    // ---- whether Jade asks -----------------------------------------------------------------------------------------

    /** Jade has taken the hook. */
    public static void taken() {
        asked = true;
    }

    /** Once every mod has loaded, Jade's plugins with them: one line on how it stands. */
    static void tell() {
        if (!ModList.get().isLoaded("jade")) LOG.info("Pollard: without Jade, so there is no tooltip to correct beside leaning trees");
        else if (asked) LOG.info("Pollard: Jade's tooltip names what is seen beside leaning trees");
        else unfit();
    }

    /** This version of Jade is another than the hook was made for. */
    public static void unfit() {
        LOG.warn("Pollard: this version of Jade does not take Pollard's hook, so beside a leaning tree its tooltip may name a block that is not seen there");
    }

    // ---- what it is to name ----------------------------------------------------------------------------------------

    /** Where that is seen which the crosshair is on; none where blocks are drawn as they stand. */
    @Nullable
    public static Vec3 place(final HitResult now) {
        return place(now, SeenPick.given());
    }

    /**
     * What is to be named: what was found, where that is right, or else the hit on the block that is seen there, as the block
     * stands. The ray goes through {@link #place}, from where the other mod looks.
     */
    public static HitResult name(final HitResult found, final HitResult now, final BlockGetter level, final ClipContext ray) {
        final AABB creature = found instanceof final EntityHitResult hit ? hit.getEntity().getBoundingBox() : null;
        return name(found, creature, now, SeenPick.given(), level, ray, Leaning.INSTANCE);
    }

    @Nullable
    static Vec3 place(final HitResult now, @Nullable final HitResult given) {
        if (given == null) return null;
        return beside(now, given) ? given.getLocation() : now.getLocation();
    }

    /** @param creature the box of the creature or the item that was found; none if it is a block */
    static HitResult name(final HitResult found, @Nullable final AABB creature, final HitResult now, @Nullable final HitResult given, final BlockGetter level, final ClipContext ray, final SeenPick.Trees trees) {
        final HitResult own = level.clip(ray);
        final HitResult seen = SeenPick.of(level, ray, own, trees);
        final boolean beside = beside(now, given);
        if (seen == own && !beside) return found;
        // it was looked for on the way to the block as that stands, which is another way only if the block is seen beside that
        if (creature != null && (!beside || meets(creature, ray.getFrom(), seen.getLocation()))) return found;
        HitResult stands = SeenPick.standing(seen);
        // the eye and the camera are not quite in one place, so at an edge the ray may go by
        if (stands.getType() == HitResult.Type.MISS && now.getType() == HitResult.Type.BLOCK) stands = now;
        return same(found, stands) ? found : stands;
    }

    /** Whether the game's hit is on a block that is seen beside it. */
    private static boolean beside(final HitResult now, @Nullable final HitResult given) {
        return given != null && SeenPick.standing(given) == now && now != given;
    }

    /** As Jade finds a creature: also one whose box the look begins in, such as a contraption that one stands on. */
    private static boolean meets(final AABB creature, final Vec3 from, final Vec3 to) {
        final AABB box = creature.getSize() < SMALL ? creature.inflate(SMALL) : creature;
        return box.contains(from) || box.clip(from, to).isPresent();
    }

    private static boolean same(final HitResult one, final HitResult other) {
        return one.getType() == HitResult.Type.BLOCK && other.getType() == HitResult.Type.BLOCK
                && ((BlockHitResult) one).getBlockPos().equals(((BlockHitResult) other).getBlockPos());
    }
}
