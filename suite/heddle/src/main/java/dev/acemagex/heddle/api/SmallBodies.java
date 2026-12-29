package dev.acemagex.heddle.api;

import dev.acemagex.heddle.Heddle;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What lies between the tiny and the large (docs/body-size.md): a creature that wasn't made to notice tiny players doesn't, and a
 * tiny player does no harm to anybody larger. Whoever picks out a player, or strikes in a player's name, asks here. Among the tiny
 * everything stays as it is.
 *
 * <p>Since 0.31.0.
 */
public final class SmallBodies {

    /** The size up to which a body is tiny: a quarter, at which a player is 45 cm tall. */
    public static final double TINY = 1 / 4.0;

    /** Creatures that do notice tiny players, larger as they are. A pack adds its hunters; Heddle names none. */
    public static final TagKey<EntityType<?>> NOTICES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Heddle.MOD_ID, "notices_tiny"));

    /** Ticks from one harmless hit that is felt to the next, as between two of the game's. */
    private static final int BETWEEN = 10;
    /** The push of any plain hit in the game, a snowball's too. */
    private static final double PUSH = 0.4;
    /** When each was last hit so, on the server's thread. */
    private static final Map<Entity, Long> FELT = new WeakHashMap<>();

    private SmallBodies() {
    }

    /** Whether a body is tiny now, whatever made it so. */
    public static boolean tiny(@Nullable final Entity body) {
        return body instanceof LivingEntity && BodySize.of(body) <= TINY;
    }

    /** Whether this creature passes them over: a tiny player before one who is larger, and not made to notice them. Struck or not. */
    public static boolean overlooks(final Entity looker, @Nullable final Entity them) {
        return them instanceof Player && tiny(them) && !tiny(looker) && !looker.getType().is(NOTICES);
    }

    /** Whether nothing that comes from one can harm the other: from a tiny player to a living body that isn't tiny. */
    public static boolean harmless(@Nullable final Entity from, @Nullable final Entity to) {
        final Entity whole = to instanceof PartEntity<?> part ? part.getParent() : to; // a dragon's wing is the dragon
        return from instanceof Player && whole instanceof LivingEntity && tiny(from) && !tiny(whole);
    }

    /**
     * What a {@link #harmless} hit is felt as, instead of its harm. A player feels a snowball: the sound of a hit and a small push,
     * and no damage. (The game's own does nothing to a player: a hit of 0 ends before both.) A creature feels nothing, and those
     * near hear that the blow did nothing. At most one in ten ticks is felt, whoever sends them. On the server's thread.
     *
     * @param from the tiny player
     * @param at   where it came from: they are pushed away from there
     */
    public static void brush(final Player from, final LivingEntity to, final Vec3 at) {
        if (!(to.level() instanceof ServerLevel level) || !to.isAlive()) return;
        final Long last = FELT.get(to);
        final long now = level.getGameTime();
        if (last != null && now >= last && now - last < BETWEEN) return;
        if (!(to instanceof ServerPlayer player)) {
            FELT.put(to, now);
            level.playSound(null, to.getX(), to.getY(0.5), to.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.5f, 1.4f);
            return;
        }
        final DamageSource source = level.damageSources().playerAttack(from);
        if (player.getAbilities().invulnerable || player.isInvulnerableTo(source) || !from.canHarmPlayer(player)) return;
        FELT.put(to, now);
        level.broadcastDamageEvent(player, source); // which they hear for themselves, and everybody else by the next line
        player.playSound(source.type().effects().sound(), 1, (level.random.nextFloat() - level.random.nextFloat()) * 0.2f + 1);
        final double dx = at.x - player.getX();
        final double dz = at.z - player.getZ();
        if (dx * dx + dz * dz < 1.0E-6) return; // from right above or below: no way to be pushed
        player.knockback(PUSH, dx, dz);
        player.hurtMarked = true;
    }

    /**
     * The ray by which somebody points at a block, by its outline, as the game draws it. A tiny player among grass and flowers looks out
     * of the plant their eyes are in; for everybody else it is the game's own.
     */
    public static ClipContext look(final Vec3 from, final Vec3 to, final ClipContext.Fluid fluid, final Entity who) {
        return who instanceof Player && tiny(who) ? new FromWithin(from, to, fluid, who) : new ClipContext(from, to, ClipContext.Block.OUTLINE, fluid, who);
    }

    /** Passes by what one can walk through and stands in. */
    private static final class FromWithin extends ClipContext {
        FromWithin(final Vec3 from, final Vec3 to, final Fluid fluid, final Entity who) {
            super(from, to, Block.OUTLINE, fluid, who);
        }

        @Override
        public VoxelShape getBlockShape(final BlockState state, final BlockGetter level, final BlockPos pos) {
            final VoxelShape shape = super.getBlockShape(state, level, pos);
            if (shape.isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) return shape;
            final Vec3 eyes = getFrom().subtract(pos.getX(), pos.getY(), pos.getZ());
            for (final AABB part : shape.toAabbs()) if (part.contains(eyes)) return Shapes.empty();
            return shape;
        }
    }
}
