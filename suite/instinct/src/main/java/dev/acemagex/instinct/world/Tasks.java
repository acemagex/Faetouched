package dev.acemagex.instinct.world;

import com.google.gson.JsonParser;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.way.Line;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** How each task of the shelf is done in the world. */
final class Tasks {
    private Tasks() {
    }

    /** How a task ended: done, or failed and why. */
    record Ended(boolean done, String why) {
        static final Ended DONE = new Ended(true, null);

        static Ended failed(final String why) {
            return new Ended(false, why);
        }
    }

    /** A task of an active state while it runs. Made as its state begins; ticked before the mind thinks. */
    abstract static class Running {
        final Life life;
        final Json.Obj settings;

        Running(final Life life, final Tree.TaskSpec spec) {
            this.life = life;
            this.settings = spec.settings;
        }

        /** One tick of it; null while it goes on. */
        @Nullable
        abstract Ended tick();

        /** A state that commits lies inside its own: it waits, and goes on after. */
        void pause(final boolean on) {
        }

        /** Its state is over, however it ended. */
        void stop() {
        }

        /** What way-finding answers, for a task that goes somewhere; else null. */
        @Nullable
        String going() {
            return null;
        }

        /** What lies on its way next, for a task that goes somewhere; else null. */
        @Nullable
        String ahead() {
            return null;
        }
    }

    private static final Map<String, BiFunction<Life, Tree.TaskSpec, Running>> KNOWN = new HashMap<>();

    static {
        KNOWN.put("go_to", (l, s) -> l.grown.tree().body.fly != null ? new Soars.Goes(l, s) : l.grown.tree().body.way == null ? new GoTo(l, s) : new Walks(l, s));
        KNOWN.put("wander", (l, s) -> l.grown.tree().body.fly != null ? new Soars.Wanders(l, s, false) : new Wander(l, s, false));
        KNOWN.put("stroll", (l, s) -> l.grown.tree().body.fly != null ? new Soars.Wanders(l, s, true) : new Wander(l, s, true));
        KNOWN.put("float_ahead", Soars.Leads::new);
        KNOWN.put("face", Face::new);
        KNOWN.put("play", Play::new);
        KNOWN.put("hit", Hit::new);
        KNOWN.put("reach_for", ReachFor::new);
        KNOWN.put("throw", Throw::new);
        KNOWN.put("cross", Crossings.Cross::new);
        KNOWN.put("hold_turn", HoldTurn::new);
        KNOWN.put("summon", Summons.Summon::new);
    }

    static boolean known(final String type) {
        return KNOWN.containsKey(type);
    }

    /** Why a creature with this body cannot do it, or null. */
    @Nullable
    static String cannot(final String type, final Tree.Body body) {
        if (!known(type)) return "\"" + type + "\" cannot be done in the game yet";
        return type.equals("float_ahead") && body.fly == null ? "\"float_ahead\" is for one that flies: its body file needs a \"fly\" in its \"way\"" : null;
    }

    /** A task of the test creatures' own, which only does this each tick. */
    static void forTests(final String type, final Consumer<Life> what) {
        KNOWN.put(type, (l, s) -> new Running(l, s) {
            @Override
            Ended tick() {
                what.accept(life);
                return null;
            }
        });
    }

    static Running begin(final Life life, final Tree.TaskSpec spec) {
        return KNOWN.get(spec.type).apply(life, spec);
    }

    static double flat(final Mob mob, final Vec3 to) {
        final double x = to.x - mob.getX();
        final double z = to.z - mob.getZ();
        return Math.sqrt(x * x + z * z);
    }

