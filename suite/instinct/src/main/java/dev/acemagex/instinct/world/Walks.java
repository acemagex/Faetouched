package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Journey;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Ways;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

/**
 * {@code go_to} for a creature whose body file has a {@code way}: by Instinct's own way-finding ({@link Journey}), which walks, wades,
 * swims and drops. It moves the body itself, at the pace the state holds; what pushes the creature still does. Where its way has a leap or
 * a climb in it, it asks for that one ({@link Crossings}), and goes on by the same way once the tree has had it done.
 */
final class Walks extends Tasks.Running {
    /** How many blocks ahead a corner is told of, where the body file does not say how far ahead it knows of a steep slope. */
    private static final double AHEAD = 12;
    /** Motion upward from which on it was flung, and motion aside that says so of one in the air. */
    private static final double RISES = 0.05;
    private static final double PUSHED = 0.1;
    /** The ways its {@code walk} stands for: what it needs nobody else for. */
    private static final Set<String> AFOOT = Set.of("walk", "wade", "swim", "under", "drop", "jump");
    /** Blocks of its way before a move from which on that is looked for. */
    private static final double FROM = 16;
    /** Ticks between two looks for a move, how many may be in vain from where that begins, and how many times one may be broken off, before it looks for a way without. */
    private static final int LOOKS = 5;
    private static final int TRIES = 5;
    private static final int BREAKS = 2;
    /** Ticks a move takes where the body file does not say. */
    private static final double TAKES = 40;
    /** For so many ticks it takes the bottom that it found under one in water for true over the same blocks. */
    private static final int HOLDS = 20;

    /** So many ticks after it jumped, or rose in water by itself, it may still go up as fast as that without a push. */
    private static final int LIFTS = 8;
    /** Blocks a tick that one gains which swims up, as the game has it. */
    private static final double SWIMS = 0.04;
    /** Blocks a tick of a push that one which swims makes up for: the game's water pushes by 0.014, and it does not drift off its way. */
    private static final double AGAINST = 0.02;
    /** How fast the game itself has one go up that swims up against a bank. */
    private static final double BANK = 0.3;

    private String going = "looking";
    /** The last pace it held that is one to go at: standing, it looks for no way at another. Null for as fast as it can. */
    @Nullable private String pace;
    private boolean waits;
    /** Its way, for the body it has now; and what that was made of. */
    @Nullable private Journey journey;
    /** The one before it: what came to nothing then is not tried again at once. */
    @Nullable private Journey before;
    @Nullable private Body body;
    @Nullable private Tree.Body file;
    private double wide;
    private double high;
    /** Its height upright: how deep it wades goes by that, also while it stoops. */
    private double tall;
    private double step;
    private double jump;
    private double share;
    /** How fast it went up when it last did so by itself, and when that was. */
    private double lift;
    private int lifted = -LIFTS;
    /** What it was told to go in the last tick: the rest of its motion is what pushed it. */
    private Vec3 given = Vec3.ZERO;
    /** Something threw it into the air: until it lands it does not steer. */
    private boolean flung;
    /** Where it was when it ran out of air under a roof: until it has all of it again it goes for that, and nowhere else. Null for one that has enough. */
    @Nullable private Vec3 choked;
    /** Whether somebody plays its kind's moves. */
    private boolean plays;
    /** The ways it may go now, and what its state said of them. */
    @Nullable private Set<String> allowed;
    @Nullable private Object said;
    /** The move it last looked for, when, and how many looks were in vain; what it was offered, and how many in a row were broken off. */
    @Nullable private Leg move;
    private int looked;
    private int vain;
    @Nullable private Crossings.Offer offer;
    private int broken;
    /** The bottom it last saw under it, without end where there was none; over which blocks, from corner to corner, and when. */
    private double bottom;
    private long bottomFrom;
    private long bottomTo;
    private int bottomAt = -HOLDS;
    /** Where the bottom lies under whoever it goes to, or for one that swims the surface over them; in the water of which block they were, and when it looked. */
    private double under;
    private long underOf;
    private int underAt = -HOLDS;

    Walks(final Life life, final Tree.TaskSpec spec) {
        super(life, spec);
    }

    @Override
    @Nullable
    String going() {
        return waits ? null : going;
    }

    @Override
    @Nullable
    String ahead() {
        if (waits || journey == null || journey.now() != Journey.Now.UNDER_WAY) return null;
        final double[] steep = life.grown.tree().body.steep;
        return journey.ahead(steep == null ? AHEAD : steep[3]).name().toLowerCase(Locale.ROOT);
    }

