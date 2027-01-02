package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.tool.Stories;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Line;
import dev.acemagex.instinct.way.Share;
import dev.acemagex.instinct.way.Surface;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * One creature's mind at work in a level: each tick it notes how its body fares, lets the running tasks act, has the mind
 * think, and keeps true in the world what the state holds. Made as the creature joins a level, gone as it leaves; what lasts
 * is in {@link Kept}.
 */
public final class Life {
    private static final Logger LOG = LogUtils.getLogger();
    /** Blocks to the nearest player beyond which it thinks only every {@link #SELDOM} ticks. Placeholders. */
    static final double FAR = 64;
    static final int SELDOM = 10;
    /** So many faults within so many ticks, and it stands still. */
    private static final int FAULTS = 3;
    private static final int FAULTS_WITHIN = 1200;
    /** Blocks in one tick beyond which it did not go there: something put it elsewhere. */
    private static final double STEP = 4;

    public final Mob mob;
    final Kept kept;
    Trees.Grown grown;
    Mind mind;
    final Senses senses;
    /** Whom it holds in its hand, and whom it threw. */
    final Grip grip = new Grip(this);
    /** Its place among those it hunts with; null for one whose kind no group names. */
    @Nullable Packs.Member member;
    /** While it comes up out of the ground: until it is out it does not think. */
    @Nullable Rising rising;
    private final Map<Mind.Task, Tasks.Running> running = new LinkedHashMap<>();
    private Map<String, Object> held = Map.of();
    private final Share ways;
    final Finder finder;
    /** Its weight, if it flies. */
    final Aloft aloft = new Aloft(this);
    final Afloat afloat = new Afloat(this);

    int age;
    /** Where its way-finding notes what it does; null while nobody looks at that ({@link Shows}). */
    @Nullable Notes notes;
    /** How often it has thought, for a test to count. */
    int thoughts;
    /** How often it looked for a way, for a test to count. */
    int looks;
    /** And for a place for one it calls in. */
    int probes;
    private int thought;
    private int looked = -SELDOM;
    private boolean far;

    // how its body fares
    int airborne;
    double fell;
    double speed;
    /** The way it went in the last tick. */
    Vec3 moved = Vec3.ZERO;
    private double top;
    private Vec3 last;
    private int hurtAt = -999;
    /** When a state of its own last held that it hunts somebody. */
    private int huntedAt = -999;
    /** When a blow of its own last hurt someone. */
    int struckAt = -999;
    /** Blocks it went over the ground in the last tick. */
    double overGround;
    /** When its state last gave it another pace. */
    int pacedAt;
    @Nullable Object paced;
    /** What it may cross in this very tick, or null. */
    @Nullable Crossings.Offer offer;
    /** Where the last crossing it was offered lands, for one who looks on. */
    @Nullable Vec3 lands;
    /** Whether the last look for a crossing asked it to stand. */
    boolean halts;
    /** When a look for a crossing last said that it is not done, and when that one began; and whether it is to stand meanwhile. */
    int thinks = -999;
    int thinksFrom;
    boolean stands;
    /** When a journey last came to nothing, and when it was last given a place to run off to. */
    private int noWayAt = -999;
    private int sentAt;
    /** How its last crossing ended. */
    String landed = "feet";
    @Nullable Crossings.Cross crossing;
    /** How often it looked for a crossing, for a test to count. */
    int asked;
    /** When a player was last in its area. */
    private int visited;
    /** The way of the game's that was last looked at, and the last point of it by which it leads out of its area; else -1. */
    @Nullable private Path seen;
    private boolean ends;
    private int leaves;
    /** The bare land about its home, for one with an area. */
    @Nullable Surface land;
    /** The land it guards, for a guardian: its area is that then, and not what its file says now. */
    @Nullable private Guarded guards;
    /** When it was last seen to stand well. */
    private int stoodAt;
    /** Whether it was led out of its area, or came up outside, and has not been inside since: it strolls home, and no floor puts it back while somebody is near enough to see it. */
    private boolean led;
    /** Where a task turned it in this tick, which nothing else may turn it from: its move control turns it along a way it does not go. */
    @Nullable Float heading;
    /** When a way last said where it faces, which it must to go: nothing else turns it meanwhile. */
    int steered = -100;

