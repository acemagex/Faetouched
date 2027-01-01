package dev.acemagex.wicket.client.door;

import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What lies beyond the castle's doorway, and all that the two halves of the door know of each other: {@code client.door} opens
 * a world beside the castle, keeps it alive and changes places with it; {@code client.doorway} shows it, says what is chosen
 * and when somebody steps through. Everything here belongs to the game's own thread. Nobody is called back: the doorway asks.
 */
public interface Beyond {

    /** What the player may choose. */
    sealed interface Choice {
    }

    /** One of their own worlds, by its folder's name among the saves. */
    record Save(String folder) implements Choice {
    }

    /** A server of their list. */
    record Server(ServerData data) implements Choice {
    }

    /** How it stands with what was chosen. What the other session does behind it, such as closing the world before, is not told. */
    enum Stage {
        /** Nothing is chosen, or it was given up: by the player here, or with "no" on one of the game's own questions. */
        NOTHING,
        /** On its way. */
        LOADING,
        /**
         * One may step through. Behind it lies the land about the arrival, all there and drawn; or, without a {@link #view()},
         * the game's own way in, as for a server that can't let anybody wait unseen.
         */
        READY,
        /** It didn't come, or it was lost. Stays until something else is chosen or {@link #cancel} is called. */
        FAILED
    }

    /**
     * @param choice   null with {@link Stage#NOTHING}. A world opened through the game's own screens, a new one for instance,
     *                 turns up here too
     * @param progress how far it is, 0 to 1, and never less than before for the same choice
     * @param line     what is being done now, or why it failed: one short line, may be empty
     */
    record State(Stage stage, @Nullable Choice choice, double progress, Component line) {

        public static final State NOTHING = new State(Stage.NOTHING, null, 0, Component.empty());
    }

    /**
     * The other world and the player who waits in it. Their place and the way they face are the arrival, also where something
     * carries them along: between two ticks they are seen on their way from the last place to this one.
     *
     * @param still nothing of that world is ticked now
     * @param at    with {@code still}, the moment between its last two ticks at which it stands, 0 to 1. With that of the last
     *              picture drawn in that world, the door shows the very same
     */
    record View(ClientLevel level, LocalPlayer player, boolean still, float at) {

        /** One that goes on. */
        public View(final ClientLevel level, final LocalPlayer player) {
            this(level, player, false, 1);
        }
    }

    /** How it stands with a world that the player has just come out of by this door. */
    enum Left {
        /** There is none. */
        NO,
        /** Its land lies behind the open door, and one steps through only while {@link #mayStepBack} says so. The state is {@link Stage#READY} with this world as its choice. */
        OPEN,
        /** The same, and the land fades. */
        FADES
    }

    /** Whether the player is in the castle. Anywhere else nothing of the doorway is drawn. */
    boolean inCastle();

    /** Why there is no way through in this run of the game, in one line; null if there is one. What is chosen then opens as it always did. */
    @Nullable Component noWay();

    /** Asked once a tick. */
    State state();

    /** Null until the other world has both a land and its player, and from the moment on that it closes. Not to be kept beyond a picture. */
    @Nullable View view();

    /** Asked before each picture, so that the door is open in the first one. */
    default Left left() {
        return Left.NO;
    }

    /**
     * Whether the player may step back into the world they came out of. Counts only while it is {@link Left#OPEN}: then {@link #cross}
     * is called as with any world that is {@link Stage#READY}.
     */
    default boolean mayStepBack() {
        return false;
    }

    /**
     * Told before each picture while it is {@link Left#OPEN}, so that the land needn't fade before somebody who is on their way in.
     *
     * @param near within {@link dev.acemagex.wicket.doorway.Doorway#NEAR} of the opening
     */
    default void nearTheDoor(final boolean near) {
    }

    /** Nothing is seen any more of the land that was {@link #left}, and it may go. Called once, just before a picture is drawn. */
    default void faded() {
    }

    /** Allowed at any time. What was chosen before is closed first, and that is a part of this one's {@link Stage#LOADING}. */
    void choose(Choice choice);

    /** Allowed at any time, and never waits. The state is {@link Stage#NOTHING} from now on, however long the closing takes. */
    void cancel();

    /**
     * Whether nothing lies behind the doorway any more: no world is open or closing there, and none is being read. After {@link #cancel}
     * that takes some ticks. Whoever has the game read a new world's data waits for it.
     */
    boolean closed();

    /**
     * Does something with the other world's values in the game's fields, and puts the castle's back whatever happens. Not from
     * within itself, and only with a {@link #view()}. Render targets, the shaders' state and the pose are the caller's to put
     * back. While it is {@link Stage#LOADING} the doorway draws one picture of the other world for each of the game's, also when
     * nobody looks at it, since the game builds the land only where it draws.
     */
    void lookInto(Runnable drawing);

    /** The share of the window's width and height that the picture beyond is drawn at, 0.25 to 1: as the player chose it, and less where the computer is short of memory. */
    float fineness();

    /**
     * Asks for the crossing. Called just before a picture is drawn, and only while it is {@link Stage#READY}. It happens at once
     * or with the next tick at the latest, never in the middle of a picture: mods are told that the castle is over, the two
     * change places, {@code step} is taken, and mods are told of the world. {@link #inCastle()} is false from then on. Without a
     * {@link #view()} no step is taken: the castle ends, and the game's own screens lead on.
     */
    void cross(Step step);

    /** Puts the one who waits where the one who walks comes through. Called with the new world's values in the game's fields. */
    @FunctionalInterface
    interface Step {
        void take(LocalPlayer walks, LocalPlayer waits);
    }

    // ---------------------------------------------------------------- the other way round: in a world that somebody came into by their door

    /**
     * A castle's door that stands free in the world the player is in, where somebody came out of it. To look at only: it is no
     * block, and for anybody but its owner there is nothing behind it.
     *
     * @param id    the same for as long as it stands
     * @param sill  the middle of its threshold, at the moment of the picture
     * @param yaw   the way one looks who comes out of it
     * @param own   the player came by it
     * @param goes  it is on its way out, and nobody goes through any more
     * @param since when it came, by {@link net.minecraft.Util#getNanos}, or began to go
     */
    record Standing(int id, Vec3 sill, float yaw, boolean own, boolean goes, long since) {
    }

    /**
     * Asked just before each picture of a world. One that {@link Standing#goes} stays in the list for three seconds more: so long
     * it may take until it has vanished.
     *
     * @param part how far the picture is between two ticks
     */
    default List<Standing> standing(final float part) {
        return List.of();
    }

    /** The castle behind the player's own door, for {@link #lookInto}, and who waits in it. Null once it is closed, or while they are in it. */
    @Nullable default View castle() {
        return null;
    }

    /** Whether the player may walk back into the castle now. */
    default boolean mayGoBack() {
        return false;
    }

    /**
     * As {@link #cross}, the other way round: {@link #inCastle()} is true from then on, and the state is {@link Stage#READY} with the
     * world they came from, whose land is seen through the castle's door without a break.
     */
    default void goBack(final Step step) {
    }
}