    @Override
    void pause(final boolean on) {
        waits = on;
        if (offer == null || !offer.begun || journey == null) {
            stop(); // it may stand elsewhere when it goes on
            going = "looking";
            return;
        }
        given = Vec3.ZERO;
        if (on) return; // it waits for the move of its own way
        final Crossings.Offer was = offer;
        final Vec3 at = life.mob.position();
        final boolean over = was.done && journey.across(at.x, at.y, at.z);
        offer = null;
        move = null;
        if (over) {
            broken = 0;
            journey.crossed();
            given = life.mob.getDeltaMovement().multiply(1, 0, 1); // the move's last step: nobody pushed it
            return;
        }
        if (++broken < BREAKS) {
            stop();
            going = "looking";
        } else refuses();
    }

    /** Nothing comes of the move it has before it: it looks for a way without. */
    private void refuses() {
        broken = 0;
        move = null;
        final Vec3 to = life.where(settings.get("to"));
        if (to == null) stop();
        else journey.refuses(life.mob.getX(), life.mob.getZ(), goal(to));
        going = "looking";
    }

    @Override
    void stop() {
        ends();
        journey = null;
        choked = null;
        given = Vec3.ZERO;
        flung = false;
        offer = null;
        move = null;
        life.thinks = -999; // nor does whoever goes somewhere next go on with this one's look
    }

    private void ends() {
        if (journey == null) return;
        journey.stop();
        before = journey;
    }

    @Override
    @Nullable
    Tasks.Ended tick() {
        if (waits) return null;
        final Mob mob = life.mob;
        if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
        final Vec3 to = life.where(settings.get("to"));
        if (to == null && !life.afloat.chokes(Double.MAX_VALUE) && !life.afloat.comesUp() || mob.isPassenger()) {
            stop();
            going = "idle";
            return null;
        }
        if (life.afloat.comesUp()) { // first it breathes
            stop();
            going = "looking";
            return null;
        }
        final boolean chokes = life.afloat.chokes(choked != null || journey == null ? Double.MAX_VALUE : journey.surfaces());
        if (chokes != (choked != null)) {
            stop();
            choked = chokes ? mob.position() : null;
        }
        final Vec3 push = push();
        given = Vec3.ZERO;
        final boolean stands = mob.onGround() || mob.isInLiquid();
        final boolean rises = push.y > (life.age - lifted <= LIFTS ? lift : RISES) && !mob.isInLiquid();
        flung = rises || (flung || push.horizontalDistance() > PUSHED) && !stands;
        if (flung) return null;
        fits();
        final double able = choked != null ? body.paces.get(body.paces.size() - 1).speed() : body.swim != null && dives() && life.afloat.fills() ? 0 : able(); // for air it goes as fast as it can, though its state has it stand
        final Object held = life.held("pace");
        if (held == null) pace = null;
        else if (life.grown.tree().body.paces.getOrDefault(String.valueOf(held), 0.0) > 0) pace = String.valueOf(held);
        final boolean swims = body.swim != null;
        journey.tick(mob.getX(), !swims && mob.isInWater() && !mob.onGround() ? bottom() : mob.getY(), mob.getZ(), mob.getYRot(), able, stands, choked != null ? Journey.Goal.air(choked.x, choked.y, choked.z, mob.getAirSupply()) : goal(to));
        going = choked != null ? "looking" : journey.now().name().toLowerCase(Locale.ROOT);
        if (journey.now() != Journey.Now.UNDER_WAY || able <= 0) return null;
        life.steered = life.age;
        life.heading = (float) journey.yaw();
        if (!stands) life.thinks = life.thinks == life.age - 1 ? life.age : life.thinks; // no move begins in the air: its look waits
        else if (asks()) return null;
        final double way = Math.toRadians(journey.course());
        given = new Vec3(-Math.sin(way) * journey.pace(), 0, Math.cos(way) * journey.pace());
        // what is set before a creature moves is how far it goes in the tick: drag comes after
        mob.setDeltaMovement(given.x + push.x, swims ? life.afloat.swims(journey.rise(), journey.lifts(), dives(), push.y) : push.y, given.z + push.z);
        if (journey.lifts()) { // out of the water it goes up by itself: nobody flung it
            lift = BANK;
            lifted = life.age;
        } else if (journey.jumps()) rises();
        return null;
    }

    /** Up a ledge: off the ground as every creature of the game jumps, and in water as one of them swims up. */
    private void rises() {
        final Mob mob = life.mob;
        if (mob.onGround()) mob.jumpFromGround();
        else if (mob.isInWater()) mob.setDeltaMovement(mob.getDeltaMovement().add(0, SWIMS, 0));
        else return;
        lift = Math.max(mob.getDeltaMovement().y, mob.getAttributeValue(Attributes.JUMP_STRENGTH));
        lifted = life.age;
    }