    /**
     * {@code go_to} for a creature whose body file has no {@code way}: in one straight line where that is clear, else by the game's own way-finding; looked at again as its goal
     * moves. The game's goes from block to block in eighths of a turn and slows a creature at every corner, so no pace would hold.
     */
    private static final class GoTo extends Running {
        private static final int AGAIN = 10;
        private static final int NO_WAY_AGAIN = 20;
        /** Blocks further than asked that still count as there, for one that is there or can come no nearer. */
        private static final double NEAR = 1;
        private String going = "looking";
        private int looked = -NO_WAY_AGAIN;
        /** The way leads only to the nearest place it can get to. */
        private boolean partly;
        /** Where it stood, and where its goal was, when it last looked. */
        private Vec3 stood = Vec3.ZERO;
        private Vec3 aim = Vec3.ZERO;
        private boolean straight;
        private boolean open;
        private static final int LOOKS = 5;
        private static final int TRIES = 5;
        private static final int WALKS = 100;
        private boolean steep;
        private boolean waits;
        /** How far the straight line is clear, and how high the ground is there. */
        private double clear;
        private double edge;
        /** It keeps to the straight line up to what cuts it, to cross that: walking leads nowhere, or a long way round. */
        private boolean crosses;
        /** Its goal has moved aside, so the line it is on is laid anew before the look for there. No other look turns it: one tells where it will be. */
        private boolean turns;
        /** How far the line was clear when it last stood because a look asked for that. */
        private double halted;
        /** Whether its last steps had come to their end as the look it is on began. */
        private boolean ended;
        private static final double NEARER = 1.5;
        /** Blocks that whom it goes to may move aside of the line it is on before a look that goes on is for another place than theirs. */
        private static final double ASIDE = 3;
        /**
         * Looks in vain from as near as it gets, and once there were enough: until when it does not look again, and where it stood
         * and wanted to go. Then it tries anew only for another place, and only where walking leads nowhere.
         */
        private int vain;
        private boolean gaveUp;
        private int walksUntil;
        private Vec3 gaveUpAt = Vec3.ZERO;
        private Vec3 refused = Vec3.ZERO;
        /** Where the way of the game's that it is on leads. */
        @Nullable private BlockPos led;

        GoTo(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
        }

        @Override
        String going() {
            return waits ? null : going;
        }

        @Override
        String ahead() {
            return waits || !going.equals("under_way") ? null : !straight && !(crosses && open) ? "round" : steep ? "steep" : "open";
        }

        /** Sets out in a straight line, if its whole body can go it. Gives whether it does. */
        private boolean line(final Vec3 to, final double gap) {
            final Mob mob = life.mob;
            straight = false;
            clear = 0;
            edge = mob.getY();
            if (gap <= 0.5 || !(mob.getNavigation() instanceof GroundPathNavigation)) return false;
            final Line.Steep s = life.steep();
            final Line.Seen seen = new Ground(mob).look((to.x - mob.getX()) / gap, (to.z - mob.getZ()) / gap, gap, s);
            clear = seen.far();
            edge = seen.y();
            // a line cut short says nothing of what lies past it: then it keeps what it knew
            final boolean cut = seen.far() < Math.min(s.within(), gap) - 0.01;
            steep = seen.steep() < s.ahead() || steep && (cut || seen.climb() >= s.level());
            if (seen.far() < gap - 0.01 || Math.abs(seen.y() - to.y) >= 1.5) return false;
            straight = make(to.x, seen.y(), to.z);
            return straight;
        }

        /** Sends it straight to a point, whatever lies between. */
        private boolean make(final double x, final double y, final double z) {
            final Mob mob = life.mob;
            // a point of the game's path is the corner of its block, and a creature makes for half its own width, in whole blocks, past that
            final double half = Math.floor(mob.getBbWidth() + 1) / 2;
            final BlockPos end = new BlockPos((int) Math.round(x - half), Mth.floor(y + 0.01), (int) Math.round(z - half));
            return mob.getNavigation().moveTo(new Path(List.of(new Node(end.getX(), end.getY(), end.getZ())), end, true), 1.0);
        }

