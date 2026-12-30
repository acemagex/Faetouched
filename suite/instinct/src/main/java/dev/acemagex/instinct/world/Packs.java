package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.group.Group;
import dev.acemagex.instinct.core.group.Looks;
import dev.acemagex.instinct.core.group.Pack;
import dev.acemagex.instinct.core.group.Turns;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.way.Cover;
import dev.acemagex.instinct.way.Line;
import dev.acemagex.instinct.way.Share;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The groups at work in the world (docs/groups.md): who is in one, whom it hunts, and what it is
 * told of the land and of its prey. Ticked first in a server tick, before any creature acts. A creature in no group costs
 * nothing here.
 */
final class Packs {
    private static final Logger LOG = LogUtils.getLogger();
    /** Ticks between two looks for a leader to follow. Placeholders, all of these. */
    private static final int SEEKS = 20;
    /** Ticks between two looks at who does what. */
    private static final int LOOKS = 10;
    /** And no fewer than these, when one more of them hunts. */
    private static final int GATHERS = 3;
    /** Groups that look in one tick, however many hunt: the others wait. */
    private static final int AT_ONCE = 1;
    /** Ticks with nobody hunted after which a hunt is over: one lost sight of for a moment is not howled at anew. */
    private static final int QUIET = 40;
    /** Ticks for which a prey's turns are kept once nobody hunts it: longer than any pause. */
    private static final int FORGOTTEN = 1200;
    /** Ticks over which it sees how a prey moves: the server knows no speed of a player's own walking. */
    private static final int WATCHED = 5;
    /** Ticks for which a creature may stand out of time (its chunk no longer ticks, the game is frozen) before it hunts nobody. */
    private static final int STILL = 5;
    /** Ways looked for at most in one look, of those all creatures share: past that a place with ground is taken to have one. */
    private static final int SEARCHES = 4;

    private static final class Held {
        final Turns turns;
        int used;

        Held(final Turns turns) {
            this.turns = turns;
        }
    }

    private Map<String, Trees.Grouped> groups = Map.of();
    private final Map<UUID, Member> members = new LinkedHashMap<>();
    private final List<Band> bands = new ArrayList<>();
    private final Map<UUID, Held> prey = new HashMap<>();
    final RandomSource random = RandomSource.create();
    private final Share ways;
    private final Trees trees;
    private final Supplier<AttachmentType<Kept>> kept;
    private int now;
    /** Something went wrong: everyone hunts for itself until the files are loaded again. */
    private boolean off;
    /** A command has everyone hunt for itself, until it says otherwise or the server stops. */
    private boolean stopped;
    /** How many groups looked in this tick, for a test. */
    int looks;

    Packs(final Share ways, final Trees trees, final Supplier<AttachmentType<Kept>> kept) {
        this.ways = ways;
        this.trees = trees;
        this.kept = kept;
    }

    // ---- who there is ----

    /** Other files: every group is made anew, unless they say what these said. */
    void files(final Map<String, Trees.Grouped> next) {
        if (next.equals(groups) && !off) return;
        dissolve();
        groups = next;
        off = false;
    }

    /** The same groups with other numbers: each goes on as it is. */
    void tune(final Map<String, Trees.Grouped> next) {
        groups = next;
        for (final Band b : bands) for (final Trees.Grouped g : next.values()) if (g.file().equals(b.of.file())) b.tune(g); // by its file: it needs none that leads
    }

    /** Whether anyone hunts together. Once they may again, whoever has a mind has to be added again. */
    void let(final boolean on) {
        stopped = !on;
        if (stopped) dissolve();
    }

    void clear() {
        dissolve();
        stopped = false;
        prey.clear();
        groups = Map.of();
        off = false;
    }

    private void dissolve() {
        for (final Member m : members.values()) {
            if (m.band != null) m.band.pack.leave(m.id, false);
            m.band = null;
            m.life.member = null;
        }
        members.clear();
        bands.clear();
    }

    /** A creature has a mind: if a group names its kind, it may belong to one. */
    void add(final Life life) {
        if (groups.isEmpty() || off || stopped) return;
        final String kind = BuiltInRegistries.ENTITY_TYPE.getKey(life.mob.getType()).toString();
        final Member there = members.get(life.mob.getUUID());
        if (!groups.containsKey(kind) || there != null && there.life == life) return;
        if (there != null) gone(there.life, false);
        life.member = new Member(life, kind);
        members.put(life.member.id, life.member);
    }

