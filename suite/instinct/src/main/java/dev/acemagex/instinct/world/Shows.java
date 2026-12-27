package dev.acemagex.instinct.world;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.show.Layer;
import dev.acemagex.instinct.core.show.Sheet;
import dev.acemagex.instinct.core.show.Shot;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Who looks on at which creatures, and what each is sent of them (docs/debug-view.md). While nobody does, nothing is worked
 * out, kept or sent. What is sent is spread: a creature is looked at every few ticks, only so many in one tick, and only what
 * changed goes out.
 */
public final class Shows {
    /** The game's level of whoever may give commands. */
    private static final int MAY = 2;
    /** Creatures labelled around a player, and within how many blocks. */
    private static final int NEAR = 32;
    private static final double REACH = 48;
    /** Ticks between two looks at one that is pinned, and at one that is only near. */
    private static final int EVERY = 4;
    private static final int NEAR_EVERY = 10;
    /** Ticks between two looks at where a pinned one can stand; and only one of them in a tick for each player. */
    private static final int GROUND = 20;
    /** Looks in one tick at those pinned, and as many at those near. */
    private static final int AT_ONCE = 4;
    /** Bytes for one player in one tick, after which the others wait. */
    private static final int BYTES = 8192;
    /** Ticks between two looks at who is near, and at whether the player still may. */
    private static final int CHECKS = 20;
    /** Ticks for which an offer that stood for one is shown. */
    private static final int OFFERED = 10;
    /** Ticks that the cost is told of. */
    private static final int TICKS = 200;

    private static final SimpleCommandExceptionType DEAF = new SimpleCommandExceptionType(Component.literal("Your game has no Instinct that could show it"));
    private static final SimpleCommandExceptionType NONE = new SimpleCommandExceptionType(Component.literal("That creature has no mind of Instinct's"));

    /** A creature someone looks at. */
    private static final class Eyed {
        final int id;
        Life life;
        Shot sent = Shot.NONE;
        int looked = Integer.MIN_VALUE / 2;
        int grounded = Integer.MIN_VALUE / 2;
        @Nullable private Object crossing;
        @Nullable Glimpse.Leap leap;
        private int leapt;

        Eyed(final int id, final Life life) {
            this.id = id;
            this.life = life;
        }

        /** An offer stands for one tick, and a crossing is on its way before the next look. */
        void notice(final int now) {
            if (life.crossing != null) {
                if (life.crossing != crossing) leap = life.lands == null ? null : new Glimpse.Leap(life.crossing.way(), life.mob.position(), life.lands, true);
            } else if (life.offer != null && life.lands != null) {
                leap = new Glimpse.Leap(life.offer.way(), life.mob.position(), life.lands, false);
                leapt = now;
            } else if (leap != null && (leap.taken() || now - leapt > OFFERED)) leap = null;
            crossing = life.crossing;
        }
    }

    private static final class Watch {
        final ServerLevel level;
        final int began;
        int layers;
        boolean near;
        int anew;
        /** When it last looked at where one can stand. */
        int grounded = Integer.MIN_VALUE / 2;
        final Map<Integer, Eyed> pins = new LinkedHashMap<>();
        final Map<Integer, Eyed> around = new LinkedHashMap<>();
        /** The outlines it has. */
        final Set<Integer> sheets = new HashSet<>();

        Watch(final ServerLevel level, final int began) {
            this.level = level;
            this.began = began;
        }
    }

    private record Known(Sheet sheet, int number, byte[] written) {
    }

    private final Minds minds;
    private final Map<UUID, Watch> watches = new LinkedHashMap<>();
    /** The outlines of the trees looked at, made once for all who look on. */
    private final Map<Tree, Known> known = new IdentityHashMap<>();
    /** Whose minds keep when they read what: those whose choices somebody looks at. */
    private final Set<Life> marked = new HashSet<>();
    /** Whose way-finding notes what it does: those whose searches or ground somebody looks at. */
    private final Set<Life> noted = new HashSet<>();
    private int numbers;
    private int now;
    private final long[] nanos = new long[TICKS];
    private final int[] bytes = new int[TICKS];
    private int measured;
    /** Looks made since the server began, for a test: none while nobody looks on. */
    int looks;

    Shows(final Minds minds) {
        this.minds = minds;
    }

