package dev.acemagex.heddle.api.client;

import com.mojang.serialization.DataResult;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Spell files as this client plays them, for an editor that makes them: what it warns of is then what a cast would be refused
 * for, and what it shows is what a cast is given. A project is meant as Photon's editor saves one (suite/heddle/docs/spell-files.md).
 * Without Photon every project is refused. Implemented by Heddle only. Client thread only.
 *
 * <p>Since 0.29.0.
 */
public interface SpellFiles {

    /** How a spell file's name ends. */
    String ENDING = ".spellfx";
    /** The folder of a namespace's assets that spell files lie in, at any depth. */
    String FOLDER = "heddle_effects";

    /** A spell file's text as the project it holds, or why it is none. */
    DataResult<CompoundTag> parse(String text);

    /** Why a cast of this project would show the plain mark, in words for its maker; empty where it plays. It makes every moment ready once. */
    Optional<String> refusal(CompoundTag project);

    /**
     * What this client's Photon can't read of a saved project, and would leave out without a word: an editor that opened it and
     * saved it would lose that. Empty where it reads all. Only an editor that gave Photon the elements of spell files can ask.
     */
    Optional<String> unread(CompoundTag project);

    /**
     * Puts a cast's colours in place of every spell colour below {@code tag}, each as the gradient of Photon's own that the cast
     * is given.
     *
     * @param gem  0 for none, as in a cast
     * @param wood 0 for none
     * @return how many there were
     */
    int colour(Tag tag, int gem, int wood);

    /** The assets folders that saved files are read from while the game runs, the first one first; the client's {@code live_effect_folders}. */
    List<Path> folders();

    /** Reads saved files at once from here on, until the game is closed or the player says {@code /heddle effects live off}. */
    void readLive();
}
