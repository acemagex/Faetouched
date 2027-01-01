package dev.acemagex.wicket.doorway;

/**
 * What a new world shall be like. The player may pick before the game has read what a new world needs, so what is picked by hand
 * is told apart from what the game, or another mod, begins with. The rules are the game's own: a hardcore world is hard and
 * allows no commands, and a creative one allows them unless the player says no.
 */
public final class Wish {

    public enum Mode { SURVIVAL, CREATIVE, HARDCORE }

    public enum Difficulty { PEACEFUL, EASY, NORMAL, HARD }

    private Mode mode = Mode.SURVIVAL;
    private Difficulty difficulty = Difficulty.NORMAL;
    private boolean modePicked, difficultyPicked, commandsPicked;
    /** Null: as the mode has it. */
    private Boolean commands;

    /** What the game's own page for a new world says before anybody touches it. */
    public void usual(final Mode mode, final Difficulty difficulty, final boolean commands) {
        if (!commandsPicked) this.commands = commands == (mode == Mode.CREATIVE) ? null : commands;
        if (!modePicked) this.mode = mode;
        if (!difficultyPicked) this.difficulty = difficulty;
    }

    public Mode mode() {
        return mode;
    }

    public Difficulty difficulty() {
        return mode == Mode.HARDCORE ? Difficulty.HARD : difficulty;
    }

    public boolean commands() {
        return mode != Mode.HARDCORE && (commands == null ? mode == Mode.CREATIVE : commands);
    }

    /** Null if nobody has picked it: then it goes on changing with the mode. */
    public Boolean commandsPicked() {
        return commandsPicked ? commands : null;
    }

    /** Whether the difficulty and the commands are still the player's to pick. */
    public boolean free() {
        return mode != Mode.HARDCORE;
    }

    public void nextMode() {
        modePicked = true;
        mode = next(mode, Mode.values());
    }

    /** False: this world has only one. */
    public boolean nextDifficulty() {
        if (!free()) return false;
        difficultyPicked = true;
        difficulty = next(difficulty, Difficulty.values());
        return true;
    }

    /** False: this world allows none. */
    public boolean turnCommands() {
        if (!free()) return false;
        commands = !commands();
        commandsPicked = true;
        return true;
    }

    private static <T extends Enum<T>> T next(final T now, final T[] all) {
        return all[(now.ordinal() + 1) % all.length];
    }
}
