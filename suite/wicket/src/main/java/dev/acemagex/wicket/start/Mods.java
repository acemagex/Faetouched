package dev.acemagex.wicket.start;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Which of the player's mods the castle's server gets. Some are for the player's side alone and stop a server that loads them. */
public final class Mods {

    /** Without Wicket itself nobody takes the game's numbers and nobody says that the castle stands. */
    private static final String SELF = "wicket";
    private static final Pattern FILE = Pattern.compile("(?m)^filename\\s*=\\s*['\"](.+?)['\"]\\s*$"), SIDE = Pattern.compile("(?m)^side\\s*=\\s*['\"](.*?)['\"]\\s*$");

    /** One jar: the mods in it, those they need on a server, and whether its own file asks for the player's side alone. */
    public record Jar(String file, Set<String> ids, Set<String> needs, boolean clientOnly) {
    }

    private Mods() {
    }

    /**
     * @param markedClient the files that a launcher's records mark as for the player's side
     * @param registered   the mods that registered something a server numbers: the castle must know every one of those names
     * @param leaveOut     mods the player leaves out, whatever else speaks for them
     * @param bring        mods the player brings, whatever speaks against them
     */
    public static List<String> chosen(final Collection<Jar> jars, final Set<String> markedClient, final Set<String> registered, final Collection<String> leaveOut, final Collection<String> bring) {
        final Map<String, Jar> byId = new HashMap<>();
        for (final Jar j : jars) for (final String id : j.ids()) byId.put(id, j);
        final Set<Jar> in = new HashSet<>();
        final List<Jar> open = new ArrayList<>();
        for (final Jar j : jars) {
            final boolean client = j.clientOnly() || markedClient.contains(j.file());
            final boolean wanted = !any(j, leaveOut) && (!client || any(j, bring) || any(j, registered));
            if ((wanted || j.ids().contains(SELF)) && in.add(j)) open.add(j);
        }
        // what a mod in the castle needs comes along
        while (!open.isEmpty()) for (final String id : open.remove(open.size() - 1).needs()) {
            final Jar j = byId.get(id);
            if (j != null && !any(j, leaveOut) && in.add(j)) open.add(j);
        }
        return jars.stream().filter(in::contains).map(Jar::file).toList();
    }

    private static boolean any(final Jar j, final Collection<String> ids) {
        return j.ids().stream().anyMatch(ids::contains);
    }

    /** The file a launcher's record (packwiz's form, as Prism writes it) marks as for the player's side alone, or null. */
    public static String clientFile(final String record) {
        final Matcher f = FILE.matcher(record), s = SIDE.matcher(record);
        return f.find() && s.find() && s.group(1).equals("client") ? f.group(1) : null;
    }
}