    /** Whether its way has it under water, or took it there: then it stays as deep as it is while that does not have it go. */
    boolean under() {
        return !waits && journey != null && journey.now() != Journey.Now.NO_WAY && (journey.now() != Journey.Now.UNDER_WAY || journey.at() < 0 || dives());
    }

    /** Whether the stretch of its way that it is on leads under water. */
    private boolean dives() {
        final int at = journey == null ? 0 : Math.max(0, journey.at());
        return journey != null && at < journey.legs().size() && journey.legs().get(at).way().name.equals("under");
    }

    private Journey.Goal goal(final Vec3 to) {
        return new Journey.Goal(to.x, body == null ? to.y : body.dives > 0 ? under(to) : body.swim != null && body.swim.under() == 0 ? over(to) : to.y, to.z, life.number(settings.get("within"), 2), pace, life.keepsTo(), ways(), life.afloat.left(), false);
    }

    /** The ways it may go now, or null for one whose body has no moves: all it has then. */
    @Nullable
    private Set<String> ways() {
        final Set<String> moves = life.grown.tree().body.moves.keySet();
        if (!plays || moves.isEmpty()) return null;
        final Object now = life.held("ways");
        if (allowed != null && now == said) return allowed;
        said = now;
        allowed = new HashSet<>(AFOOT);
        if (now instanceof List<?> held) for (final String m : moves) if (held.contains(m)) allowed.add(m);
        return allowed;
    }

    /**
     * Has the next move of its way looked for by who plays it: as it comes to that, so that it may go into it without a stop, and
     * where that begins. What is offered the tree takes or leaves in this very tick. Gives whether it is to stand meanwhile.
     */
    private boolean asks() {
        final Leg next = journey.toMove() > FROM && !journey.ready() ? null : journey.move();
        if (next == null) {
            move = null;
            return false;
        }
        if (move == null || !same(move, next)) {
            life.thinks = -999; // what was looked for until now was another
            looked = life.age - LOOKS;
            vain = 0;
        }
        final boolean goesOn = life.thinks == life.age - 1;
        move = next;
        if (!goesOn && life.age - looked < LOOKS) return false;
        offer = life.offer = Crossings.look(life, new Vec3(next.x1(), next.y1(), next.z1()), journey.toMove(), next.way().name);
        if (life.thinks == life.age) {
            if (life.stands) journey.held();
            return life.stands;
        }
        looked = life.age;
        // one that is offered and not taken is in vain too; one that is refused will hardly be offered at the next look, and counts for two
        if (journey.ready() && (vain += offer == null ? 2 : 1) > TRIES) {
            offer = life.offer = null;
            refuses();
            return true;
        }
        return false;
    }

    /** The bottom under one that sinks: it goes as if it stood there already, and so comes out sooner than it would sink. */
    private double bottom() {
        final Mob mob = life.mob;
        final AABB is = mob.getBoundingBox();
        final long from = BlockPos.containing(is.minX, 0, is.minZ).asLong();
        final long to = BlockPos.containing(is.maxX, 0, is.maxZ).asLong();
        if (from != bottomFrom || to != bottomTo || life.age - bottomAt >= HOLDS || mob.getY() < bottom) {
            bottomFrom = from;
            bottomTo = to;
            bottomAt = life.age;
            bottom = Double.NEGATIVE_INFINITY;
            for (int down = 0; down < Body.DEEP && bottom == Double.NEGATIVE_INFINITY; down++) {
                final AABB box = is.move(0, -down, 0);
                final double falls = Shapes.collide(Direction.Axis.Y, box, mob.level().getBlockCollisions(mob, box.expandTowards(0, -1, 0)), -1);
                if (falls > -1) bottom = box.minY + falls;
            }
        }
        return bottom == Double.NEGATIVE_INFINITY ? mob.getY() : bottom;
    }

    /** One that goes along the bottom comes to whoever swims by standing under them: where the bottom lies there. No way leads to where they are, and it would look all over its land for one. */
    private double under(final Vec3 to) {
        final BlockPos in = BlockPos.containing(to);
        if (in.asLong() != underOf || life.age - underAt >= HOLDS) {
            underOf = in.asLong();
            underAt = life.age;
            under = Double.POSITIVE_INFINITY;
            final BlockPos.MutableBlockPos at = in.mutable();
            for (int down = 0; down < Body.DEEP; down++) {
                final BlockState is = life.mob.level().getBlockState(at);
                if (!is.getFluidState().is(FluidTags.WATER) || !is.getCollisionShape(life.mob.level(), at).isEmpty()) break;
                under = at.getY();
                at.move(Direction.DOWN);
            }
        }
        return Math.min(to.y, under);
    }