        /**
         * Keeps to the straight line although something cuts it, and looks for a crossing as it comes. Looking is dear, so only
         * where walking leads nowhere or half as far again, only every few ticks, and not for a while once nothing was found from
         * as near as it gets.
         */
        private boolean across(final Vec3 to, final double gap) {
            final Mob mob = life.mob;
            if (life.thinks != life.age - 1) ended = mob.getNavigation().isDone(); // as the look begins: it may have it stand
            if (turns) toEdge(to, gap);
            turns = false;
            life.offer = Crossings.look(life, to, clear, null);
            if (life.thinks == life.age) { // it is not done: until then it goes on as it went, so that a look can tell where it will be
                open = clear > (open ? 7 : 12);
                if (life.stands || clear < 1) mob.getNavigation().stop();
                else if (mob.getNavigation().isDone()) toEdge(to, gap);
                return true;
            }
            // one that is offered and not taken is in vain too, and so is a look from where its last steps ended short of the edge
            if ((clear < 1.5 || ended) && ++vain > TRIES) {
                crosses = false;
                gaveUp = true;
                gaveUpAt = mob.position();
                walksUntil = life.age + WALKS;
                refused = to;
                return false;
            }
            // open ground still for one with the room to keep its stride, and to come into it at first
            open = clear > (open ? 7 : 12);
            final boolean halts = life.halts && clear <= halted - NEARER;
            if (halts) halted = clear;
            if (halts) mob.getNavigation().stop(); // it stands where the look wants it to
            else toEdge(to, gap);
            return true;
        }

        /** Along the straight line to what cuts it, where it stands. */
        private void toEdge(final Vec3 to, final double gap) {
            final Mob mob = life.mob;
            if (clear < 1) mob.getNavigation().stop();
            else make(mob.getX() + (to.x - mob.getX()) / gap * clear, edge, mob.getZ() + (to.z - mob.getZ()) / gap * clear);
        }

        /** Whether whom it goes to is no longer where its look leads: well aside of the line it is on, behind it, or before what cuts it. */
        private boolean elsewhere(final Vec3 to) {
            final Vec3 at = life.mob.position();
            final double x = aim.x - at.x;
            final double z = aim.z - at.z;
            final double far = Math.hypot(x, z);
            if (far < 1) return to.distanceTo(aim) > ASIDE; // right over or under it there is no line
            final double along = (x * (to.x - at.x) + z * (to.z - at.z)) / far;
            final double aside = Math.abs(x * (to.z - at.z) - z * (to.x - at.x)) / far;
            return aside > ASIDE || along < 0 || along < clear - 0.5 && Math.abs(to.y - at.y) < 1.5;
        }

        private static double length(final Path path) {
            double sum = 0;
            for (int i = 1; i < path.getNodeCount(); i++) sum += path.getNode(i).distanceTo(path.getNode(i - 1));
            return sum;
        }

        /**
         * Whether its goal has moved on and the game will call its straight way to where that was done as it next moves. Looking
         * only then would cost a tick without a way, a whole step: one a little faster than its goal would never win it back.
         */
        private boolean runsOut(final Vec3 to) {
            final Mob mob = life.mob;
            final Path path = mob.getNavigation().getPath();
            if (!straight || path == null || path.isDone() || to.distanceTo(aim) < 0.5) return false;
            // the game's own reckoning, along each axis by itself
            final double half = mob.getBbWidth() / 2;
            final double near = half > 0.375 ? half : 0.75 - half;
            final Vec3 end = path.getEntityPosAtNode(mob, path.getNodeCount() - 1);
            return Math.abs(end.x - mob.getX()) <= near && Math.abs(end.z - mob.getZ()) <= near;
        }

        @Override
        void pause(final boolean on) {
            waits = on;
            crosses = false; // it may stand elsewhere when it goes on
            life.thinks = -999;
            if (on) {
                life.mob.getNavigation().stop();
                return;
            }
            // what it knew of the way was for where it stood
            looked = -NO_WAY_AGAIN;
            going = "looking";
            partly = false;
            gaveUp = false;
        }

        /** Whether it may look for a crossing: not where it has just looked in vain, nor off a way round that it then took. */
        private boolean mayTry(final Vec3 to, final boolean leads) {
            return !gaveUp || !leads && life.age >= walksUntil && (to.distanceTo(refused) > 3 || life.mob.position().distanceTo(gaveUpAt) > 3);
        }

        @Override
        void stop() {
            life.mob.getNavigation().stop();
            life.thinks = -999; // nor does whoever goes somewhere next go on with this one's look
        }

