package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.way.Body;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps one that swims where it is to be in the water as long as its tree runs: as deep as it floats, or under water where its way had
 * it go there. One that breathes air is sent up for that in time, or under a roof to the nearest place that has some. What the game has
 * water do to its height counts only as it falls in, and where the game's own way-finding has it get out.
 */
final class Afloat {
    /** Its numbers where the body file has none. All placeholders. */
    private static final double DRAFT = 0.7;
    private static final double SHARE = 0.55;
    private static final double UP = 0.1;
    private static final double DOWN = 0.1;
    /** The game's water ends so far under the top of its block, and way-finding has it full. */
    private static final double SHORT = 1 / 9.0;
    /** Going down faster than it dives by so much, it fell in, and up faster than it rises, something threw it: the water slows it, and nothing else. */
    private static final double FELL = 0.02;
    /** It comes up with so many ticks of air left at the least, and with no more than such a share of all it holds. */
    private static final int LEAST = 20;
    private static final double MOST = 1 / 3.0;
    /** Ticks between two looks up. */
    private static final int LOOKS = 5;
    /** How fast it goes up a bank that the game's way-finding has it swim against: as fast as the game lifts others there. */
    private static final double BANK = 0.3;
    /** For one that has nobody to go to. */
    private static final Tree.TaskSpec NOBODY = nobody();

    private final Life life;
    /** When its way last had it go. */
    private int swum = -1;
    /** Whether its way took it under water: one that was pushed in comes up. */
    private boolean dived;
    private boolean gasps;
    private int looked = -LOOKS;
    private boolean open;
    /** Whether the game's way-finding knows that it swims, and what that took it for before. */
    private boolean told;
    private boolean floated;
    /** Goes for air where no task of its tree has it go anywhere. */
    @Nullable private Walks alone;

    Afloat(final Life life) {
        this.life = life;
    }

    private static Tree.TaskSpec nobody() {
        final Tree.TaskSpec spec = new Tree.TaskSpec();
        spec.type = "go_to";
        spec.settings = new Json.Obj();
        return spec;
    }

    /** How a creature swims by its file, or null for one that does not. */
    @Nullable
    static Body.Swim of(final Mob mob, final Tree.Body file, final double out) {
        final Map<String, Double> n = file.swim;
        if (n == null) return null;
        final EntityDimensions upright = mob.getDimensions(Pose.STANDING);
        double tall = upright.height();
        for (final Object box : file.boxes.values()) tall = Math.max(tall, (Double) ((List<?>) box).get(1));
        final boolean breathes = mob.canBreatheUnderwater();
        final double draft = n.getOrDefault("draft", DRAFT * tall);
        return new Body.Swim(breathes ? draft : Math.min(draft, upright.eyeHeight()), n.getOrDefault("share", SHARE), n.getOrDefault("up", UP), n.getOrDefault("down", DOWN), n.getOrDefault("under", breathes ? Double.MAX_VALUE : mob.getMaxAirSupply() / 2.0), n.getOrDefault("out", out));
    }

    /** A tick begins: whether it needs air, until it has all it holds. */
    void breathes() {
        final Mob mob = life.mob;
        final boolean swims = life.grown.tree().body.swim != null;
        if (swims != told) {
            final PathNavigation game = mob.getNavigation();
            if (swims) floated = game.canFloat();
            game.setCanFloat(swims || floated);
            told = swims;
        }
        if (!swims || mob.canBreatheUnderwater() || !mob.isInWater()) {
            gasps = false;
            return;
        }
        final int air = mob.getAirSupply();
        final int most = mob.getMaxAirSupply();
        if (air >= most) gasps = false;
        else if (air < Math.max(LEAST, most - swim().under()) && (air < Math.max(LEAST, most * MOST) || !opens())) gasps = true;
    }

    /** Whether it is to come up for air, and can: straight up. */
    boolean comesUp() {
        if (!gasps) return false;
        return opens();
    }

    /** Whether it needs air, cannot go straight up for that, and its way would have it there in so many ticks only, which is too late. */
    boolean chokes(final double until) {
        return gasps && !opens() && until > life.mob.getAirSupply();
    }

    /** Ticks that it may stay under water yet, by what a dive of it may take and by its air; without end for one that breathes there. */
    double left() {
        final Mob mob = life.mob;
        if (life.grown.tree().body.swim == null || mob.canBreatheUnderwater()) return Double.MAX_VALUE;
        final int air = mob.getAirSupply();
        return Math.min(swim().under() - (mob.getMaxAirSupply() - air), air);
    }

