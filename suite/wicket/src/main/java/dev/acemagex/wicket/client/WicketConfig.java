package dev.acemagex.wicket.client;

import dev.acemagex.wicket.room.Building;
import dev.acemagex.wicket.start.Launch;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** What a player may choose, in {@code wicket-client.toml}. */
final class WicketConfig {

    /** The way from the waking picture into the castle. */
    enum Flight { LONG, SHORT, NONE }

    /** What becomes of the castle's server while the player is in a world. */
    enum Keep { AUTOMATIC, ALWAYS, NEVER }

    static final ModConfigSpec SPEC;
    /** The switch: off as shipped. Off, Wicket starts nothing, looks at nothing and shows nothing. */
    static final ModConfigSpec.BooleanValue CASTLE;
    /** Which castle, by its name. Read once: the picture, the castle and its building world must be of the same one. */
    static final ModConfigSpec.ConfigValue<String> WHICH;
    static final ModConfigSpec.EnumValue<Flight> FLIGHT;
    static final ModConfigSpec.BooleanValue NIGHT;
    static final ModConfigSpec.EnumValue<Keep> KEEP;
    static final ModConfigSpec.BooleanValue READ_APART;
    static final ModConfigSpec.IntValue HEAP_MB;
    static final ModConfigSpec.IntValue FREE_MB;
    static final ModConfigSpec.ConfigValue<List<? extends String>> FOLDERS;
    static final ModConfigSpec.ConfigValue<List<? extends String>> NEVER;
    static final ModConfigSpec.ConfigValue<List<? extends String>> LEAVE_OUT;
    static final ModConfigSpec.ConfigValue<List<? extends String>> BRING;
    static final ModConfigSpec.ConfigValue<List<? extends String>> JAVA;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        CASTLE = b.comment("Whether the game begins in a castle instead of the title menu. The castle is a small server of its own on this computer, which rests or ends when you open a world.").define("castle", false);
        WHICH = b.comment("Which castle it is: the name of a file in config/wicket/castles without its .zip. Empty: your own, config/wicket/castle.zip, or Wicket's if you have none. It counts from the next start of the game on.")
                .gameRestart().define("which", "", o -> o instanceof String s && (s.isEmpty() || Building.isName(s)));
        FLIGHT = b.comment("How you come into the castle. LONG: over the lake and through the gate when the game starts, and from before the gate after a world. SHORT: always from before the gate. NONE: you stand in the hall at once.").defineEnum("flight", Flight.LONG);
        NIGHT = b.comment("Whether the castle has the night of its picture, if it brings one: the sky all around, and its blue light. Off: the night of every other world. No world of yours is changed by either.").define("night", true);
        KEEP = b.comment("Whether the castle's server waits, asleep, while you are in a world, so that the way back is quick. AUTOMATIC: as long as the computer has memory to spare. Otherwise it ends, and starts anew when you come back.").defineEnum("keep", Keep.AUTOMATIC);
        READ_APART = b.comment("Whether the data of a world you choose in the castle is read beside the game, so that the castle goes on without a stop. Off: the game reads it itself, as for any other world, and the picture stands still twice for about a second. Turn it off if a world opens well from the list of worlds and not from the castle.").define("read_apart", true);
        HEAP_MB = b.comment("The memory the castle's server may use for its world and mods, in MB. It takes about 1200 more for itself.").defineInRange("heap_mb", 2560, 512, 16384);
        FREE_MB = b.comment("The castle starts only if this much memory is free, in MB.").defineInRange("free_mb", 4500, 0, 65536);
        FOLDERS = names(b.comment("Folders the castle gets a copy of, from the game's folder: what the mods read as they start. With /* at the end, only the files right in it."), "folders", List.of("config", "defaultconfigs", "kubejs", "ldlib2", "trees", "local/*"));
        NEVER = names(b.comment("Files and folders it never gets: what holds a password or a key, and what is large and of no use to it."), "never_copy",
                List.of("kubejs/config/web_server.json", "config/resourceful-config-web.json", "kubejs/exported", "kubejs/probe", "config/jei/world", "config/juxtui/panoramas", "config/spark/tmp", "config/spark/tmp-client"));
        LEAVE_OUT = names(b.comment("IDs of mods the castle does without, if one of them stops it."), "leave_out", List.of());
        BRING = names(b.comment("IDs of mods it gets although they are marked as for the player's side alone, or have nothing to do in it."), "bring", List.of());
        // on a server Unium takes the chunks over from C2ME, which this pack rules out on every server of its own
        JAVA = names(b.comment("Java properties the castle's server starts with, as name=value: for mods that want one on a server."), "java_properties", List.of("unium.leadOnServer=false"));
        SPEC = b.build();
    }

    private WicketConfig() {
    }

    private static ModConfigSpec.ConfigValue<List<? extends String>> names(final ModConfigSpec.Builder b, final String key, final List<String> of) {
        return b.defineListAllowEmpty(key, of, () -> "", o -> o instanceof String);
    }

    /** What the castle's server starts with: the player's own properties, then ours. */
    static List<String> properties() {
        final List<String> all = new ArrayList<>(JAVA.get());
        // an empty one too: the player's own properties could hold another
        all.add(Launch.NAME + "=" + WHICH.get());
        return all;
    }

    static boolean on() {
        return SPEC.isLoaded() && CASTLE.get();
    }

    /** Whether the castle may have a night of its own. */
    static boolean night() {
        return !SPEC.isLoaded() || NIGHT.get();
    }

    /** "Play without the castle": the switch itself, so there is one place to change one's mind. */
    static void off() {
        CASTLE.set(false);
        CASTLE.save();
    }
}