    private final Deque<Integer> faults = new ArrayDeque<>();
    /** Why it stands still, or null. */
    @Nullable String still;
    @Nullable private GameLog log;
    private final List<String> said = new ArrayList<>();

    // how it looks
    private final Supplier<AttachmentType<Look>> shows;
    private String clip = "";
    private int clipAt;
    private long clipTime;
    private int clips;
    /** Whose clip it plays: a task's, or its rise's. */
    @Nullable private Object plays;
    private float[] box = {0, 0};
    private int glow;
    private boolean shown;

    Life(final Mob mob, final Kept kept, final Trees.Grown grown, final Supplier<AttachmentType<Look>> shows, final Share ways, final Finder finder) {
        this.shows = shows;
        this.ways = ways;
        this.finder = finder;
        this.mob = mob;
        this.kept = kept;
        this.grown = grown;
        this.senses = new Senses(this);
        final String here = mob.level().dimension().location().toString();
        if (kept.world != null && !kept.world.equals(here)) elsewhere();
        else if (kept.carried && kept.guardian == null) settles();
        kept.carried = false;
        kept.world = here;
        if (kept.home == null) kept.home = mob.position();
        guards(Guardians.of(level()).by(mob.getUUID()));
        this.last = mob.position();
        this.top = last.y;
        begin(kept.mind != null ? kept.mind : new Mind.Saved(null, Map.of(), Map.of(), Map.of(), mob.getRandom().nextInt(), 0));
    }

    /** It came from another world, or was carried: a place there is none here. */
    private void elsewhere() {
        kept.home = null;
        kept.stood = null;
        kept.land = null;
        kept.rises = null;
        kept.loaded = false;
        final Mind.Saved was = kept.mind;
        if (was == null) return;
        final Map<String, Object> memory = new LinkedHashMap<>(was.memory());
        memory.replaceAll((k, v) -> grown.tree().names.get(k) != null && "place".equals(grown.tree().names.get(k).is()) ? null : v);
        kept.mind = new Mind.Saved(was.at(), memory, was.rests(), was.left(), was.seed(), was.draws());
    }

    /** It was let out here: this is its home now, and it begins anew, with all that it remembers but places. */
    private void settles() {
        elsewhere();
        final Mind.Saved was = kept.mind;
        if (was != null) kept.mind = new Mind.Saved(null, was.memory(), was.rests(), was.left(), was.seed(), was.draws());
    }

    /** A mind that begins where this was left. */
    private void begin(final Mind.Saved from) {
        mind = Mind.load(grown.tree(), from, new Hands(), said::add);
        mind.readFrom(senses);
        thought = age;
    }

    /** What the mind starts and stops. */
    private final class Hands implements Mind.Host {
        @Override
        public void start(final Mind.Task task) {
            running.put(task, Tasks.begin(Life.this, task.spec));
        }

        @Override
        public void stop(final Mind.Task task) {
            final Tasks.Running r = running.remove(task);
            if (r != null) r.stop();
        }

        @Override
        public void pause(final Mind.Task task) {
            final Tasks.Running r = running.get(task);
            if (r != null) r.pause(task.paused());
        }

        /** In the game a task says itself when it is done. */
        @Override
        public boolean timed() {
            return false;
        }
    }

    // ---- a tick ----

    void tick() {
        final long from = System.nanoTime();
        age++;
        try {
            feel();
            if (still == null && rising == null) live();
        } catch (final RuntimeException | LinkageError ex) {
            fault(ex);
        }
        show();
        Cost.add(System.nanoTime() - from);
    }

