package net.faetouched.fixes.fix.immersiveportals;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.server.level.ServerLevel;

/** Unium's package-private note of what one player's client shows ({@code Previews$Seen}). */
public interface PreviewsSeenDuck {

    ServerLevel faetouched_fixes$level();

    /** Chunks shown as far land, each with its highest block. */
    Long2IntOpenHashMap faetouched_fixes$shown();
}