    /** It died, or left the level. */
    void gone(final Life life, final boolean died) {
        final Member m = life.member;
        if (m == null) return;
        members.remove(m.id);
        life.member = null;
        if (m.band == null) return;
        // whoever hunts beside it sees it die too, though they are too far off to be its own, or were a moment ago
        if (died && m.band.led() && m == m.band.leader()) for (final Band b : bands) if (b.beside(m)) b.fall(m);
        m.band.leave(m, died);
    }

    // ---- a tick ----

    void tick(final int t) {
        if (members.isEmpty() && prey.isEmpty()) return;
        final long from = System.nanoTime();
        now = t;
        try {
            for (final Member m : List.copyOf(members.values())) {
                if (m.life.kept.leaves) { // it is nobody's any more
                    if (m.band != null) m.band.leave(m, false);
                } else if (m.band == null) {
                    if (m.life.rising == null) join(m); // it answers once it is out
                }
                else if (now % SEEKS == 0) follow(m);
            }
            for (final Band b : bands) b.whom();
            prey.values().removeIf(h -> now - h.used > FORGOTTEN);
            for (final Held h : prey.values()) h.turns.tick(now);
            final List<Looks.Due<Band>> due = new ArrayList<>();
            for (final Band b : bands) {
                b.tick();
                if (b.due()) due.add(new Looks.Due<>(b, b.hurried(), b.looked));
            }
            final List<Band> next = Looks.next(due, AT_ONCE);
            looks = next.size();
            next.forEach(Band::look);
            for (final Band b : bands) b.pack.calls().forEach(b::call);
        } catch (final RuntimeException | LinkageError ex) {
            LOG.error("Instinct: the groups went wrong: everyone hunts for itself until the files are loaded again", ex);
            dissolve();
            prey.clear();
            off = true;
        }
        Cost.packs(System.nanoTime() - from);
    }

    private Turns turns(final UUID of) {
        final Held h = prey.computeIfAbsent(of, k -> new Held(new Turns(random::nextDouble)));
        h.used = now;
        return h.turns;
    }

    /** To the nearest band it may belong to: one with a leader first. With none, it begins one. */
    private void join(final Member m) {
        final Trees.Grouped of = groups.get(m.kind);
        final boolean leads = m.kind.equals(of.group().leads());
        final Band called = callers(m);
        if (called != null && called.of == of && !(leads && called.led())) {
            called.join(m);
            return;
        }
        Band best = null;
        for (final Band b : bands) {
            if (b.of != of || b.pack.lost() >= 0 || leads && b.led()) continue;
            final double far = b.off(m);
            if (far > of.group().together()) continue;
            if (best == null || b.led() && !best.led() || b.led() == best.led() && far < best.off(m)) best = b;
        }
        if (best == null) {
            best = new Band(of);
            bands.add(best);
        }
        best.join(m);
    }

    /** The band of whoever called it in, from as far off as one of it may stray; null for one that came by itself. */
    @Nullable
    private Band callers(final Member m) {
        final Member by = m.life.kept.summoner == null ? null : members.get(m.life.kept.summoner);
        final Band its = by == null ? null : by.band;
        return its == null || its.pack.lost() >= 0 || its.off(m) > 2 * its.of.group().together() ? null : its;
    }

    /**
     * Whoever strayed from its leader is with it no more. One with no leader of the kind that leads goes to one that has come,
     * and for want of one to the larger group that it meets, or the older of two as large.
     */
    private void follow(final Member m) {
        final Band in = m.band;
        if (in.pack.lost() >= 0 || in.pack.turns(m.id).striking(m.id) || in.led() && m == in.leader()) return;
        if (in.off(m) > 2 * in.of.group().together()) {
            in.leave(m, false);
            join(m);
            return;
        }
        if (in.led()) return;
        Band to = callers(m);
        if (to == in) return;
        if (to != null) {
            in.leave(m, false);
            to.join(m);
            return;
        }
        for (final Band b : bands) {
            if (b == in || b.of != in.of || b.pack.lost() >= 0 || b.off(m) > b.of.group().together()) continue;
            if ((b.led() || b.before(in)) && (to == null || b.led() && !to.led())) to = b;
        }
        if (to == null) return;
        in.leave(m, false);
        to.join(m);
    }