    /** One that never goes under comes to whoever does by swimming over them: where it floats there. */
    private double over(final Vec3 to) {
        final BlockPos in = BlockPos.containing(to);
        if (in.asLong() != underOf || life.age - underAt >= HOLDS) {
            underOf = in.asLong();
            underAt = life.age;
            under = Double.NEGATIVE_INFINITY;
            final BlockPos.MutableBlockPos at = in.mutable();
            for (int up = 0; up < Body.DEEP; up++) {
                final FluidState is = life.mob.level().getFluidState(at);
                if (!is.is(FluidTags.WATER) || Cubes.falls(is)) break;
                under = at.getY() + 1 - Math.min(body.swim.draft(), high);
                at.move(Direction.UP);
            }
        }
        return Math.max(to.y, under);
    }

    /** Whether two legs are the same move: where one begins may have been settled meanwhile. */
    private static boolean same(final Leg a, final Leg b) {
        return a.way().name.equals(b.way().name) && a.x1() == b.x1() && a.y1() == b.y1() && a.z1() == b.z1();
    }

    /** Its motion without what is left of its own steps; for one that swims without what it makes up for. */
    private Vec3 push() {
        final Vec3 is = life.mob.getDeltaMovement();
        final double far = given.horizontalDistance();
        final double own = far < 1e-6 ? 0 : Mth.clamp((is.x * given.x + is.z * given.z) / far, 0, far) / far;
        final Vec3 push = new Vec3(is.x - given.x * own, is.y, is.z - given.z * own);
        if (life.grown.tree().body.swim == null || !life.mob.isInWater()) return push;
        final double left = push.horizontalDistance();
        final double keeps = left <= AGAINST ? 0 : 1 - AGAINST / left;
        return new Vec3(push.x * keeps, push.y, push.z * keeps);
    }

