package dev.acemagex.wicket.client.door;

import com.mojang.blaze3d.platform.InputConstants;
import dev.acemagex.wicket.client.doorway.Crossing;
import dev.acemagex.wicket.door.Pace;
import dev.acemagex.wicket.door.Vigil;
import dev.acemagex.wicket.door.Word;
import dev.acemagex.wicket.start.Memory;
import java.io.IOException;
import java.nio.channels.OverlappingFileLockException;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.util.DirectoryLock;
import org.jetbrains.annotations.Nullable;

/**
 * This half's answer to the doorway: what is chosen, how far it is, and the way on. {@link Beside} does the work.
 *
 * <p>A save always takes the game's own way first, with all its questions. A server can't let anybody wait unseen yet, so
 * the door in front of it opens at once, onto the game's own way in.
 */
public final class Choosing implements Beyond {

    /**
     * So much must stay free with the castle and a world open. If the world would leave less, it isn't opened beside the castle, and
     * if there is less later on, the two are not kept open any longer: the castle ends, and the world opens with its loading screen.
     */
    private static final long LEAST_MB = 1500;
    /** The game may take a moment between two of its steps, with nothing on the screen. */
    private static final int SILENT_TICKS = 20;

    /** Should the way to the door not end by itself. */
    private static final long LONGEST_RUSH_NS = 1_500_000_000L;

    static final Choosing IT = new Choosing();
    /** A trial puts its own figure here. */
    private static LongSupplier freeMb = Memory::freeMb;

    private BooleanSupplier inCastle = () -> false;
    private State state = State.NOTHING;
    /** To be opened once the world before is closed. */
    private @Nullable Choice next;
    /** The game's own way of opening it runs, perhaps with a question on the screen. */
    private boolean asked;
    /** So many ticks the game has shown nothing of it. */
    private int silent;
    /** So many ticks in a row somebody in this game was looking at its lock. */
    private int looked;
    /** This one time the world opens as it always did. */
    private boolean ordinarily;
    private long free = Long.MAX_VALUE;
    /** The least that was free since the world was chosen. */
    private long least = Long.MAX_VALUE;
    private int ticks;
    private @Nullable Word word;
    /** How far the chosen world is, and when that was asked last. */
    private final Pace pace = new Pace();
    private long paced;

    private Choosing() {
    }

    static Beyond listen(final BooleanSupplier inCastle) {
        IT.inCastle = inCastle;
        return IT;
    }

    // ---------------------------------------------------------------- what the doorway asks

    @Override
    public boolean inCastle() {
        return inCastle.getAsBoolean();
    }

    @Override
    public @Nullable Component noWay() {
        return Beside.open && Sessions.front != null ? null : text(Word.NO_WAY);
    }

    @Override
    public State state() {
        return state;
    }

    @Override
    public @Nullable View view() {
        return Beside.stage() == Beside.Stage.CLOSING ? null : Sessions.view();
    }

    @Override
    public Left left() {
        return !Leaving.isOn() ? Left.NO : Leaving.fades() ? Left.FADES : Left.OPEN;
    }

    @Override
    public boolean mayStepBack() {
        return Leaving.mayStepBack();
    }

    @Override
    public void nearTheDoor(final boolean near) {
        Leaving.nearTheDoor(near);
    }

    @Override
    public void faded() {
        // something may have been chosen in the same moment
        if (Leaving.isOn()) cancel();
    }

    @Override
    public float fineness() {
        // less is slower with shaders, most likely since Iris makes its own pictures anew when the size changes, twice in each of the game's.
        // In the whole pack 40 and 62 a second became 14 and 16 at 0.85, and 17 at 0.7
        return 1;
    }

    @Override
    public void choose(final Choice choice) {
        asked = false;
        ordinarily = false;
        next = choice;
        looked = 0;
        word = null;
        setsOut();
        state = new State(Stage.LOADING, choice, 0, text(Sessions.back == null ? Word.READING : Word.CLOSING));
        Beside.close();
    }