    // ---- one creature in a group ----

    /** What a tree's facts and tasks ask of its group. */
    final class Member {
        private final Life life;
        private final UUID id;
        private final String kind;
        @Nullable private Band band;
        /** Whom its state says that it hunts. */
        @Nullable private LivingEntity hunts;
        @Nullable private Vec3 place;
        private final Map<String, Integer> called = new HashMap<>();
        private int age = -1;
        private int still;
        /** Whether it hunts whom its group does. */
        private boolean with;
        /** It has just come to a call, and is heard as it joins. */
        private boolean answers;
        /** The last place it searched a way to, and whether one led there. */
        @Nullable private BlockPos asked;
        private boolean led;

        private Member(final Life life, final String kind) {
            this.life = life;
            this.kind = kind;
            this.id = life.mob.getUUID();
        }

        /** Whether it acts at all; one that stopped in the middle of a blow lets its turn go. */
        private boolean lives() {
            still = life.age == age ? still + 1 : 0;
            age = life.age;
            if (still == STILL) band.pack.turns(id).end(id);
            return still < STILL;
        }

        private boolean free(final String attack) {
            return band == null || band.of.group().attack(kind, attack) == null;
        }

        /** Whether it may begin this attack now. To ask is to say that it would. */
        boolean turn(final String attack) {
            if (free(attack)) return true;
            final LivingEntity on = life.whom(life.held("hunts"));
            if (on == null || on != hunts) return false; // nobody, or someone its group does not know of yet
            band.pack.wish(id, attack, openings(on), life.mob.distanceTo(on));
            return band.pack.may(id, attack);
        }

        /** What it sees of them that makes this a good moment. */
        private List<String> openings(final LivingEntity on) {
            final List<String> out = new ArrayList<>();
            final Vec3 to = life.mob.position().subtract(on.position());
            final double turn = Math.toRadians(on.getYHeadRot());
            final boolean away = -Math.sin(turn) * to.x + Math.cos(turn) * to.z < 0;
            if (away) out.add("turned_away");
            if (away && on.isBlocking()) out.add("shield_elsewhere"); // a shield stops what comes from before them
            if (on.swinging) out.add("swinging");
            if (on.isUsingItem() && (on.getUseItem().getUseAnimation() == UseAnim.EAT || on.getUseItem().getUseAnimation() == UseAnim.DRINK)) out.add("healing");
            return out;
        }

        /** It begins an attack. Gives what ends its turn, or null when it has none. */
        @Nullable
        Runnable begin(final String attack) {
            if (free(attack)) return () -> { };
            if (!band.pack.begin(id, attack)) return null;
            place = null;
            final Turns its = band.pack.turns(id);
            return () -> its.end(id);
        }

        /** Heard by its group's sound for this call; alone it is silent. */
        void call(final String name) {
            if (band != null) band.pack.call(id, name);
        }

        String part() {
            final Pack.Part p = band == null ? null : band.pack.part(id);
            return p == null ? "none" : p.name();
        }

        @Nullable
        String place() {
            return part().equals("none") || place == null ? null : Life.place(place);
        }

        /** Whom it follows; null for one that leads, or has nobody to follow. */
        @Nullable
        String leader() {
            final Member l = band == null ? null : band.leader();
            return l == null || l == this ? null : l.life.mob.getStringUUID();
        }

        double size() {
            return band == null ? 1 : band.in.size();
        }

        /** How many it has: those of its group, and those that came to its call and still live, wherever they are by now, but for those that run off. */
        int helpers() {
            int n = 0;
            for (final Member m : members.values()) if (m != this && !m.life.kept.leaves && (band != null && m.band == band || id.equals(m.life.kept.summoner))) n++;
            return n;
        }

        /** Whether creatures of this type would follow it: they have a mind, and its own group names them. */
        boolean leads(final EntityType<?> type) {
            final Trees.Grouped of = groups.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            return of != null && of == groups.get(kind) && trees.of(type) != null;
        }

        /** What a body of that kind covers seen from the front: as its body file says, else its whole box. */
        Cover.Front front(final Mob of) {
            final Trees.Grown g = trees.of(of.getType());
            final double[] f = g == null ? null : g.tree().body.front;
            return f == null ? new Cover.Front(0, of.getBbWidth() / 2) : new Cover.Front(f[0], f[1]);
        }