        @Override
        Ended tick() {
            if (waits) return null;
            final Mob mob = life.mob;
            final var way = mob.getNavigation();
            final Vec3 to = life.where(settings.get("to"));
            if (to == null) {
                way.stop();
                going = "idle";
                return null;
            }
            final double within = life.number(settings.get("within"), 2);
            // near enough on the level: there. Over or under it, only once no way leads nearer, by a crossing either
            final double off = flat(mob, to);
            final boolean level = Math.abs(to.y - mob.getY()) < 2;
            if (off <= within + (going.equals("arrived") ? NEAR : 0) && (level || way.isDone() && !going.equals("looking") && !(off > 0.5 && Crossings.may(life) && mayTry(to, false)))) {
                way.stop();
                going = "arrived";
                return null;
            }
            if (going.equals("arrived")) going = "looking";
            if (crosses && life.thinks == life.age - 1 && Crossings.may(life)) { // the look it began goes on
                if (!mob.onGround() && !mob.isInLiquid()) { // nor does it cross from the air: the look waits
                    life.thinks = life.age;
                    return null;
                }
                clear = Math.max(0, clear - flat(mob, stood));
                stood = mob.position();
                if (elsewhere(to)) {
                    life.thinks = -999;
                    turns = true;
                    looked = life.age - LOOKS; // a new look, for where they are now
                } else {
                    final boolean on = across(to, off);
                    // done, it comes on for a while before the next one; or it gives up, and takes another way at once
                    if (life.thinks != life.age) looked = on ? life.age : life.age - NO_WAY_AGAIN;
                    if (on) return null;
                    way.stop();
                    going = "looking"; // it has not looked for that other way yet
                }
            }
            final int since = life.age - looked;
            // its way is at an end and it is not there: it came as near as it can, or something holds it where it stands
            if (!crosses && since >= 2 && way.isDone() && going.equals("under_way") && to.distanceTo(aim) < 0.5 && (partly || mob.position().distanceTo(stood) < 0.5)) {
                going = !partly && level && off <= within + NEAR ? "arrived" : "no_way";
                looked = life.age - 1;
                return null;
            }
            if (since < (crosses ? LOOKS : going.equals("no_way") || partly && !way.isDone() ? NO_WAY_AGAIN : way.isDone() || runsOut(to) ? 2 : AGAIN)) return null;
            if (!mob.onGround() && !mob.isInLiquid()) return null; // the game finds no way from the air
            if (!life.mayLook()) return null;
            looked = life.age;
            stood = mob.position();
            aim = to;
            final boolean was = straight || crosses;
            final boolean clearWay = line(to, off);
            if (clearWay || !Crossings.may(life)) crosses = false;
            if (clearWay) {
                partly = false;
                gaveUp = false;
                going = "under_way";
                return null;
            }
            if (crosses && across(to, off)) return null;
            // the game gives back the way it is on for one to where that led, and does not know that this one was a straight line
            if (was) way.stop();
            // where nothing leads there, the game gives a way to the nearest place instead
            final BlockPos goal = BlockPos.containing(to);
            Path path = way.createPath(goal, Math.max(0, (int) within - 1));
            // whoever else asked for a way there meanwhile makes the game give back the one it is on for it
            if (path != null && path == way.getPath() && !goal.equals(led)) {
                way.stop();
                path = way.createPath(goal, Math.max(0, (int) within - 1));
            }
            partly = path != null && !path.canReach();
            if (off > 0.5 && Crossings.may(life) && mayTry(to, path != null && !partly) && (path == null || partly || length(path) > off * 1.5 + 2)) {
                crosses = true;
                toEdge(to, off); // off the way it was on, before a look that takes its time
                open = false;
                halted = Double.MAX_VALUE;
                vain = 0;
                going = "under_way";
                if (across(to, off)) return null;
            }
            if (path == null || partly && (path.getEndNode() == null || Vec3.atBottomCenterOf(path.getEndNode().asBlockPos()).distanceTo(to) > stood.distanceTo(to) - 1)) {
                way.stop();
                going = "no_way";
                return null;
            }
            led = goal;
            going = way.moveTo(path, 1.0) ? "under_way" : partly ? "no_way" : "arrived";
            return null;
        }
    }