    @Override
    public void cancel() {
        asked = false;
        ordinarily = false;
        next = null;
        state = State.NOTHING;
        Beside.close();
    }

    @Override
    public boolean closed() {
        // one that was given up while it was read is let go only when the reading is over
        return Sessions.back == null && !Reading.waits();
    }

    @Override
    public void lookInto(final Runnable drawing) {
        if (Sessions.inBack()) throw new IllegalStateException("the world beside the castle is looked into already");
        if (view() == null && castle() == null) return;
        Sessions.in(Sessions.back, drawing);
    }

    @Override
    public void cross(final Step step) {
        if (Sessions.inBack()) throw new IllegalStateException("nobody crosses from within a look");
        // one of the game's screens may hold another save open, and it lets go of it only when it is closed itself
        if (state.stage() != Stage.READY || !inCastle() || Leaving.isOn() && !mayStepBack() || Minecraft.getInstance().screen != null) return;
        final Choice c = state.choice();
        state = State.NOTHING;
        if (c instanceof Server s) {
            // ends the castle's session itself. Should the server refuse, the way back from there leads to the castle
            Stands.goesTo(s.data());
            ConnectScreen.startConnecting(new TitleScreen(), Minecraft.getInstance(), ServerAddress.parseString(s.data().ip), s.data(), false, null);
        } else {
            Sessions.LOG.info("Wicket: the player goes into the world; {} MB were free at least while it was open beside the castle", least);
            Beside.cross(step);
        }
    }

    // ---------------------------------------------------------------- the castle behind a world

    @Override
    public List<Standing> standing(final float part) {
        final ClientLevel level = Minecraft.getInstance().level;
        return Theirs.with(Stands.all(level), level);
    }

    @Override
    public @Nullable View castle() {
        return Beside.stage() == Beside.Stage.BEHIND ? Sessions.castlesView() : null;
    }

    @Override
    public boolean mayGoBack() {
        return !Sessions.inBack() && Beside.mayGoBack();
    }

    @Override
    public void goBack(final Step step) {
        if (Sessions.inBack()) throw new IllegalStateException("nobody crosses from within a look");
        Beside.goBack(step);
    }

    /** They are in the castle again, and the world waits behind the door as it did before they went. */
    void walksBack(final String folder) {
        leaves(folder);
        word = Word.READY;
        free = freeMb.getAsLong();
        state = new State(Stage.READY, new Save(folder), 1, text(word));
    }

    /** Whether there is too little memory for the castle and a world. Looked at once a second. */
    boolean isShort() {
        if (ticks++ % 20 == 0) free = freeMb.getAsLong();
        return free < LEAST_MB;
    }

    // ---------------------------------------------------------------- the first blow

    /** Who leads the player to the door, and then runs what it was given. By itself it happens where they stand. */
    private static Consumer<Runnable> leads = Runnable::run;
    /** When the last rush began, 0 while none is on its way. */
    private long rushed;

    public static void rushesBy(final Consumer<Runnable> way) {
        leads = way;
    }