        /**
         * One that it called in comes into the world as its own: it keeps to the same land, answers, and leaves when the hunt is over.
         *
         * @param stays for so many ticks after the hunt
         * @param beyond and is gone once no player is so near and none sees it
         * @param most or after so many ticks of running off, wherever it is
         * @param rising how it comes up out of the ground, for one that does
         */
        boolean takes(final Mob one, final int stays, final double beyond, final int most, @Nullable final Rising rising) {
            final Kept k = one.getData(kept);
            k.summoner = id;
            k.stays = stays;
            k.beyond = beyond;
            k.most = most;
            k.home = life.kept.home;
            k.land = life.kept.land == null ? null : life.kept.land.clone(); // as it was before anybody built there
            if (!life.level().addFreshEntity(one)) return false;
            if (k.life == null) { // a kind that no tree can drive
                if (rising != null) rising.out();
                return true;
            }
            if (k.life.member != null) k.life.member.answers = true;
            if (rising != null) k.life.rises(rising);
            return true;
        }

        double lost() {
            final int t = band == null ? -1 : band.pack.lost();
            return t < 0 ? 999 : Math.min(999, t);
        }

        double since(final String call) {
            final Integer at = called.get(call);
            return at == null ? 999 : Math.min(999, now - at);
        }

        /** Whom its group hunts, for one that follows; null once the leader is dead, and each hunts for itself. */
        @Nullable
        LivingEntity shared() {
            return band == null || band.pack.lost() >= 0 || band.led() && band.leader() == this ? null : band.hunted();
        }

        /** Whose group it is, to tell one from another; null for one in none. */
        @Nullable
        Object group() {
            return band;
        }

        /** Its whole group as it stands, for one who looks on: who does what, who has the turn, and where each is sent. Asks nobody anything. */
        List<Shot.Mate> mates() {
            if (band == null) return List.of();
            final List<Shot.Mate> out = new ArrayList<>();
            for (final Member m : band.in.values()) {
                final Turns its = band.pack.turns(m.id);
                final String part = m.part();
                final Shot.Point to = part.equals("none") || m.place == null ? null : new Shot.Point(m.place.x, m.place.y, m.place.z);
                out.add(new Shot.Mate(m.life.mob.getId(), band.leader() == m, part, to, its.striking(m.id) ? Shot.STRIKES : its.mine(m.id) ? Shot.GIVEN : Shot.NO_TURN));
            }
            return out;
        }

        String say() {
            return band == null ? "in no group" : "in a group of " + band.in.size() + (band.leader() == this ? " that it leads" : band.pack.lost() >= 0 ? " whose leader is dead" : "")
                    + ", part: " + part() + (band.pack.turns(id).striking(id) ? ", strikes" : band.pack.turns(id).mine(id) ? ", has the turn" : "");
        }
    }

    // ---- one group ----

    private final class Band {
        Trees.Grouped of;
        final Pack pack;
        final Map<UUID, Member> in = new LinkedHashMap<>();
        @Nullable UUID hunted;
        private int seen;
        private int looked = -LOOKS;
        /** One more of it hunts, with no part yet. */
        private boolean more;
        /** Where the leader fell. */
        private Vec3 fell = Vec3.ZERO;
        private final Deque<Vec3> trail = new ArrayDeque<>();

        Band(final Trees.Grouped of) {
            this.of = of;
            pack = new Pack(of.group(), new Turns(random::nextDouble), random::nextDouble, now);
        }

        void tune(final Trees.Grouped next) {
            of = next;
            pack.tune(next.group());
        }

        void join(final Member m) {
            in.put(m.id, m);
            m.band = this;
            m.with = false;
            pack.join(m.id, m.kind, spot(m.life.mob.position()));
            if (m.answers) pack.call(m.id, "answer");
            m.answers = false;
        }

        void leave(final Member m, final boolean died) {
            if (died && m == leader()) fall(m);
            in.remove(m.id);
            m.band = null;
            m.place = null;
            pack.leave(m.id, died);
            if (in.isEmpty()) bands.remove(this);
        }