    private void feel() {
        keepsIn(); // a piston moves it between two of its ticks
        if (age % SELDOM == 0) keepsUp();
        final Vec3 now = mob.position();
        moved = now.subtract(last);
        speed = moved.length();
        overGround = Math.hypot(now.x - last.x, now.z - last.z);
        last = now;
        if (whom(held("hunts")) != null) huntedAt = age;
        final boolean swims = grown.tree().body.swim != null && mob.isInWater(); // that is no fall, however deep it dives
        if (mob.onGround() || mob.isPassenger() || swims) {
            if (airborne > 0) fell = swims ? 0 : Math.max(0, top - now.y);
            airborne = 0;
            top = now.y;
            if ((grown.tree().fresh || grown.tree().area != null || guards != null) && age % SELDOM == 0 && !kept.loaded && mob.onGround() && crossing == null && rising == null) {
                final Vec3 well = new Stands(this).on(now, 0.5);
                if (well != null) {
                    kept.stood = well;
                    stoodAt = age;
                    if (guards != null) Guardians.of(level()).stood(guards, well);
                }
            }
        } else {
            if (airborne++ == 0) fell = 0;
            top = Math.max(top, now.y);
        }
        if (guards == null && grown.tree().area == null) return;
        if (guards == null && !roofed() && land().unread() > 0) land.more(new Bare(level()));
        if (age % SELDOM == 0) {
            for (final ServerPlayer p : level().players()) {
                if (!Senses.fair(mob, p) || !inArea(p.position())) continue;
                visited = age;
                break;
            }
        }
    }

    /** It is given a place to run off to. */
    void sent() {
        sentAt = age;
    }

    /** Whether no way led to the last one: it needs another, though it may have stood a while since. No journey before the first counts. */
    boolean strayed() {
        return sentAt > 0 && noWayAt >= sentAt;
    }

    /** Ticks since it hunted somebody; more than any count for one that never did. */
    int sinceHunted() {
        return age - huntedAt;
    }

    /** Whether it may look for a way in this tick: only so many creatures may, and one told no asks again in the next. */
    boolean mayLook() {
        if (!ways.may(mob.getUUID())) return false;
        looks++;
        return true;
    }

    /** Ticks since a player was in its area; those are looked for every {@link #SELDOM}. */
    int empty() {
        return age - visited;
    }

    /** The area it keeps to, or null for one that has none. */
    @Nullable
    private Area area() {
        if (guards != null) return guards.whole;
        final Map<String, Double> numbers = grown.tree().area;
        return numbers == null ? null : Area.of(numbers, kept.home.x, kept.home.y, kept.home.z);
    }

    /** Under a roof, as in the Nether, there is no surface. */
    private boolean roofed() {
        return level().dimensionType().hasCeiling();
    }

    private Surface land() {
        if (guards != null && guards.land != null) return guards.land;
        final double radius = grown.tree().area.get("radius");
        if (land == null || land.radius != radius) {
            land = new Surface(kept.home.x, kept.home.z, radius, kept.land);
            kept.land = land.heights();
        }
        return land;
    }

    /** It is the guardian of that land from now on, or of none. */
    void guards(@Nullable final Guarded what) {
        guards = what;
        kept.guardian = what == null ? null : what.guardian;
        if (what == null) return;
        what.mob = mob;
        kept.home = what.home;
        land = what.land;
        kept.land = land == null ? null : land.heights();
    }

    /** Whether it has not stood well for so many ticks, of itself: whom it has in its hand or what it crosses comes first. */
    boolean astray(final int ticks) {
        return age - stoodAt > ticks && crossing == null && rising == null && grip.who() == null;
    }