    /** Before each picture. Whoever waits over there was hurt: the player goes to them at once, whatever they are doing in the castle. */
    void rush() {
        final Session s = Sessions.back;
        if (s == null || s.isCastle() || Sessions.inBack() || s.vigil.state() != Vigil.State.STRUCK || state.stage() != Stage.READY || !inCastle()) {
            rushed = 0;
            return;
        }
        if (rushed != 0) {
            if (System.nanoTime() - rushed < LONGEST_RUSH_NS) return;
            Sessions.LOG.warn("Wicket: nobody led the player to the door, so they go from where they are");
            // once more in as long a time, should this fail too
            rushed = System.nanoTime();
            if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null);
            go();
            return;
        }
        final Minecraft mc = Minecraft.getInstance();
        // while the game loads its pictures anew nothing can be shown, and nothing harms them until they are there
        if (mc.getOverlay() != null) return;
        // in its own way, since one of the game's screens may hold another save open. Each leads to the one before it
        for (int i = 0; i < 10 && mc.screen != null; i++) leave(mc.screen);
        if (mc.screen != null) mc.setScreen(null);
        if (state.stage() != Stage.READY) return;
        rushed = System.nanoTime();
        leads.accept(this::go);
    }

    /** One that asks a question lets go of its save only with a "no", and the Escape key is one. Closed otherwise it would leave that save locked. */
    private static void leave(final Screen s) {
        if (s.shouldCloseOnEsc() || !s.keyPressed(InputConstants.KEY_ESCAPE, 0, 0)) s.onClose();
    }

    /**
     * Not as somebody who walked: they stand where they stood, and nothing that was held in the castle goes on over there. They look the way
     * the door has shown that world, up or down as they did before it.
     */
    private void go() {
        final Session s = Sessions.back;
        if (s == null || s.isCastle()) return;
        // asked for before the two change places, as for a step on foot
        final Set<KeyMapping> held = Crossing.held();
        cross((here, there) -> {
            Watch.asTheyStand(s, there);
            Crossing.brought(held, here, there);
            OtherMods.forgetTheStep();
        });
    }

    // ---------------------------------------------------------------- what Beside tells

    /** A world is about to open, chosen here or on one of the game's own screens. False: as it always did. */
    boolean mayOpen() {
        if (ordinarily) return false;
        free = freeMb.getAsLong();
        least = free;
        final long wanted = wantedMb();
        Sessions.LOG.info("Wicket: {} MB are free, and a world beside the castle wants {}", free, wanted);
        if (free >= wanted) return true;
        Sessions.LOG.warn("Wicket: that is too little, so the castle ends and the world opens as it always did");
        return false;
    }

    private static long wantedMb() {
        return Memory.aWorldTakesMb() + LEAST_MB;
    }

    /** It opens beside the castle. */
    void opens(final String folder) {
        asked = false;
        next = null;
        if (!(state.choice() instanceof Save s) || !s.folder().equals(folder) || state.stage() != Stage.LOADING) {
            setsOut();
            state = new State(Stage.LOADING, new Save(folder), 0, text(Word.STARTING));
        }
    }

    private void setsOut() {
        pace.begin();
        paced = System.nanoTime();
    }

    /** While the game asks the player something its way stands still: how long they think says nothing of the world. */
    private void goesOn() {
        final long before = paced;
        paced = System.nanoTime();
        if (asked && Minecraft.getInstance().screen != null) return;
        pace.reaches(switch (Beside.stage()) {
            case STARTING -> Pace.Part.STARTING;
            case JOINING -> Pace.Part.JOINING;
            case JOINED, READY -> Pace.Part.LAND;
            default -> Pace.Part.READING;
        }, Beside.stage() != Beside.Stage.CLOSING && Sessions.back != null && Beside.isNew());
        state = new State(state.stage(), state.choice(), pace.step((paced - before) / 1e9, Beside.land(), Beside.inView()), state.line());
    }

    /** The player comes back from there: it lies behind the open door until it has faded. */
    void leaves(final String folder) {
        asked = false;
        ordinarily = false;
        next = null;
        word = null;
        free = Long.MAX_VALUE;
        state = new State(Stage.READY, new Save(folder), 1, Component.empty());
    }

    /** It ended by itself. */
    void lost() {
        if (state.stage() == Stage.LOADING && next == null || state.stage() == Stage.READY) fail(Word.LOST);
    }

    /** Once a tick, with the castle's values in the game's fields. */
    void tick() {
        final Choice c = state.choice();
        if (c == null || Leaving.isOn()) return;
        if (!inCastle()) {
            // it opened as it always did, or the castle is gone
            next = null;
            asked = false;
            ordinarily = false;
            state = State.NOTHING;
            return;
        }
        if (state.stage() == Stage.FAILED) return;
        if (state.stage() == Stage.LOADING) goesOn();
        if (next != null) return;
        if (asked) {
            // no question on the screen, no word of "no", nothing being read, and no world: the game has said why
            final Minecraft mc = Minecraft.getInstance();
            silent = mc.screen == null && mc.getOverlay() == null && !Reading.waits() ? silent + 1 : 0;
            if (silent > SILENT_TICKS) fail(Word.NOT_OPENED);
            return;
        }
        if (!(c instanceof Save) || Sessions.back == null) return;
        if (ticks++ % 20 == 0) least = Math.min(least, free = freeMb.getAsLong());
        if (free < LEAST_MB && Sessions.known == Sessions.back) {
            Sessions.LOG.warn("Wicket: only {} MB are free, so the world that the player has walked out of is closed", free);
            cancel();
            return;
        }
        if (free < LEAST_MB) {
            Sessions.LOG.warn("Wicket: only {} MB are free with the castle and the world open, so the castle ends and the world opens as it always did", free);
            free = Long.MAX_VALUE;
            choose(c);
            ordinarily = true;
            return;
        }
        final Beside.Stage b = Beside.stage();
        final Stage s = b == Beside.Stage.READY ? Stage.READY : Stage.LOADING;
        if (s == Stage.READY && state.stage() != Stage.READY) pace.arrived(Beside.land());
        final double p = s == Stage.READY ? 1 : state.progress();
        final Word w = switch (b) {
            case JOINING -> Word.JOINING;
            case JOINED -> Word.LAND;
            case READY -> Word.READY;
            default -> Word.STARTING;
        };
        if (s != state.stage() || p != state.progress() || w != word) state = new State(s, c, p, text(w));
        word = w;
    }

    /**
     * At the very end of the game's tick: while a world is read, pictures and ticks go on within this call, and whoever is told of
     * this tick has heard of it before those.
     */
    void afterTheTick() {
        if (next != null && Sessions.back == null && !Reading.waits() && inCastle() && Minecraft.getInstance().screen == null) begin();
    }

    boolean isAsked() {
        return asked;
    }

    private void begin() {
        final Choice c = next;
        next = null;
        if (c instanceof Server) {
            state = new State(Stage.READY, c, 1, text(Word.SERVER));
            return;
        }
        final Save s = (Save) c;
        if (isLookedAt(s)) {
            again(s);
            return;
        }
        asked = true;
        silent = 0;
        // one that opens as it always did shows what it always showed
        if (!ordinarily && Beside.open && freeMb.getAsLong() >= wantedMb()) Reading.begin();
        else Reading.end();
        final Minecraft mc = Minecraft.getInstance();
        try {
            open(mc, s);
            looked = 0;
        } catch (final OverlappingFileLockException e) {
            // in the blink since it was free. The game would end over it
            Reading.end();
            asked = false;
            if (mc.screen != null) mc.setScreen(null);
            again(s);
        }
    }

    /**
     * Whether another thread of this game looks at the save's lock right now. The list of worlds does when it is read, for a blink, and
     * the game couldn't open the save then: it takes that for a fault.
     */
    private static boolean isLookedAt(final Save s) {
        try {
            DirectoryLock.isLocked(Minecraft.getInstance().getLevelSource().getLevelPath(s.folder()));
        } catch (final OverlappingFileLockException e) {
            return true;
        } catch (final IOException e) {
            // the game will say what is wrong with it
        }
        return false;
    }

    /** At the next tick. */
    private void again(final Save s) {
        if (++looked > SILENT_TICKS) fail(Word.NOT_OPENED);
        else next = s;
    }

    private void open(final Minecraft mc, final Save c) {
        mc.createWorldOpenFlows().openWorld(c.folder(), () -> {
            // "no" to one of the game's questions
            mc.setScreen(null);
            if (asked && state.choice() == c) state = State.NOTHING;
            asked = false;
            ordinarily = false;
        });
    }

    private void fail(final Word why) {
        asked = false;
        ordinarily = false;
        state = new State(Stage.FAILED, state.choice(), state.progress(), text(why));
    }

    private static Component text(final Word w) {
        return Component.translatable(w.key());
    }
}
