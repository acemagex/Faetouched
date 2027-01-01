package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.engine.Bonus;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/** What a staff comes to for the player who looks at it [contract 3.8]: {@link Readings} works it out, by the same code that casts, and the workshop puts it into words. */
public final class StationView {

    private StationView() {
    }

    private static Map<ResourceLocation, BigDecimal> plain(final Map<ResourceLocation, BigDecimal> stats) {
        final Map<ResourceLocation, BigDecimal> out = new TreeMap<>();
        // Two ways of writing one number are one number: 5.0 and 5 must not count as a change.
        stats.forEach((k, v) -> out.put(k, new BigDecimal(v.stripTrailingZeros().toPlainString())));
        return Collections.unmodifiableMap(out);
    }

    /** A staff. {@code yours}: the one its viewer is attuned to. */
    public record Staff(boolean yours, Optional<ResourceLocation> frame, Optional<ResourceLocation> wood, Optional<ResourceLocation> enchantment, List<Face> faces, List<Reached> bonuses) {
        public Staff {
            faces = List.copyOf(faces);
            bonuses = List.copyOf(bonuses);
        }
    }

    /** A face as it works out: the tags and damage types after the glyph's, every stat as a cast would have it. */
    public record Face(Optional<ResourceLocation> spell, Optional<ResourceLocation> glyph, ResolvedSpell.Design design, List<ResourceLocation> tags, List<ResourceLocation> elements,
            Map<ResourceLocation, BigDecimal> stats) {
        public Face {
            tags = List.copyOf(tags);
            elements = List.copyOf(elements);
            stats = plain(stats);
        }
    }

    /** A bonus of the frame's or the wood's, and how many of the faces it reaches. {@code varies}: the file gives a rule for it and no number. */
    public record Reached(boolean wood, Bonus.Scope scope, Optional<ResourceLocation> of, ResourceLocation stat, double percent, double flat, boolean varies, int faces) {
    }

    /** What a gem would be on a face. {@code ELSEWHERE}: its spell is on another face already, so it cannot be set there. */
    public enum Would { WORKS, SLEEPS, PLAIN, ELSEWHERE }

    /** A gem that could be set, and what it would be on each face. */
    public record Considered(ResourceLocation spell, List<If> faces) {
        public Considered {
            faces = List.copyOf(faces);
        }
    }

    public record If(Would would, Map<ResourceLocation, BigDecimal> stats) {
        public If {
            stats = plain(stats);
        }
    }
}