    /** The land it would guard: its area, by its file, round its home. Null for one that has none. */
    @Nullable
    Guarded landToGuard() {
        final Map<String, Double> numbers = grown.tree().area;
        if (numbers == null) return null;
        return Guarded.of(mob.getUUID(), BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()), kept.home, numbers, roofed(), roofed() ? null : land().heights());
    }

    /** Whether a place is in the area it keeps to. Until the land there is read, the surface is where the game has it. */
    boolean inArea(final Vec3 at) {
        if (guards != null) return guards.holds(at);
        final Area area = area();
        return area == null || area.holds(at.x, at.y, at.z, () -> {
            final double low = roofed() ? Double.NaN : land().lowest(at.x, at.z);
            return roofed() || !Double.isNaN(low) ? low : level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        });
    }

    /** Whether it may be there, by the land that is read. One whose home lies beyond its own floor is held by its edge alone. */
    private boolean mayBe(final Area area, final Vec3 at) {
        if (guards != null) return guards.holds(at);
        if (!area.near(at.x, at.y, at.z)) return false;
        return roofed() || cut(area, at) || !cut(area, kept.home);
    }

    private boolean cut(final Area area, final Vec3 at) {
        return area.holds(at.x, at.y, at.z, () -> land().lowest(at.x, at.z));
    }

    /** The area whose edge holds it now, or null: not one who is called by command, or runs off once it was sent away. */
    @Nullable
    Area holdsIt() {
        return kept.leaves || kept.caller != null && someone(kept.caller.toString()) != null ? null : area();
    }

    /** The same for its own way-finding, cut off by the land that is read. One whose home lies beyond its own floor is held by its edge alone ({@link #mayBe}). */
    @Nullable
    Area keepsTo() {
        final Area area = holdsIt();
        if (area != null && guards != null) return guards.shape();
        return area == null || roofed() || !cut(area, kept.home) ? area : area.on(land());
    }

    /** Its home, if it stands outside its area and nobody has it there: that is where it strolls then. Else null. */
    @Nullable
    Vec3 homeward() {
        final Area area = kept.loaded ? null : holdsIt();
        return area == null || mayBe(area, mob.position()) ? null : kept.home;
    }

    /** Whether a way of the game's leads it out of its area to a goal. */
    boolean leadsOut(@Nullable final Path path, @Nullable final Vec3 goal) {
        final Area area = path == null || path.isDone() ? null : holdsIt();
        if (area == null || !mayBe(area, mob.position())) return false;
        // a way ends at a corner of its goal's block, which may lie outside though the goal does not
        final boolean inside = goal != null && mayBe(area, goal);
        if (path != seen || inside != ends) {
            seen = path;
            ends = inside;
            leaves = Area.leaves(path.getNodeCount() - (inside ? 1 : 0), i -> mayBe(area, path.getEntityPosAtNode(mob, i)));
        }
        return path.getNextNodeIndex() <= leaves;
    }

    /** The edge of its area holds it, whatever pushes or carries it out: a step over it is taken back. One in a crossing lands inside. */
    private void keepsIn() {
        final Area area = crossing != null || mob.isPassenger() ? null : holdsIt();
        if (area == null) return;
        final Vec3 now = mob.position();
        if (now.distanceTo(last) > STEP || !area.over(last.x, last.y, last.z, now.x, now.y, now.z)) return;
        mob.setPos(last.x, Math.max(last.y, now.y), last.z);
        mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
    }

    /** So does its floor: one that fell through it, and stands, is put back where it last stood well, or home if it never has. */
    private void keepsUp() {
        if (kept.loaded) return;
        final Area area = rising != null ? null : holdsIt();
        final boolean out = area == null || !mayBe(area, mob.position());
        led = out && (area == null || led && !far());
        if (!out || led || crossing != null || !mob.onGround() || !area.near(mob.getX(), mob.getY(), mob.getZ())) return;
        final Vec3 well = new Stands(this).on(kept.stood != null ? kept.stood : kept.home, 1);
        if (well == null) return;
        mob.getNavigation().stop();
        mob.teleportTo(well.x, well.y, well.z);
        mob.setDeltaMovement(Vec3.ZERO);
        last = well; // it did not go there
    }

    private void live() {
        offer = null;
        grip.tick();
        aloft.holds();
        afloat.breathes();
        final Map<String, String> failed = new LinkedHashMap<>();
        final List<String> done = new ArrayList<>();
        for (final Map.Entry<Mind.Task, Tasks.Running> e : List.copyOf(running.entrySet())) {
            if (e.getKey().ended() != null || e.getKey().paused()) continue;
            final Tasks.Ended end = e.getValue().tick();
            if (end == null) continue;
            if (end.done()) done.add(e.getKey().type());
            else failed.put(e.getKey().type(), end.why());
        }
        aloft.rests();
        afloat.rests();
        if ("no_way".equals(going())) noWayAt = age;
        final Map<String, String> lost = new LinkedHashMap<>();
        for (final Map.Entry<String, Object> h : held.entrySet()) {
            final Aspects.Aspect a = Aspects.of(h.getKey());
            a.tick(this, h.getValue());
            final String why = a.lost(this);
            if (why != null) lost.put(h.getKey(), why);
        }
        final int ticks = age - thought;
        if (failed.isEmpty() && done.isEmpty() && lost.isEmpty() && ticks < every()) return;
        thought = age;
        final Mind.Tells tells = new Mind.Tells(failed, done, lost, null);
        mind.tick(ticks, Map.of(), tells);
        write(tells);
        hold();
        thoughts++;
        Cost.thought();
    }

    /** How often it thinks: each tick, but seldom while nobody is near, it is in no move, no log needs every tick and nothing is offered. */
    int every() {
        if (log != null || offer != null || mind.at() == null) return 1; // an offer holds for this tick alone
        final Tree tree = grown.tree();
        for (final String s : mind.line()) if (tree.states.get(s).commits) return 1;
        for (final Mind.Task k : mind.tasks()) if (k.spec.ends) return 1;
        return far() ? SELDOM : 1;
    }

    /** Whether every player is far from it; that is looked at every {@link #SELDOM} ticks. */
    boolean far() {
        if (age - looked >= SELDOM) {
            looked = age;
            far = level().players().stream().noneMatch(p -> p.distanceToSqr(mob) < FAR * FAR);
        }
        return far;
    }

    private void hold() {
        final Map<String, Object> now = new LinkedHashMap<>(mind.holds());
        now.values().removeIf(Boolean.FALSE::equals); // an inner state said that it does not hold
        for (final String k : held.keySet()) if (!now.containsKey(k)) Aspects.of(k).drop(this);
        for (final Map.Entry<String, Object> e : now.entrySet()) if (!e.getValue().equals(held.get(e.getKey()))) Aspects.of(e.getKey()).hold(this, e.getValue());
        held = now;
    }

    /** Whether something holds now. */
    boolean holds(final String aspect) {
        final Object v = held.get(aspect);
        return v != null;
    }

    @Nullable
    Object held(final String aspect) {
        return held.get(aspect);
    }

    /** The crossing it is on; while it is, its box is laid by who moves it. */
    void crosses(@Nullable final Crossings.Cross on) {
        crossing = on;
        shown = false;
    }

    String stage() {
        return crossing == null ? "none" : crossing.stage();
    }

    // ---- what goes wrong ----

    /** One rule for every fault: it is told with the last changes, and the creature begins again; a third in a minute, and it stands. */
    private void fault(final Throwable ex) {
        faults.addLast(age);
        while (age - faults.peekFirst() > FAULTS_WITHIN) faults.removeFirst();
        LOG.error("Instinct: {} ({}) went wrong in {} at tick {}; its last changes:\n  {}", mob.getType(), mob.getStringUUID(), mind.at(), mind.t(), String.join("\n  ", mind.recent()), ex);
        unlog("it went wrong");
        if (faults.size() < FAULTS) {
            try {
                mind.settle("it went wrong: " + ex.getClass().getSimpleName());
                said.clear();
                hold();
                return;
            } catch (final RuntimeException | LinkageError again) {
                LOG.error("Instinct: {} ({}) could not begin again", mob.getType(), mob.getStringUUID(), again);
            }
        }
        stand("it went wrong " + faults.size() + " times in a minute, last: " + ex);
    }

    private void stand(final String why) {
        still = why;
        letGo();
        LOG.error("Instinct: {} ({}) stands still until its files are loaded again: {}", mob.getType(), mob.getStringUUID(), why);
    }

    /** Every task ends and nothing holds. What a task or an aspect does wrong as it ends stops none of the others. */
    private void letGo() {
        for (final Tasks.Running r : List.copyOf(running.values())) quietly(r::stop);
        running.clear();
        senses.stops();
        for (final String k : held.keySet()) quietly(() -> Aspects.of(k).drop(this));
        held = Map.of();
        aloft.drops();
        mob.getNavigation().stop();
    }

    private void quietly(final Runnable what) {
        try {
            what.run();
        } catch (final RuntimeException | LinkageError ex) {
            LOG.error("Instinct: {} ({}) could not let go of something", mob.getType(), mob.getStringUUID(), ex);
        }
    }

    /** It comes up out of the ground, and begins to think once it is out. */
    void rises(final Rising how) {
        rising = how;
        mob.getNavigation().stop();
        if (grown.tree().body.clips.containsKey(Rising.CLIP)) play(how, Rising.CLIP, 0);
        show();
    }

    /** Its body has moved: it rises a little further, is held in its area, or faces where its task turned it. */
    void moved() {
        if (rising != null && rising.tick()) {
            played(rising);
            rising = null;
            last = mob.position();
            top = last.y;
            airborne = 0;
            thought = age; // it has not stood there thinking meanwhile
        }
        keepsIn();
        if (heading == null) return;
        mob.setYRot(heading);
        mob.setYBodyRot(heading);
        mob.setYHeadRot(heading);
        heading = null;
    }

    // ---- its beginning and end ----

    /** Its files were loaded again and are not what they were. */
    void reload(final Trees.Grown next) {
        unlog("its files were loaded again");
        final boolean stood = still != null;
        still = null;
        faults.clear();
        try {
            if (stood) {
                final Mind.Saved from = save();
                grown = next;
                senses.forget();
                begin(from);
                return;
            }
            grown = next;
            senses.forget();
            mind.reload(next.tree(), "its files were loaded again");
            said.clear();
            // the same word may mean another pace or box now
            for (final String k : held.keySet()) Aspects.of(k).drop(this);
            held = Map.of();
            hold();
        } catch (final RuntimeException | LinkageError ex) {
            fault(ex);
        }
    }

    /** Somebody has it do something at its next tick. */
    void send(final String state, final String by) {
        mind.send(state);
        if (log != null) log.tuned(mind.t() + 1, List.of(Stories.sent(state, by)));
    }

    /** Only numbers of its files are others now, or what is switched off: it goes on as it is, and by the new ones from its next tick. */
    void tune(final Trees.Grown next, final List<String> turned) {
        if (still != null) { // perhaps by the very number that is another now
            reload(next);
            return;
        }
        final Tree.Body was = grown.tree().body;
        mind.tune(next.tree()); // before all else: it refuses a tree that is not the same but for its numbers
        grown = next;
        if (log != null) log.tuned(mind.t() + 1, turned);
        final Object glow = held.get("glow");
        if (glow != null) Aspects.of("glow").hold(this, glow);
        if (was == next.tree().body) return;
        final Object pace = held.get("pace");
        if (pace != null) Aspects.of("pace").hold(this, pace); // whom it grips it does not let go for a number
    }

    Mind.Saved save() {
        return mind.save();
    }

    /** It died, or its files are gone. */
    void end(final String why) {
        unlog(why);
        quietly(() -> mind.end(why));
        if (rising != null) {
            played(rising);
            rising.out(); // what it leaves behind is not to lie in the ground
            rising = null;
        }
        letGo();
        show();
    }

    // ---- how it looks ----

    /**
     * Plays a clip from a tick of it on, for everyone who sees it. One that plays already and is asked for from its start goes
     * on, whichever state asked for it first. Gives the age at which the clip is at its start.
     */
    int play(final Object who, final String name, final int from) {
        final Tree.Clip c = grown.tree().body.clips.get(name);
        if (from > 0 || !clip.equals(name) || age - clipAt >= c.ticks()) {
            clip = name;
            clipAt = age - from;
            clipTime = level().getGameTime() - from;
            clips++;
        }
        plays = who;
        shown = false;
        return clipAt;
    }

    boolean plays(final Object who) {
        return plays == who;
    }

    /** The clip that is played now, or null. */
    @Nullable
    Tree.Clip clip() {
        return plays == null ? null : grown.tree().body.clips.get(clip);
    }

    int clipAge() {
        return age - clipAt;
    }

    /** Its task is over. The clip ends with this tick, unless another task has taken it over by then. */
    void played(final Object who) {
        if (plays != who) return;
        plays = null;
        shown = false;
    }

    /** What everyone is told of it has changed. */
    void unseen() {
        shown = false;
    }

    void box(final float wide, final float high) {
        box = new float[] {wide, high};
        shown = false;
    }

    /** So bright it glows from now on, 0 to 15. */
    void glows(final int bright) {
        if (bright != glow) shown = false;
        glow = bright;
    }

    /** Tells those who see it how it looks now, if that is new. */
    void show() {
        if (shown) return;
        shown = true;
        if (plays == null) clip = "";
        final Look before = mob.hasData(shows) ? mob.getData(shows) : null;
        final float wide = crossing == null ? box[0] : 0;
        final float high = crossing == null ? box[1] : 0;
        final boolean grips = grip.who() != null;
        final Look now = clip.isEmpty() ? new Look("", 0, 0, wide, high, grips, glow) : new Look(clip, clipTime, clips, wide, high, grips, glow);
        if (before == null ? clip.isEmpty() && high == 0 && !grips && glow == 0 : now.same(before)) return;
        mob.setData(shows, now.after(before));
    }

    /** It leaves the level, and may be back: what lasts is kept, and its tasks let go. */
    void leave() {
        kept.mind = save();
        if (rising != null) {
            played(rising);
            kept.rising = rising;
        }
        kept.life = null;
        unlog("it left");
        letGo();
    }

    /**
     * It left without going: moved onto land that was not loaded, a creature leaves the level for the game, which says nothing
     * when that land loads and it goes on.
     */
    void back() {
        kept.life = this;
        kept.rising = null; // it still has that itself, and goes on with it
        guards(Guardians.of(level()).by(mob.getUUID())); // it may have been freed meanwhile
        last = mob.position();
        top = last.y;
        begin(kept.mind);
        said.clear();
    }

    void hurt() {
        hurtAt = age;
    }

    int sinceHurt() {
        return age - hurtAt;
    }

    // ---- its log ----

    /** Begins a log of its own in the game's logs folder, for {@code tools/instinct.js}. Its mind is put away and begun again, as over an unloading, so that the log plays again. */
    java.nio.file.Path log() throws java.io.IOException {
        unlog("another log begins");
        final Mind.Saved from = save();
        final GameLog next = new GameLog(this, from);
        letGo();
        begin(from);
        said.clear();
        log = next;
        if (!grown.tree().off.isEmpty()) log.tuned(mind.t() + 1, List.of(Stories.switched(grown.tree().off, "before")));
        return next.folder;
    }

    boolean unlog(final String why) {
        if (log == null) return false;
        log.end(mind.t(), why);
        log = null;
        return true;
    }

    private void write(final Mind.Tells tells) {
        if (log != null) log.tick(mind, tells, said);
        said.clear();
    }

    // ---- for its senses and tasks ----

    ServerLevel level() {
        return (ServerLevel) mob.level();
    }

    /** A number setting: a number, a name or a sum; {@code otherwise} when it was left out. */
    double number(@Nullable final Object setting, final double otherwise) {
        return setting == null ? otherwise : mind.number(setting);
    }

    /** Someone by the name the mind keeps them under, while they live in this level. */
    @Nullable
    LivingEntity someone(final String name) {
        final UUID id = Senses.uuid(name);
        return id != null && level().getEntity(id) instanceof LivingEntity e && e.isAlive() ? e : null;
    }

    /** Whom a setting names: a fact's or a memory's creature. */
    @Nullable
    LivingEntity whom(@Nullable final Object setting) {
        return setting != null && mind.get(String.valueOf(setting)) instanceof String s ? someone(s) : null;
    }

    /** Where what a setting names is: a creature or a place; null for nobody and nowhere. */
    @Nullable
    Vec3 where(@Nullable final Object setting) {
        if (setting == null || !(mind.get(String.valueOf(setting)) instanceof String s)) return null;
        if (!"place".equals(grown.tree().names.get(String.valueOf(setting)).is())) {
            final LivingEntity e = someone(s);
            return e == null ? null : e.position();
        }
        return at(s);
    }

    /** A place that {@link #place} wrote; null for any other text. */
    @Nullable
    static Vec3 at(final String place) {
        final String[] at = place.split(",");
        return at.length == 3 ? new Vec3(Double.parseDouble(at[0]), Double.parseDouble(at[1]), Double.parseDouble(at[2])) : null;
    }

    /** A place as the mind keeps it, and its log writes it. */
    static String place(final Vec3 at) {
        return Math.round(at.x * 100) / 100.0 + "," + Math.round(at.y * 100) / 100.0 + "," + Math.round(at.z * 100) / 100.0;
    }

    /** The hardest of the next blocks of its way: "open", "steep" or "round"; "open" when it goes nowhere. */
    String ahead() {
        for (final Tasks.Running r : running.values()) if (r.ahead() != null) return r.ahead();
        return "open";
    }

    Line.Steep steep() {
        return steep(grown);
    }

    static Line.Steep steep(final Trees.Grown grown) {
        final double[] s = grown.tree().body.steep;
        return s == null ? Line.Steep.NEVER : new Line.Steep(s[0], s[1], s[2], s[3]);
    }

    String going() {
        for (final Tasks.Running r : running.values()) {
            final String is = r.going();
            if (is != null) return is.equals("under_way") && leadsOut(mob.getNavigation().getPath(), where(r.settings.get("to"))) ? "no_way" : is;
        }
        return "idle";
    }

    /** Its body as Instinct's own way-finding has it; null where it goes by the game's, or nowhere. */
    @Nullable
    Body walks() {
        final Walks w = walker();
        return w == null ? null : w.body();
    }

    /** Who takes it along a way of its own; null as above. */
    @Nullable
    Walks walker() {
        for (final Tasks.Running r : running.values()) if (r instanceof Walks w) return w;
        return null;
    }

    // ---- for those who look ----

    /** In plain words: its state and since when, what holds, what it does, and its last changes. */
    public List<String> info() {
        final List<String> out = new ArrayList<>();
        out.add(mob.getType().getDescription().getString() + " by " + grown.file());
        if (still != null) out.add("stands still: " + still);
        out.add("in " + mind.at() + (mind.at() == null ? "" : " for " + (mind.t() - mind.entered(mind.at())) + " ticks") + ", thinks every " + every() + " tick(s)");
        out.add("holds " + held + ", does " + mind.tasks().stream().map(Mind.Task::type).toList() + ", going: " + going());
        if (member != null) out.add(member.say());
        final List<String> recent = mind.recent();
        out.addAll(recent.subList(Math.max(0, recent.size() - 5), recent.size()));
        return out;
    }

    public Mind mind() {
        return mind;
    }

    int faults() {
        return faults.size();
    }

    public boolean stands() {
        return still != null;
    }
}