    /** {@code wander} and {@code stroll}: to places near by, on and on or once. */
    private static final class Wander extends Running {
        private static final int TRIES = 10;
        private static final int LONGEST = 600;
        private static final int AGAIN = 20;
        /** Home is one place, maybe far and with no way to it: a second look would find what the first found. */
        private static final int HOME_AGAIN = 200;
        private final boolean once;
        private final Vec3 from;
        private final int began;
        private int tried = -AGAIN;
        /** Places it may yet try before it rests from trying. */
        private int tries;
        private int rests = AGAIN;
        private boolean goes;
        private boolean waits;

        Wander(final Life life, final Tree.TaskSpec spec, final boolean once) {
            super(life, spec);
            this.once = once;
            this.from = life.mob.position();
            this.began = life.age;
        }

        @Override
        void pause(final boolean on) {
            waits = on;
            if (on) stop();
        }

        @Override
        void stop() {
            life.mob.getNavigation().stop();
            goes = false;
        }

        @Override
        Ended tick() {
            if (waits) return null;
            final boolean there = life.mob.getNavigation().isDone();
            if (once && (goes && there || life.age - began >= LONGEST)) return Ended.DONE;
            if (!there) return null;
            if (tries == 0) {
                if (life.age - tried < rests) return null;
                tries = TRIES;
            }
            if (!life.mayLook()) return null;
            tried = life.age;
            final Vec3 round = settings.get("round") == null ? from : life.where(settings.get("round"));
            goes = round != null && pick(round, life.number(settings.get("within"), 10));
            if (goes || round == null) tries = 0;
            return null;
        }

        /** Sets out for a place at random, or home if it stands outside its area. One way is searched for in a tick and no more: ten in one would hold the server up. */
        private boolean pick(final Vec3 round, final double within) {
            final Mob mob = life.mob;
            final Vec3 home = life.homeward();
            rests = home != null ? HOME_AGAIN : AGAIN;
            while (tries > 0) {
                tries = home != null && mob.onGround() ? 0 : tries - 1; // in the air the game looks for none
                final double turn = mob.getRandom().nextDouble() * Math.PI * 2;
                final double far = within * Math.sqrt(mob.getRandom().nextDouble());
                final BlockPos at = home != null ? BlockPos.containing(home) : BlockPos.containing(round.x + Math.cos(turn) * far, mob.getY(), round.z + Math.sin(turn) * far);
                if (!mob.level().isLoaded(at) || !Ground.ready(mob.level(), at.getX() >> 4, at.getZ() >> 4) || home == null && !life.inArea(Vec3.atBottomCenterOf(at))) continue;
                final Path path = mob.getNavigation().createPath(at, 1);
                return path != null && path.getNodeCount() > 1 && (home != null || within >= flat(path.getTarget(), round)) && !life.leadsOut(path, Vec3.atBottomCenterOf(at)) && mob.getNavigation().moveTo(path, 1.0);
            }
            return false;
        }

        private static double flat(final BlockPos at, final Vec3 round) {
            return Math.hypot(at.getX() + 0.5 - round.x, at.getZ() + 0.5 - round.z) - 1;
        }
    }

    /** {@code play}: a clip once, or from a mark on; done at its end. One that carries the body moves it from the tick it begins in. */
    private static final class Play extends Running {
        private final String name;
        private final int ends;
        private final double carries;
        private final float yaw;
        private int began;
        private boolean waits;

        Play(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
            name = String.valueOf(settings.get("clip"));
            final Tree.Clip c = life.grown.tree().body.clips.get(name);
            ends = c.ticks();
            began = life.play(this, name, settings.get("from") == null ? 0 : c.marks().get(String.valueOf(settings.get("from"))));
            carries = c.carries();
            yaw = life.mob.getYRot();
            carry();
            if (settings.get("call") != null && life.member != null) life.member.call(String.valueOf(settings.get("call")));
        }

