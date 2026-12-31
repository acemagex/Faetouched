package dev.acemagex.wicket.door;

import java.util.Set;

/** Which messages may go between the game and a world whose player still stands in the castle. Names only, so plain tests cover it. */
public final class Passes {

    /** What keeps the line alive and the land coming. None of it is an act of the player's. */
    private static final Set<String> OUT = Set.of("ServerboundAcceptTeleportationPacket", "ServerboundChunkBatchReceivedPacket", "ServerboundKeepAlivePacket", "ServerboundPongPacket",
            "ServerboundClientInformationPacket", "ServerboundConfigurationAcknowledgedPacket", "ServerboundFinishConfigurationPacket", "ServerboundResourcePackPacket", "ServerboundCookieResponsePacket");
    private static final Set<String> OUT_MODS = Set.of("minecraft", "c", "neoforge");
    /** What the game, the loader and Immersive Portals need to show the world at all. */
    private static final Set<String> IN_MODS = Set.of("minecraft", "c", "neoforge", "imm_ptl", "iportal", "q_misc_util", "i");
    /** ModernFix lets a world of one's own stand still until the game has heard this one, and it would be a still picture in the doorway. */
    private static final Set<String> IN = Set.of("modernfix:mark_client_load_finished");

    private Passes() {
    }

    /** One of the game's own messages, by the simple name of its outermost class. */
    public static boolean out(final String packet) {
        return OUT.contains(packet);
    }

    /** A mod's message to the world, by the first half of its name. The others wait until the player is there. */
    public static boolean outOfMod(final String namespace) {
        return OUT_MODS.contains(namespace);
    }

    /** A message to a mod in the game, by its two halves. The others wait: mods know one session and take whatever they hear for that one. */
    public static boolean inToMod(final String namespace, final String path) {
        return IN_MODS.contains(namespace) || IN.contains(namespace + ":" + path);
    }

    /** {@code ServerboundMovePlayerPacket.Pos} is one of {@code ServerboundMovePlayerPacket}. */
    public static String name(final Class<?> packet) {
        Class<?> c = packet;
        while (c.getEnclosingClass() != null) c = c.getEnclosingClass();
        return c.getSimpleName();
    }
}
