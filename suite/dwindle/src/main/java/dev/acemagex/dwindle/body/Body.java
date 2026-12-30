package dev.acemagex.dwindle.body;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.rules.Numbers;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * A player's attributes follow the size the game gives them, whoever set it. The same on the server and on the player's own computer,
 * at the start of each tick, since one of them changes with sprinting and each word from the server sweeps the client's away. Nothing
 * here is ever saved.
 */
public final class Body {

    /** Our own part of the size. */
    public static final ResourceLocation SIZE = Dwindle.id("size");
    /** What follows from the size, one on each attribute. */
    public static final ResourceLocation FOLLOWS = Dwindle.id("follows");

    /** What one attribute is multiplied by; or what is added to it, where the game's own value is nothing. */
    private interface Factor {
        double at(Numbers n, double size, Player player);
    }

    private record Follower(Holder<Attribute> attribute, Operation how, Factor factor) { }

    private static final List<Follower> FOLLOWERS = List.of(
            times(Attributes.MOVEMENT_SPEED, (n, size, player) -> n.pace(size, player.isSprinting())),
            times(Attributes.JUMP_STRENGTH, (n, size, player) -> n.jump(size)),
            times(Attributes.GRAVITY, (n, size, player) -> player.isFallFlying() ? n.glide(size) : n.gravity(size)),
            times(Attributes.STEP_HEIGHT, (n, size, player) -> n.step(size)),
            times(Attributes.BLOCK_INTERACTION_RANGE, (n, size, player) -> n.reach(size)),
            times(Attributes.ENTITY_INTERACTION_RANGE, (n, size, player) -> n.reachCreatures(size)),
            times(Attributes.FALL_DAMAGE_MULTIPLIER, (n, size, player) -> n.falls(size)),
            times(NeoForgeMod.SWIM_SPEED, (n, size, player) -> n.swim(size)),
            // its value is 0 for everybody, and any multiple of that stays 0
            new Follower(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, Operation.ADD_VALUE, (n, size, player) -> 1 - n.walk(size)));

    private Body() {
    }

    private static Follower times(final Holder<Attribute> attribute, final Factor factor) {
        return new Follower(attribute, Operation.ADD_MULTIPLIED_TOTAL, (n, size, player) -> factor.at(n, size, player) - 1);
    }

    /** Sets what differs from what the size asks for, and makes the box and the eyes fit the size at once, before the body moves. */
    public static void follow(final Player player) {
        final Numbers n = Settings.of(player.level().isClientSide);
        final double size = player.getScale();
        for (final Follower f : FOLLOWERS) {
            final AttributeInstance on = player.getAttribute(f.attribute());
            if (on != null) set(on, FOLLOWS, size < 1 ? f.factor().at(n, size, player) : 0, f.how());
        }
        // the game does this too, but at the end of the tick
        if (Math.abs(player.getBbWidth() - player.getDimensions(player.getPose()).width()) > 1e-5) player.refreshDimensions();
    }

    /** What a push on this body is multiplied by, where no attribute covers it: 1 for whoever is no small player. */
    public static double push(final LivingEntity body) {
        return body instanceof Player player ? Settings.of(player.level().isClientSide).walk(player.getScale()) : 1;
    }

    /** How many more steps a body takes on the same way. */
    public static double strides(final Player player) {
        return Settings.of(player.level().isClientSide).strides(player.getScale(), player.isSprinting());
    }

    /** What flying in creative is multiplied by. A spectator has no body, and crosses the world as ever. */
    public static double flight(final Player player) {
        return player.isSpectator() ? 1 : Settings.of(player.level().isClientSide).fly(player.getScale());
    }

    /** What a push on open wings is multiplied by. */
    public static double glide(final Player player) {
        return Settings.of(player.level().isClientSide).glide(player.getScale());
    }

    /** What the speeds of climbing are multiplied by. */
    public static double climb(final LivingEntity body) {
        return body instanceof Player player ? Settings.of(player.level().isClientSide).climb(player.getScale()) : 1;
    }

    /** The speed a climber is given upward. */
    public static double climbs(final LivingEntity body, final double own) {
        return body instanceof Player player ? Settings.of(player.level().isClientSide).climbs(player.getScale(), own, player.getGravity()) : own;
    }

    /** The push out of water onto its rim. */
    public static double hop(final LivingEntity body, final double own) {
        return body instanceof Player player && player.getScale() < 1 ? Settings.of(player.level().isClientSide).hop(player.getScale(), player.getGravity()) : own;
    }

    /** The game gives every sprinting jump the same push ahead. Takes off what is too much for this body. */
    public static void jumped(final LivingEntity body) {
        final double push = push(body);
        if (push == 1 || !body.isSprinting()) return;
        final double turn = Math.toRadians(body.getYRot());
        final double surplus = SPRINTING_JUMP * (1 - push);
        body.addDeltaMovement(new Vec3(Math.sin(turn) * surplus, 0, -Math.cos(turn) * surplus));
    }

    /** {@code LivingEntity.jumpFromGround}. */
    private static final double SPRINTING_JUMP = 0.2;

    /** The attributes that follow a body's size. */
    public static List<Holder<Attribute>> attributes() {
        return FOLLOWERS.stream().map(Follower::attribute).toList();
    }

    /** The factor an attribute holds from us at this moment, which is not always the one it should have. */
    public static double held(final Player player, final Holder<Attribute> attribute) {
        final AttributeInstance on = player.getAttribute(attribute);
        final AttributeModifier ours = on == null ? null : on.getModifier(FOLLOWS);
        return ours == null ? 1 : 1 + ours.amount();
    }

    /** Makes our part of the size this; 1 takes it away. The body follows at once. */
    static void size(final Player player, final double size) {
        set(scale(player), SIZE, size - 1, Operation.ADD_MULTIPLIED_TOTAL);
        follow(player);
    }

    /** The size a player would have with this in place of our own part. */
    static double sizeWith(final Player player, final double ours) {
        final AttributeInstance scale = scale(player);
        double sum = scale.getBaseValue();
        for (final AttributeModifier m : scale.getModifiers()) if (m.operation() == Operation.ADD_VALUE) sum += m.amount();
        double whole = sum;
        for (final AttributeModifier m : scale.getModifiers()) if (m.operation() == Operation.ADD_MULTIPLIED_BASE) whole += sum * m.amount();
        for (final AttributeModifier m : scale.getModifiers()) if (m.operation() == Operation.ADD_MULTIPLIED_TOTAL && !m.id().equals(SIZE)) whole *= 1 + m.amount();
        return Attributes.SCALE.value().sanitizeValue(whole * ours);
    }

    /** What others do to a player's size, by name: for {@code /dwindle look}. */
    public static List<String> others(final Player player) {
        final List<String> out = new ArrayList<>();
        final AttributeInstance scale = scale(player);
        if (scale.getBaseValue() != 1) out.add("base " + scale.getBaseValue());
        for (final AttributeModifier m : scale.getModifiers()) if (!m.id().equals(SIZE)) out.add(m.id() + " " + m.amount());
        return out;
    }

    private static AttributeInstance scale(final Player player) {
        return Objects.requireNonNull(player.getAttribute(Attributes.SCALE), "a player without a size");
    }

    private static void set(final AttributeInstance on, final ResourceLocation id, final double amount, final Operation how) {
        final AttributeModifier is = on.getModifier(id);
        if (amount == 0) {
            if (is != null) on.removeModifier(id);
        } else if (is == null || is.amount() != amount || is.operation() != how) {
            on.addOrUpdateTransientModifier(new AttributeModifier(id, amount, how));
        }
    }
}