    /** Whether nothing keeps it from going straight up to where it floats. */
    private boolean opens() {
        if (life.age - looked >= LOOKS) {
            looked = life.age;
            final Mob mob = life.mob;
            final BlockPos.MutableBlockPos at = mob.blockPosition().mutable();
            int up = 0;
            while (up < Body.DEEP && mob.level().getFluidState(at.move(Direction.UP)).is(FluidTags.WATER)) up++;
            final AABB box = mob.getBoundingBox();
            final double lifts = Math.max(0, mob.blockPosition().getY() + up + 1 - draft(swim()) - mob.getY());
            open = !mob.level().getBlockCollisions(mob, box.expandTowards(0, lifts, 0)).iterator().hasNext();
        }
        return open;
    }

    /** Whether it has its head out of the water and no more than a part of its air: before it dives it takes all it holds. */
    boolean fills() {
        final Mob mob = life.mob;
        return !mob.canBreatheUnderwater() && mob.getAirSupply() < mob.getMaxAirSupply() && !mob.isEyeInFluid(FluidTags.WATER);
    }

    /**
     * Its way has it go in this tick.
     *
     * @param rise  how far up that has it go, or not a number where the game is to say
     * @param lifts whether that takes it out of the water
     * @param dives whether it goes under water there
     * @param has   its motion up before
     * @return its motion up now
     */
    double swims(final double rise, final boolean lifts, final boolean dives, final double has) {
        swum = life.age;
        dived = dives;
        if (Double.isNaN(rise)) return has;
        if (lifts) return rise;
        if (!life.mob.isInWater() || has < -swim().down() - FELL) return has;
        return rise > 0 ? Math.min(rise, Math.max(0, lift(swim()))) : rise; // where water runs thin it is not as high as its map has it
    }

    /** Under a roof it needs air also while nobody has it go: then it goes for that as {@code go_to} would. */
    private void alone() {
        if (life.walker() == null && life.crossing == null && chokes(Double.MAX_VALUE)) {
            if (alone == null) alone = new Walks(life, NOBODY);
            alone.tick();
            return;
        }
        if (alone != null) alone.stop();
        alone = null;
    }

    /** Its tasks had their turn: where its way did not have it go, it stays as deep as it floats, or comes back to that; under water it stays where its way took it, and one that breathes there wherever it is. */
    void rests() {
        alone();
        final Mob mob = life.mob;
        if (life.grown.tree().body.swim == null || swum == life.age || !mob.isInWater() || mob.isPassenger() || life.crossing != null) return;
        final Body.Swim swim = swim();
        final double lift = lift(swim);
        final Vec3 goes = mob.getDeltaMovement();
        if (lift <= 0) dived = false;
        if (lift <= 0 && mob.onGround() || goes.y < -swim.down() - FELL) return;
        if (mob.horizontalCollision && lift < BANK && !mob.getNavigation().isDone()) { // the game's way-finding has it at a bank
            mob.setDeltaMovement(goes.x, BANK, goes.z);
            return;
        }
        if (goes.y > swim.up() + FELL) return; // something threw it up
        final Walks way = life.walker() == null ? alone : life.walker();
        final boolean keeps = lift > 0 && !comesUp() && swim.under() > 0 && (mob.canBreatheUnderwater() || dived && way != null && way.under());
        mob.setDeltaMovement(goes.x, keeps ? 0 : Mth.clamp(lift, -swim.down(), swim.up()), goes.z);
    }

    private Body.Swim swim() {
        return of(life.mob, life.grown.tree().body, 0);
    }

    /** Blocks from where it is up to where it floats; less than 0 for down. */
    private double lift(final Body.Swim swim) {
        return water() + SHORT - draft(swim);
    }

    /** As it goes now: none lies deeper than its box is high. */
    private double draft(final Body.Swim swim) {
        return Math.min(swim.draft(), life.mob.getBbHeight());
    }

    /** How high the water stands over its feet, in its box. What falls carries it nowhere, but up for air. */
    private double water() {
        final Mob mob = life.mob;
        if (gasps) return mob.getFluidHeight(FluidTags.WATER);
        final AABB box = mob.getBoundingBox().deflate(1e-3);
        double high = 0;
        for (final BlockPos b : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            final FluidState is = mob.level().getFluidState(b);
            if (is.is(FluidTags.WATER) && !Cubes.falls(is)) high = Math.max(high, b.getY() + is.getHeight(mob.level(), b) - mob.getY());
        }
        return high;
    }
}