        /**
         * Takes the body on, straight ahead the way it faced as the clip began. What is set before a creature moves is how far it
         * goes in the tick: drag comes after. Before a wall, an edge or what harms it it stands, and lets the clip run out.
         */
        private void carry() {
            if (carries == 0) return;
            final Mob mob = life.mob;
            mob.getNavigation().stop();
            life.heading = yaw;
            if (!mob.onGround()) return; // in the air it goes on as it flew
            final double x = -Math.sin(Math.toRadians(yaw));
            final double z = Math.cos(Math.toRadians(yaw));
            final double most = Math.max(1, carries);
            final boolean clear = new Ground(mob).look(x, z, most, Line.Steep.NEVER).far() >= most - 0.01;
            final double step = clear ? carries : 0;
            mob.setDeltaMovement(x * step, mob.getDeltaMovement().y, z * step);
        }

        @Override
        void pause(final boolean on) {
            waits = on;
        }

        @Override
        void stop() {
            life.played(this);
        }

        @Override
        Ended tick() {
            if (waits) return null;
            // another clip took its place while it waited: it is over
            if (life.age - began >= ends || !life.plays(this)) return Ended.DONE;
            carry();
            return null;
        }
    }

    /**
     * {@code hit}: between two marks of the clip its state plays, strikes once whom its reach passes over. The way since its last
     * tick is looked at in short steps, or a fast one would run past whom it should strike.
     */
    private static final class Hit extends Running {
        private static final double STEP = 0.5;
        private Vec3 was;
        private boolean over;
        private boolean waits;

        Hit(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
            was = life.mob.position();
        }

        @Override
        void pause(final boolean on) {
            waits = on;
            was = life.mob.position(); // what it went meanwhile is no reach
        }

        @Override
        Ended tick() {
            final Vec3 from = was;
            was = life.mob.position();
            final Tree.Clip clip = life.clip();
            if (over || waits || clip == null) return null;
            final Integer at = clip.marks().get(String.valueOf(settings.get("at")));
            if (at == null) return null; // another clip took its place
            final int now = life.clipAge();
            final int until = settings.get("until") == null ? at : clip.marks().getOrDefault(String.valueOf(settings.get("until")), at);
            if (now < at || now > until) return null;
            final LivingEntity who = life.whom(settings.get("who"));
            if (who == null) return null;
            final int steps = Math.max(1, Mth.ceil(from.distanceTo(was) / STEP));
            for (int i = 0; i <= steps && !over; i++) if (reaches(from.lerp(was, (double) i / steps), who)) strike(who);
            return null;
        }

        /** Whether they are in reach of it standing there: near enough, on its level, not behind its body if it says how wide, and nothing solid between. */
        private boolean reaches(final Vec3 at, final LivingEntity who) {
            final Mob mob = life.mob;
            final double x = who.getX() - at.x;
            final double z = who.getZ() - at.z;
            if (Math.hypot(x, z) > life.number(settings.get("within"), 0)) return false;
            final double high = mob.getBoundingBox().getYsize();
            if (who.getBoundingBox().minY > at.y + high || who.getBoundingBox().maxY < at.y) return false;
            if (settings.get("wide") != null) {
                final double yaw = Math.toRadians(mob.getYRot());
                final double ahead = -Math.sin(yaw) * x + Math.cos(yaw) * z;
                final double aside = Math.abs(Math.cos(yaw) * x + Math.sin(yaw) * z);
                if (ahead < -mob.getBbWidth() / 2 || aside > life.number(settings.get("wide"), 0)) return false;
            }
            final ClipContext line = new ClipContext(at.add(0, high / 2, 0), who.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob);
            return mob.level().clip(line).getType() == HitResult.Type.MISS;
        }

        /** Once, whether or not it hurts them: a shield or a creature that cannot be hurt takes the blow, and nothing follows. */
        private void strike(final LivingEntity who) {
            over = true;
            final Mob mob = life.mob;
            final Vec3 went = who.getDeltaMovement();
            final boolean told = who.hurtMarked;
            if (!who.hurt(mob.damageSources().mobAttack(mob), (float) life.number(settings.get("damage"), 0))) return;
            life.struckAt = life.age;
            final double push = life.number(settings.get("knockback"), 0);
            if (push > 0) {
                final double yaw = Math.toRadians(mob.getYRot());
                who.knockback(push, Math.sin(yaw), -Math.cos(yaw)); // it pushes away from where this points
                who.hurtMarked = true; // or a player is not told of it
            } else if (settings.get("knockback") != null) { // a written 0: not even the push that the game gives with every blow
                who.setDeltaMovement(went);
                who.hurtMarked = told;
            }
            if (settings.get("then") == null || !who.isAlive()) return;
            final RuleContext ctx = RuleContext.of(mob.level()).entity(who).position(who.blockPosition()).build();
            HeddleApi.rules().outcome(JsonParser.parseString(Json.write(settings.get("then")))).getOrThrow().apply(ctx, Outputs.none());
        }
    }