        /** Its leader, or one it hunts beside, has died: it falls apart, and runs from there. */
        void fall(final Member dead) {
            fell = dead.life.mob.position();
            looked = now - LOOKS; // they scatter at once
            if (dead.band != this) pack.fall();
        }

        /** Whether it hunts whom that one's band does, with no leader of the kind that leads, and no farther off than its own may stray. */
        boolean beside(final Member m) {
            return m.band != this && m.band.of == of && !led() && pack.lost() < 0 && hunted != null && hunted.equals(m.band.hunted) && off(m) <= 2 * of.group().together();
        }

        @Nullable
        Member leader() {
            return pack.leader() == null ? null : in.get(pack.leader());
        }

        /** Whether one of the kind that leads does. */
        boolean led() {
            final Member l = leader();
            return l != null && l.kind.equals(of.group().leads());
        }

        /** Whether another one comes to it as they meet: the larger, or the older of two. */
        boolean before(final Band o) {
            return in.size() == o.in.size() ? bands.indexOf(this) < bands.indexOf(o) : in.size() > o.in.size();
        }

        /** How far off its leader is from somebody. */
        double off(final Member m) {
            final Member l = leader();
            return l == null || l.life.mob.level() != m.life.mob.level() ? Double.MAX_VALUE : l.life.mob.distanceTo(m.life.mob);
        }

        @Nullable
        LivingEntity hunted() {
            if (hunted == null) return null;
            for (final Member m : in.values()) if (m.life.someone(hunted.toString()) instanceof LivingEntity e) return e;
            return null;
        }

        /** Whom it hunts: whom its leader does, else whom it hunted before, else whomever one of it has found. */
        void whom() {
            Member first = null;
            for (final Member m : in.values()) {
                m.hunts = m.lives() ? m.life.whom(m.life.held("hunts")) : null;
                if (m.hunts == null) continue;
                if (first == null || better(m, first)) first = m;
            }
            if (first == null) {
                if (hunted != null && now - seen > QUIET) {
                    pack.over();
                    hunted = null;
                    for (final Member m : in.values()) m.place = null;
                }
            } else {
                seen = now;
                if (!first.hunts.getUUID().equals(hunted)) {
                    hunted = first.hunts.getUUID();
                    trail.clear();
                    pack.against(turns(hunted));
                    pack.hunt(first.id);
                    looked = now - LOOKS;
                }
            }
            if (hunted != null) turns(hunted); // still in use
            for (final Member m : in.values()) {
                final boolean with = m.hunts != null && m.hunts.getUUID().equals(hunted);
                more |= with && !m.with;
                m.with = with;
                pack.hunts(m.id, with);
                pack.on(m.id, m.hunts == null || with ? null : turns(m.hunts.getUUID()));
            }
        }

        private boolean better(final Member m, final Member than) {
            if (led() && (m == leader() || than == leader())) return m == leader();
            return m.hunts.getUUID().equals(hunted) && !than.hunts.getUUID().equals(hunted);
        }

        void tick() {
            pack.tick(now);
            for (final Member m : in.values()) pack.at(m.id, spot(m.life.mob.position()));
            final Member lead = leader();
            if (lead != null && lead.life.mob.getMaxHealth() > 0) pack.health(lead.life.mob.getHealth() / lead.life.mob.getMaxHealth());
            final LivingEntity on = hunted();
            if (on != null) {
                trail.addLast(on.position());
                while (trail.size() > WATCHED + 1) trail.removeFirst();
            }
        }

        /** Whether it would look at who does what in this tick. */
        boolean due() {
            if (pack.idle() || pack.lost() < 0 && hunted() == null) return false;
            return now - looked >= (more ? GATHERS : LOOKS) || pack.urgent();
        }

        /** Whether that cannot wait: a way is to be cleared, or its leader has just died. */
        boolean hurried() {
            return pack.urgent() || pack.lost() >= 0 && pack.lost() < LOOKS;
        }

        void look() {
            looked = now;
            more = false;
            final LivingEntity on = hunted();
            final Vec3 at = on == null ? fell : on.position();
            final double turn = on == null ? 0 : Math.toRadians(on.getYHeadRot());
            final int over = Math.max(1, trail.size() - 1);
            final Vec3 goes = on == null || trail.isEmpty() ? Vec3.ZERO : trail.getLast().subtract(trail.getFirst()).scale(1.0 / over);
            final Floors land = new Floors(at.y);
            pack.look(new Pack.Prey(spot(at), -Math.sin(turn), Math.cos(turn), goes.x, goes.z), land);
            for (final Member m : in.values()) {
                final Pack.Part p = pack.part(m.id);
                m.place = p == null ? null : new Vec3(p.at().x(), land.high(p.at()), p.at().z());
            }
        }