    /** The most it can go in a tick, as the game reckons its speed: a potion slows it, and so does soul sand. 0 where it is to stand, though another's share of its speed may leave it a hair. */
    private double able() {
        final Mob mob = life.mob;
        final double speed = mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
        final BlockState in = mob.level().getBlockState(mob.blockPosition());
        float ground = in.getBlock().getSpeedFactor();
        if (ground == 1 && !in.is(Blocks.WATER) && !in.is(Blocks.BUBBLE_COLUMN)) ground = mob.level().getBlockState(mob.getBlockPosBelowThatAffectsMyMovement()).getBlock().getSpeedFactor();
        ground = Mth.lerp((float) mob.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY), ground, 1);
        final double able = Aspects.blocks(speed) * (1 - Aspects.KEEPS) / (1 - Aspects.KEEPS * ground);
        return able < 1e-6 ? 0 : able;
    }

    /** Its body as it is now: the box that is laid about it, what it steps up, and the numbers of its file. With another its way is another too. */
    private void fits() {
        final Mob mob = life.mob;
        final AABB box = mob.getBoundingBox();
        final double w = Math.round(box.getXsize() * 1000) / 1000.0;
        final double h = Math.round(box.getYsize() * 1000) / 1000.0;
        final double s = strides(mob);
        final double j = jumps(mob);
        final boolean p = Crossings.known(life);
        final Tree.Body says = life.grown.tree().body;
        final boolean same = journey != null && alike(file, says) && w == wide && s == step && j == jump && share == Settings.precision() && p == plays;
        tall = same ? Math.max(tall, h) : h;
        if (same && h == high && file == says) return;
        if (same) { // it only stoops, or gets up, or a pace was turned: its way is the same while there is room over that
            file = says;
            high = h;
            body = body(mob, life.grown, w, h, s, j, tall, share, p);
            journey.wears(body);
            return;
        }
        ends();
        allowed = null;
        if (file != says) pace = null; // which may have no pace of that name
        file = says;
        wide = w;
        high = h;
        step = s;
        jump = j;
        share = Settings.precision();
        plays = p;
        body = body(mob, life.grown, w, h, s, j, tall, share, p);
        journey = new Journey(body, (ask, x, y, z) -> {
            life.looks++;
            final Notes notes = life.notes;
            final Body now = body;
            final Finder.Seek look = life.finder.seek(life.level(), now, ask, x, y, z, 1, life::far, Notes.trace(notes, ask, now));
            if (notes != null) notes.begins(look, life.looks, now, ask.area());
            return look;
        });
        if (before != null) journey.remembers(before);
        before = null;
    }

    /** Whether it goes the same ways by another file: only how fast its paces are may differ. */
    private static boolean alike(@Nullable final Tree.Body a, final Tree.Body b) {
        return a == b || a != null && Objects.equals(a.way, b.way) && Objects.equals(a.swim, b.swim) && a.moves.equals(b.moves) && Arrays.equals(a.steep, b.steep) && goes(a).equals(goes(b));
    }

    /** The paces at which it goes at all. */
    private static List<String> goes(final Tree.Body of) {
        return of.paces.entrySet().stream().filter(e -> e.getValue() > 0).map(Map.Entry::getKey).toList();
    }

    /** Its way there, for whoever looks on; null while it goes nowhere. */
    @Nullable
    Journey journey() {
        return journey;
    }

    /** Its body as it goes by it now; null before it first went. */
    @Nullable
    Body body() {
        return body;
    }

    /** In whole sixteenths, and never more than it can. */
    private static double strides(final Mob mob) {
        return Math.floor(mob.maxUpStep() * 16 + 1e-3) / 16;
    }

    private static double jumps(final Mob mob) {
        return Ways.jumps(mob.getAttributeValue(Attributes.JUMP_STRENGTH), mob.getAttributeValue(Attributes.GRAVITY));
    }

    /** The body of one that need not be in the world, as low as it goes: so it hunts, and comes to most places. */
    static Body body(final Mob mob, final Trees.Grown grown) {
        double w = mob.getBbWidth();
        double least = mob.getBbHeight();
        double most = least;
        for (final Object box : grown.tree().body.boxes.values()) {
            w = Math.max(w, (Double) ((List<?>) box).get(0));
            least = Math.min(least, (Double) ((List<?>) box).get(1));
            most = Math.max(most, (Double) ((List<?>) box).get(1));
        }
        return body(mob, grown, w, least, strides(mob), jumps(mob), most, 1, Crossings.known(grown.creature()));
    }

    /** The body of a creature in such a box, as its file says and the server leaves it. Moves it has only where somebody plays them. */
    private static Body body(final Mob mob, final Trees.Grown grown, final double w, final double h, final double s, final double jump, final double tall, final double share, final boolean plays) {
        final Tree.Body file = grown.tree().body;
        final Map<String, Double> way = file.way == null ? Map.of() : file.way; // one that the game leads has none, and its land is judged all the same
        final Body.Maker m = Body.walker(mob.getType().toShortString(), w).step(s).steep(Life.steep(grown), Double.MAX_VALUE);
        for (final Map.Entry<String, Double> p : file.paces.entrySet()) if (p.getValue() > 0) m.pace(p.getKey(), p.getValue(), h);
        if (way.containsKey("turn")) m.turn(way.get("turn"));
        if (way.containsKey("length")) m.length(way.get("length"));
        if (way.containsKey("drop")) m.drop(way.get("drop"));
        final double hops = Math.min(jump, way.getOrDefault("jump", s < 1 ? jump : 0)); // who strides up a block does not hop of itself
        m.jump(hops);
        m.swim(Afloat.of(mob, file, Math.max(s, hops)));
        m.wade(way.getOrDefault("wade", tall * Body.WADES));
        m.dives(way.getOrDefault("dives", 0.0));
        if (way.containsKey("precision")) m.precision(way.get("precision"));
        if (way.containsKey("search")) m.search(way.get("search").intValue());
        if (way.containsKey("eager")) m.eager(way.get("eager"));
        if (plays) for (final Map.Entry<String, Map<String, Double>> e : file.moves.entrySet()) {
            final Map<String, Double> n = e.getValue();
            final double ticks = n.getOrDefault("ticks", TAKES);
            if (e.getKey().equals("climb")) {
                m.way(new Ways.Climb(n.get("up"), ticks, n.getOrDefault("high", 0.0), (int) Math.ceil(n.getOrDefault("level", 0.0)), n.getOrDefault("whole", 1.0)));
                continue;
            }
            final double run = n.getOrDefault("run", 0.0);
            final double each = n.getOrDefault("ticks_a_block", 0.0);
            m.way(new Ways.Leap(n.getOrDefault("near", 1.0), n.get("far"), n.getOrDefault("up", 0.0), n.getOrDefault("down", 0.0), run, run, n.getOrDefault("high", h), n.getOrDefault("carried", 0.0), n.getOrDefault("level", 0.0), (far, up) -> ticks + each * far));
        }
        return m.share(share).done();
    }
}