    /** {@code reach_for}: at its mark, whether they are before it, near enough, on its level, and nothing solid between. */
    private static final class ReachFor extends Running {
        /** Degrees to either side of its heading that count as before it. */
        private static final double BEFORE = 60;

        ReachFor(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
        }

        @Override
        Ended tick() {
            final Tree.Clip clip = life.clip();
            final Integer at = clip == null ? null : clip.marks().get(String.valueOf(settings.get("at")));
            if (at == null || life.clipAge() < at) return null;
            final Mob mob = life.mob;
            final LivingEntity who = life.whom(settings.get("who"));
            if (who == null) return Ended.failed("there is nobody");
            if (flat(mob, who.position()) > life.number(settings.get("within"), 0) || Senses.off(mob, who.position()) > BEFORE) return Ended.failed("they are out of its reach");
            if (who.getBoundingBox().minY > mob.getY() + mob.getBbHeight() || who.getBoundingBox().maxY < mob.getY()) return Ended.failed("they are above or below it");
            final ClipContext line = new ClipContext(mob.getBoundingBox().getCenter(), who.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob);
            return mob.level().clip(line).getType() == HitResult.Type.MISS ? Ended.DONE : Ended.failed("something is between");
        }
    }

    /** {@code throw}: at its mark, once, whom it holds flies toward a place, or the way it faces. */
    private static final class Throw extends Running {
        private boolean over;

        Throw(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
        }

        @Override
        Ended tick() {
            final Tree.Clip clip = life.clip();
            final Integer at = clip == null ? null : clip.marks().get(String.valueOf(settings.get("at")));
            if (over || at == null || life.clipAge() < at) return null;
            over = true;
            life.grip.fling(life.where(settings.get("toward")), life.number(settings.get("speed"), 0), (float) life.number(settings.get("wall_damage"), 0));
            life.unseen();
            return null;
        }
    }

    /** {@code hold_turn}: begins the attack its group gave it the turn for, and gives the turn up as its state ends, however it ends. */
    private static final class HoldTurn extends Running {
        @Nullable private final Runnable over;

        HoldTurn(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
            over = life.member == null ? () -> { } : life.member.begin(String.valueOf(settings.get("attack")));
        }

        @Override
        Ended tick() {
            return over == null ? Ended.failed("it is not its turn") : null;
        }

        @Override
        void stop() {
            if (over != null) over.run();
        }
    }

    /** {@code face}: turns on the spot, as fast as its size allows. */
    private static final class Face extends Running {
        private boolean waits;

        Face(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
        }

        @Override
        void pause(final boolean on) {
            waits = on;
        }

        @Override
        Ended tick() {
            final Vec3 to = waits ? null : life.where(settings.get("to"));
            if (to == null) return null;
            if (life.steered >= life.age - 1) return null;
            final Mob mob = life.mob;
            final float want = (float) (Math.toDegrees(Mth.atan2(to.z - mob.getZ(), to.x - mob.getX())) - 90);
            final float turned = Mth.approachDegrees(mob.getYRot(), want, turn(mob));
            mob.setYRot(turned);
            mob.setYBodyRot(turned);
            mob.setYHeadRot(turned);
            life.heading = turned;
            mob.getLookControl().setLookAt(to.x, to.y + 1.5, to.z);
            return null;
        }
    }

    /** The most degrees a body of its width turns in a tick: 4 at two blocks wide, 13 at a zombie's. A placeholder. */
    static float turn(final Mob mob) {
        return Mth.clamp(8f / mob.getBbWidth(), 3f, 30f);
    }
}
