package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Word;
import dev.acemagex.wicket.start.Memory;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * This half's answer to the doorway: what is chosen, how far it is, and the way on. {@link Beside} does the work.
 *
 * <p>A save always takes the game's own way first, with all its questions. A server can't let anybody wait unseen yet, so
 * the door in front of it opens at once, onto the game's own way in.
 */
public final class Choosing implements Beyond {

    /** With less free than this a world isn't opened beside the castle: the castle ends, and it opens with its loading screen. */
    private static final long A_WORLD_WANTS_MB = 3000;
    /** Below this the two are not kept open together any longer. */
    private static final long LEAST_MB = 900;
    /** Below this the picture in the doorway is drawn at half its size. */
    private static final long SHORT_MB = 1500;

    static final Choosing IT = new Choosing();
    /** A trial puts its own figure here. */
    private static LongSupplier freeMb = Memory::freeMb;

    private BooleanSupplier inCastle = () -> false;
    private State state = State.NOTHING;
    /** To be opened once the world before is closed. */
    private @Nullable Choice next;
    /** The game's own way of opening it runs, perhaps with a question on the screen. */
    private boolean asked;
    /** This one time the world opens as it always did. */
    private boolean ordinarily;
    private long free = Long.MAX_VALUE;
    private int ticks;
    private @Nullable Word word;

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
    public float fineness() {
        return free < SHORT_MB ? 0.5F : 1;
    }

    @Override
    public void choose(final Choice choice) {
        asked = false;
        ordinarily = false;
        next = choice;
        word = null;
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
    public void lookInto(final Runnable drawing) {
        if (Sessions.inBack()) throw new IllegalStateException("the world beside the castle is looked into already");
        if (view() != null) Sessions.in(Sessions.back, drawing);
    }

    @Override
    public void cross(final Step step) {
        if (Sessions.inBack()) throw new IllegalStateException("nobody crosses from within a look");
        if (state.stage() != Stage.READY || !inCastle()) return;
        final Choice c = state.choice();
        state = State.NOTHING;
        if (c instanceof Server s) {
            // ends the castle's session itself. Should the server refuse, the way back from there leads to the castle
            ConnectScreen.startConnecting(new TitleScreen(), Minecraft.getInstance(), ServerAddress.parseString(s.data().ip), s.data(), false, null);
        } else Beside.cross(step);
    }

    // ---------------------------------------------------------------- what Beside tells

    /** A world is about to open, chosen here or on one of the game's own screens. False: as it always did. */
    boolean mayOpen() {
        if (ordinarily) return false;
        free = freeMb.getAsLong();
        if (free >= A_WORLD_WANTS_MB) return true;
        Sessions.LOG.warn("Wicket: {} MB are free and a world beside the castle wants {}, so the castle ends and the world opens as it always did", free, A_WORLD_WANTS_MB);
        return false;
    }

    /** It opens beside the castle. */
    void opens(final String folder) {
        asked = false;
        next = null;
        if (!(state.choice() instanceof Save s) || !s.folder().equals(folder) || state.stage() != Stage.LOADING) state = new State(Stage.LOADING, new Save(folder), 0, text(Word.STARTING));
    }

    /** It ended by itself. */
    void lost() {
        if (state.stage() == Stage.LOADING && next == null || state.stage() == Stage.READY) fail(Word.LOST);
    }

    /** Once a tick, with the castle's values in the game's fields. */
    void tick() {
        final Choice c = state.choice();
        if (c == null) return;
        if (!inCastle()) {
            // it opened as it always did, or the castle is gone
            next = null;
            asked = false;
            ordinarily = false;
            state = State.NOTHING;
            return;
        }
        if (state.stage() == Stage.FAILED) return;
        if (next != null) {
            if (Sessions.back == null) begin();
            return;
        }
        if (asked) {
            // no question on the screen, no word of "no", and no world: the game has said why
            if (Minecraft.getInstance().screen == null) fail(Word.NOT_OPENED);
            return;
        }
        if (!(c instanceof Save) || Sessions.back == null) return;
        if (ticks++ % 20 == 0) free = freeMb.getAsLong();
        if (free < LEAST_MB) {
            Sessions.LOG.warn("Wicket: only {} MB are free with the castle and the world open, so the castle ends and the world opens as it always did", free);
            free = Long.MAX_VALUE;
            choose(c);
            ordinarily = true;
            return;
        }
        final Beside.Stage b = Beside.stage();
        final Stage s = b == Beside.Stage.READY ? Stage.READY : Stage.LOADING;
        final double p = Math.max(state.progress(), Beside.progress());
        final Word w = switch (b) {
            case JOINING -> Word.JOINING;
            case JOINED -> Word.LAND;
            case READY -> Word.READY;
            default -> Word.STARTING;
        };
        if (s != state.stage() || p != state.progress() || w != word) state = new State(s, c, p, text(w));
        word = w;
    }

    private void begin() {
        final Choice c = next;
        next = null;
        if (c instanceof Server) {
            state = new State(Stage.READY, c, 1, text(Word.SERVER));
            return;
        }
        asked = true;
        final Minecraft mc = Minecraft.getInstance();
        mc.createWorldOpenFlows().openWorld(((Save) c).folder(), () -> {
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