    public void register(final IEventBus mod, final IEventBus game) {
        mod.addListener(RegisterPayloadHandlersEvent.class, e -> ShowNet.register(e, this::ask));
        game.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, e -> tick(e.getServer()));
        game.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> drop(e.getEntity().getUUID()));
        game.addListener(ServerStoppedEvent.class, e -> {
            watches.clear();
            known.clear();
            marked.clear();
            noted.clear();
            measured = 0;
            looks = 0;
        });
        game.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("instinct").requires(s -> s.hasPermission(MAY)).then(command())));
    }

    // ---- who looks on ----

    boolean watched() {
        return !watches.isEmpty();
    }

    /** All that this player wants to see from now on. Whether they may is asked here, whatever their own game thinks. */
    void ask(final ServerPlayer who, final ShowNet.Ask ask) {
        if (!who.hasPermissions(MAY)) {
            refuse(who);
            return;
        }
        Watch w = watches.get(who.getUUID());
        if (w != null && w.level != who.serverLevel()) {
            drop(who.getUUID());
            w = null;
        }
        if (w == null) {
            if (!ask.near() && ask.pins().isEmpty()) return;
            w = new Watch(who.serverLevel(), who.server.getTickCount());
            watches.put(who.getUUID(), w);
        }
        w.layers = ask.layers() & Layer.ALL;
        w.near = ask.near();
        if (w.anew != ask.anew()) {
            w.anew = ask.anew();
            for (final Eyed e : w.pins.values()) {
                e.sent = Shot.NONE;
                e.grounded = Integer.MIN_VALUE / 2;
            }
            for (final Eyed e : w.around.values()) e.sent = Shot.NONE;
        }
        final Set<Integer> wanted = new HashSet<>(ask.pins());
        for (final Eyed e : List.copyOf(w.pins.values())) {
            if (wanted.contains(e.id)) continue;
            w.pins.remove(e.id);
            send(who, new ShowNet.Gone(e.id, false));
        }
        for (final Integer id : ask.pins()) {
            if (w.pins.containsKey(id) || w.pins.size() >= ShowNet.PINS) continue;
            final Life life = minds.of(w.level.getEntity(id));
            if (life == null) {
                send(who, new ShowNet.Gone(id, true));
                continue;
            }
            w.around.remove(id);
            w.pins.put(id, new Eyed(id, life));
        }
        if (!w.near) {
            for (final Integer id : w.around.keySet()) send(who, new ShowNet.Gone(id, false));
            w.around.clear();
        }
        if (!w.near && w.pins.isEmpty()) drop(who.getUUID());
        else mark();
    }

    private void refuse(final ServerPlayer who) {
        drop(who.getUUID());
        send(who, new ShowNet.Told(ShowNet.Told.REFUSED, 0));
    }

    private void drop(final UUID who) {
        if (watches.remove(who) == null) return;
        mark();
        if (watches.isEmpty()) known.clear();
    }

    private void mark() {
        final Set<Life> next = new HashSet<>();
        for (final Watch w : watches.values()) if (Layer.CHOICES.in(w.layers)) for (final Eyed e : w.pins.values()) next.add(e.life);
        for (final Life l : marked) if (!next.contains(l)) l.mind().watched(false);
        marked.clear();
        marked.addAll(next);
        next.clear();
        for (final Watch w : watches.values()) if (Layer.SEARCH.in(w.layers) || Layer.GROUND.in(w.layers)) for (final Eyed e : w.pins.values()) next.add(e.life);
        for (final Life l : noted) {
            if (next.contains(l)) continue;
            l.notes.ends();
            l.notes = null;
        }
        for (final Life l : next) if (l.notes == null) l.notes = new Notes(l.walker());
        noted.clear();
        noted.addAll(next);
    }

    // ---- a tick ----

    private void tick(final MinecraftServer server) {
        if (watches.isEmpty()) return;
        final long from = System.nanoTime();
        now = server.getTickCount();
        int sent = 0;
        for (final UUID id : List.copyOf(watches.keySet())) {
            final Watch w = watches.get(id);
            final ServerPlayer who = server.getPlayerList().getPlayer(id);
            if (who == null || who.serverLevel() != w.level) drop(id); // their own game asks anew in another world
            else if ((now - w.began) % CHECKS == CHECKS - 1 && !who.hasPermissions(MAY)) refuse(who);
            else sent += look(w, who);
        }
        for (final Life l : marked) l.mind().watched(true); // each time: it may have begun with another mind
        nanos[measured % TICKS] = System.nanoTime() - from;
        bytes[measured % TICKS] = sent;
        measured++;
    }

    private int look(final Watch w, final ServerPlayer who) {
        boolean others = false;
        for (final Eyed e : List.copyOf(w.pins.values())) {
            final Life life = minds.of(w.level.getEntity(e.id));
            others |= life != e.life;
            if (life == null) {
                w.pins.remove(e.id);
                send(who, new ShowNet.Gone(e.id, true));
                continue;
            }
            if (life != e.life) e.sent = Shot.NONE; // another one begins anew, its counts too
            e.life = life;
            if (Layer.ROUTE.in(w.layers)) e.notice(now);
        }
        if (others) mark();
        if (w.near && (now - w.began) % CHECKS == 0) around(w, who);
        int sent = 0;
        for (final Eyed e : due(w.pins.values(), EVERY)) if (sent < BYTES) sent += look(w, who, e, w.layers, true);
        for (final Eyed e : due(w.around.values(), NEAR_EVERY)) if (sent < BYTES) sent += look(w, who, e, 0, false);
        return sent;
    }

    /** Those longest not looked at, a few. */
    private List<Eyed> due(final Collection<Eyed> of, final int every) {
        final List<Eyed> due = new ArrayList<>();
        for (final Eyed e : of) if (now - e.looked >= every) due.add(e);
        if (due.size() <= AT_ONCE) return due;
        due.sort(Comparator.comparingInt(e -> e.looked));
        return due.subList(0, AT_ONCE);
    }

    private void around(final Watch w, final ServerPlayer who) {
        final Vec3 at = who.position();
        final List<Mob> near = new ArrayList<>(w.level.getEntitiesOfClass(Mob.class, who.getBoundingBox().inflate(REACH), m -> minds.of(m) != null && !w.pins.containsKey(m.getId())));
        near.sort(Comparator.comparingDouble(m -> m.distanceToSqr(at)));
        final Map<Integer, Eyed> next = new LinkedHashMap<>();
        for (final Mob m : near.subList(0, Math.min(NEAR, near.size()))) {
            final Eyed was = w.around.get(m.getId());
            final Life life = minds.of(m);
            next.put(m.getId(), was != null && was.life == life ? was : new Eyed(m.getId(), life));
        }
        for (final Integer id : w.around.keySet()) if (!next.containsKey(id)) send(who, new ShowNet.Gone(id, false));
        w.around.clear();
        w.around.putAll(next);
    }

    /** One look at one creature; gives how many bytes went out. */
    private int look(final Watch w, final ServerPlayer who, final Eyed e, final int layers, final boolean pinned) {
        e.looked = now;
        looks++;
        int sent = 0;
        final Known of = pinned && Layer.CHOICES.in(layers) ? sheet(e.life.mind().tree()) : null;
        if (of != null && w.sheets.add(of.number)) {
            send(who, new ShowNet.Sheet(of.number, of.written));
            sent += of.written.length;
        }
        final boolean ground = Layer.GROUND.in(layers) && now - e.grounded >= GROUND && w.grounded != now;
        if (ground) e.grounded = w.grounded = now;
        final Shot is = Glimpse.of(e.life, layers, of == null ? null : of.sheet, of == null ? 0 : of.number, pinned && tells(w, e), e.leap, ground, e.sent);
        final byte[] news = is.since(e.sent);
        if (news == null) return sent;
        send(who, new ShowNet.Seen(e.id, e.sent == Shot.NONE, news));
        e.sent = is;
        return sent + news.length;
    }

    /** What was last sent of a creature to one who has it pinned, for a test; null where it was not. */
    @Nullable
    Shot seen(final UUID who, final Mob mob) {
        final Watch w = watches.get(who);
        final Eyed e = w == null ? null : w.pins.get(mob.getId());
        return e == null ? null : e.sent;
    }

    /** A group is told of once, with the first of it that is pinned. */
    private static boolean tells(final Watch w, final Eyed e) {
        final Object group = e.life.member == null ? null : e.life.member.group();
        if (group == null) return false;
        for (final Eyed o : w.pins.values()) if (o.life.member != null && o.life.member.group() == group) return o == e;
        return false;
    }

    private Known sheet(final Tree tree) {
        final Known has = known.get(tree);
        if (has != null) return has;
        forget();
        final Sheet s = Sheet.of(tree);
        final Known made = new Known(s, ++numbers, s.write());
        known.put(tree, made);
        return made;
    }

    /** Lets go of the outlines that nobody pinned goes by any more, as after other files were loaded. */
    private void forget() {
        final Set<Tree> used = Collections.newSetFromMap(new IdentityHashMap<>());
        for (final Watch w : watches.values()) for (final Eyed e : w.pins.values()) used.add(e.life.mind().tree());
        known.keySet().removeIf(t -> !used.contains(t));
        final Set<Integer> left = new HashSet<>();
        for (final Known k : known.values()) left.add(k.number);
        for (final Watch w : watches.values()) w.sheets.retainAll(left);
    }

    private static void send(final ServerPlayer who, final CustomPacketPayload what) {
        if (who.connection != null && who.connection.hasChannel(what)) PacketDistributor.sendToPlayer(who, what);
    }

    // ---- the command ----

    private LiteralArgumentBuilder<CommandSourceStack> command() {
        final LiteralArgumentBuilder<CommandSourceStack> show = Commands.literal("show").executes(c -> tell(c, ShowNet.Told.STATUS, 0));
        for (final Layer l : Layer.values()) show.then(Commands.literal(l.word()).executes(c -> tell(c, l.word(), 0)));
        return show.then(Commands.literal(ShowNet.Told.NEAR).executes(c -> tell(c, ShowNet.Told.NEAR, 0)))
                .then(Commands.literal(ShowNet.Told.OFF).executes(c -> tell(c, ShowNet.Told.OFF, 0)))
                .then(Commands.literal(ShowNet.Told.PIN).then(Commands.argument("creature", EntityArgument.entity()).executes(c -> {
                    final Entity e = EntityArgument.getEntity(c, "creature");
                    if (minds.of(e) == null) throw NONE.create();
                    return tell(c, ShowNet.Told.PIN, e.getId());
                })))
                .then(Commands.literal("cost").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal(cost(c.getSource().getServer().getTickCount())), false);
                    if (c.getSource().getEntity() instanceof ServerPlayer who) send(who, new ShowNet.Told(ShowNet.Told.COST, 0));
                    return 1;
                }));
    }

    /** What is chosen is kept by the game of whoever gives the command, which then asks for it. */
    private static int tell(final CommandContext<CommandSourceStack> c, final String what, final int creature) throws CommandSyntaxException {
        final ServerPlayer who = c.getSource().getPlayerOrException();
        final ShowNet.Told told = new ShowNet.Told(what, creature);
        if (!who.connection.hasChannel(told)) throw DEAF.create();
        send(who, told);
        return 1;
    }

    /** What looking on takes of the server's ticks, over the last ten seconds in which somebody did; and for how long nothing was done since. */
    String cost(final int tick) {
        final int n = Math.min(measured, TICKS);
        if (n == 0) return "Nobody has looked on yet, so nothing was read, kept or sent";
        long sum = 0;
        long worst = 0;
        long all = 0;
        int most = 0;
        for (int i = 0; i < n; i++) {
            sum += nanos[i];
            worst = Math.max(worst, nanos[i]);
            all += bytes[i];
            most = Math.max(most, bytes[i]);
        }
        int pins = 0;
        int near = 0;
        for (final Watch w : watches.values()) {
            pins += w.pins.size();
            near += w.around.size();
        }
        final String took = String.format(Locale.ROOT, "%.3f ms of a tick (at worst %.3f ms) and %.0f bytes in one (at most %d), over the last %d ticks in which somebody looked on", sum / 1e6 / n, worst / 1e6, (double) all / n, most, n);
        if (watches.isEmpty()) return String.format(Locale.ROOT, "Nobody looks on: for %d ticks nothing was read, kept or sent. Before that it took %s", tick - now, took);
        return String.format(Locale.ROOT, "%d look on, at %d creatures pinned and %d near; that takes %s", watches.size(), pins, near, took);
    }
}
