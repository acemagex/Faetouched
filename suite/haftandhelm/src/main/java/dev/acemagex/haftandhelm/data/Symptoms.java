package dev.acemagex.haftandhelm.data;

import dev.acemagex.haftandhelm.wear.Wear;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;

/**
 * What a part in one state does to the tool it is on.
 *
 * @param miningSpeed how fast it mines, against a sound one's 1
 * @param damage how hard it hits, against a sound one's 1
 * @param works whether the tool is of any use: without its head it digs and hits as an empty hand
 * @param rattle a sound at each use
 * @param slips how it may come loose at a use
 * @param flies what is seen to fly off as this state begins
 * @param sound a sound as this state begins
 */
public record Symptoms(double miningSpeed, double damage, boolean works, Optional<ResourceLocation> rattle, Optional<Slip> slips,
        Optional<Flight> flies, Optional<ResourceLocation> sound) {

    /** @param chance at each use, 0 to 1
     * @param to the later state it goes to at once */
    public record Slip(double chance, String to) { }

    /** @param piece the place whose piece is seen to fly, where the tool was put together from pieces and has one there
     * @param shows the item that is seen to fly from any other tool
     * @param backTo the earlier state the part is in once its owner has it back */
    public record Flight(Optional<String> piece, ResourceLocation shows, String backTo) { }

    public static final Symptoms NONE = new Symptoms(1, 1, true, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

    /** What a whole tool can still do: each part's share, together. */
    public record Whole(double miningSpeed, double damage, boolean works) {
        public static final Whole SOUND = new Whole(1, 1, true);
    }

    /** The places whose pieces have flown off a tool that was put together, and are not on it until they are put back. */
    public static Set<String> gone(final Tool tool, final Wear wear) {
        return tool.parts().keySet().stream().flatMap(place -> wear.state(tool, place).symptoms().flies().stream()).flatMap(f -> f.piece().stream()).collect(Collectors.toUnmodifiableSet());
    }

    public static Whole of(final Tool tool, final Wear wear) {
        double speed = 1;
        double damage = 1;
        boolean works = true;
        for (final Map.Entry<String, Part> e : tool.parts().entrySet()) {
            final Symptoms s = wear.state(tool, e.getKey()).symptoms();
            speed *= s.miningSpeed();
            damage *= s.damage();
            works &= s.works();
        }
        return new Whole(speed, damage, works);
    }
}