        private void call(final Pack.Call c) {
            final Member m = in.get(c.who());
            if (m == null) return;
            m.called.put(c.name(), now);
            final Mob mob = m.life.mob;
            final float loud = (float) (of.group().heard() / 16); // the game lets one be heard 16 blocks off for each 1 of it
            mob.level().playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(), SoundEvent.createVariableRangeEvent(ResourceLocation.parse(c.sound())), SoundSource.HOSTILE, loud, 0.9f + random.nextFloat() * 0.2f);
        }

        /** What one look asks of the land: each spot once, by the body of one that has to stand there. */
        private final class Floors implements Pack.Land {
            /** How high the prey stands. */
            private final double y;
            private final Ground body;
            private final Map<Pack.Spot, Double> floors = new HashMap<>();
            private int searches;

            Floors(final double y) {
                this.y = y;
                // the widest of those who are given parts: where it has room, so has every other
                body = new Ground(in.values().stream().filter(m -> !led() || m != leader()).max(Comparator.comparingDouble(m -> m.life.mob.getBbWidth())).orElseGet(() -> in.values().iterator().next()).life.mob);
            }

            /** The floor there, near a height first; not a number where nobody can stand. */
            private double floor(final Pack.Spot s, final double from) {
                return floors.computeIfAbsent(s, k -> {
                    final double near = body.ground(k.x(), from, k.z(), 1.2, 1.5);
                    if (!Double.isNaN(near) && body.room(k.x(), near, k.z())) return near;
                    final double far = body.ground(k.x(), from, k.z(), 3.5, 4.5);
                    return !Double.isNaN(far) && body.room(k.x(), far, k.z()) ? far : Double.NaN;
                });
            }

            double high(final Pack.Spot s) {
                final double f = floor(s, y);
                return Double.isNaN(f) ? y : f;
            }

            @Override
            public boolean stands(final Pack.Spot at) {
                return !Double.isNaN(floor(at, y));
            }

            /** Asked for first by whoever would stand there, so the floor found is kept for the questions after it. */
            @Override
            public boolean stands(final UUID who, final Pack.Spot at) {
                final Life life = in.get(who).life;
                final double high = floor(at, life.mob.getY());
                return !Double.isNaN(high) && keeps(life, at, high);
            }

            /** Whether a place is inside its area. One that is outside itself may go anywhere: it is on its way in. */
            private boolean keeps(final Life life, final Pack.Spot at, final double high) {
                return life.inArea(new Vec3(at.x(), high, at.z())) || !life.inArea(life.mob.position());
            }

            @Override
            public boolean reaches(final UUID who, final Pack.Spot at) {
                final Member m = in.get(who);
                final Mob mob = m.life.mob;
                final double high = floor(at, y);
                final double x = at.x() - mob.getX();
                final double z = at.z() - mob.getZ();
                final double gap = Math.hypot(x, z);
                if (!keeps(m.life, at, high)) return false;
                if (gap < 1) return true;
                final Line.Seen seen = new Ground(mob).look(x / gap, z / gap, gap, Line.Steep.NEVER);
                if (seen.far() >= gap - 0.01 && Math.abs(seen.y() - high) < 1.5) return true;
                if (!mob.onGround() || ++searches > SEARCHES || !ways.spare()) return true; // its tree learns it as it goes
                final BlockPos to = BlockPos.containing(at.x(), high + 0.01, at.z());
                final Path way = mob.getNavigation().createPath(to, 1);
                // asked for the same place twice, the game gives back the way it is on, wherever that leads
                final boolean old = way != null && way == mob.getNavigation().getPath() && (way.getEndNode() == null || way.getEndNode().asBlockPos().distManhattan(to) > 2);
                if (!old) m.led = way != null && way.canReach();
                else if (!to.equals(m.asked)) return true;
                m.asked = to;
                return m.led;
            }
        }
    }

    private static Pack.Spot spot(final Vec3 at) {
        return new Pack.Spot(at.x, at.z);
    }
}
