package dev.acemagex.stint.step;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * {@code stint:set_props}' and {@code stint:sound}'s {@code sounding} (0.15.0): the ideal places are hidden flaws, and a tap on the rock answers with
 * how far it landed from the nearest one no prop has taken, as a sound and a little dust. The answer is a band and nothing
 * finer, and it is all a client is ever sent: the places stay in the record's state on the server.
 */
public final class Sounding {

    private Sounding() {
    }

    public static final int MAX_BANDS = 12;
    private static final Set<String> KEYS = Set.of("bands", "clear", "every_ticks");
    private static final Set<String> BAND_KEYS = Set.of("within", "sound", "pitch", "dust", "runs", "open");
    private static final Set<String> CLEAR_KEYS = Set.of("sound", "pitch", "dust");

    /** An answer: heard within {@code within} blocks; {@code runs}: dust runs out of the face; {@code open}: only for a flaw whose own face is open. */
    public record Band(double within, ResourceLocation sound, float pitch, int dust, boolean runs, boolean open) { }

    /** The bands, nearest first, and what is heard beyond them all. */
    public record Settings(List<Band> bands, Band clear, int everyTicks) {
        public Settings {
            bands = List.copyOf(bands);
        }
    }

    /** The stand-in figures of the design page: hollow at a flaw, dull near it, ringing far from it. */
    public static final Settings DEFAULT = new Settings(List.of(
            new Band(0.2, VeinSounds.HOLLOW, 0.6F, 6, true, true),
            new Band(0.5, VeinSounds.HOLLOW, 0.8F, 4, false, true),
            new Band(1, VeinSounds.DULL, 0.7F, 3, false, false),
            new Band(1.75, VeinSounds.DULL, 0.9F, 2, false, false),
            new Band(2.5, VeinSounds.RING, 1F, 1, false, false)),
            new Band(Double.MAX_VALUE, VeinSounds.RING, 1.4F, 0, false, false), 6);

    static Settings read(final JsonElement e, final StepSettings in) {
        final String type = "sounding";
        if (!e.isJsonObject()) throw new IllegalArgumentException("\"sounding\" is an object ({} for its defaults)");
        final Json j = new Json(type, e.getAsJsonObject(), in.rules());
        j.only(KEYS);
        final List<Band> bands = new ArrayList<>();
        if (j.has("bands")) {
            final JsonElement list = e.getAsJsonObject().get("bands");
            if (!list.isJsonArray() || list.getAsJsonArray().isEmpty() || list.getAsJsonArray().size() > MAX_BANDS) {
                throw new IllegalArgumentException(type + ": \"bands\" is a list of 1 to " + MAX_BANDS);
            }
            for (final JsonElement b : list.getAsJsonArray()) {
                final JsonObject o = object(type, "bands", b);
                final Json k = new Json(type + " band", o, in.rules());
                k.only(BAND_KEYS);
                if (!k.has("within")) throw new IllegalArgumentException(type + ": a band names how near it is (\"within\")");
                final double within = k.number("within", 1, 0.01, 64);
                if (!bands.isEmpty() && within <= bands.get(bands.size() - 1).within()) throw new IllegalArgumentException(type + ": \"bands\" go outwards, each \"within\" above the last");
                bands.add(new Band(within, sound(k), (float) k.number("pitch", 1, 0.5, 2), k.integer("dust", 0, 0, 32), k.bool("runs", false), k.bool("open", false)));
            }
        } else {
            bands.addAll(DEFAULT.bands());
        }
        Band clear = DEFAULT.clear();
        if (j.has("clear")) {
            final Json k = new Json(type + " clear", object(type, "clear", e.getAsJsonObject().get("clear")), in.rules());
            k.only(CLEAR_KEYS);
            clear = new Band(Double.MAX_VALUE, sound(k), (float) k.number("pitch", 1, 0.5, 2), k.integer("dust", 0, 0, 32), false, false);
        }
        return new Settings(bands, clear, j.integer("every_ticks", DEFAULT.everyTicks(), 1, 100));
    }

    private static JsonObject object(final String type, final String key, final JsonElement e) {
        if (!e.isJsonObject()) throw new IllegalArgumentException(type + ": \"" + key + "\" takes objects");
        return e.getAsJsonObject();
    }

    private static ResourceLocation sound(final Json k) {
        return k.id("sound").orElseThrow(() -> new IllegalArgumentException("sounding: an answer names its \"sound\""));
    }

    /**
     * What a tap at {@code at} is answered: the first band its nearest free flaw lies within. A flaw whose own face is
     * covered answers no band kept for open ones, so the rock over it is dull and never hollow. No flaw left: clear.
     */
    static Band answer(final Settings s, final List<Anchor.Face> flaws, final List<Integer> taken, final Vec3 at, final Predicate<Anchor.Face> open) {
        Anchor.Face near = null;
        double d = Double.MAX_VALUE;
        for (int i = 0; i < flaws.size(); i++) {
            if (taken.contains(i)) continue;
            final double q = flaws.get(i).world().distanceTo(at);
            if (q < d) {
                d = q;
                near = flaws.get(i);
            }
        }
        if (near == null) return s.clear();
        for (final Band b : s.bands()) if (d <= b.within() && (!b.open() || open.test(near))) return b;
        return s.clear();
    }

    /** Where a tap is judged from: the middle of the cell it falls in, as a prop set there would stand, so the lowest note is a promise. */
    static Vec3 judged(final BlockPos pos, final net.minecraft.core.Direction face, final float u, final float v, final int grid) {
        final int[] c = VeinFaces.cellOf(u, v, grid);
        return VeinFaces.cell(pos, face, grid, c[0], c[1]).world();
    }

    /** When each player's last tap was answered, in the server's game time. */
    private static final Map<UUID, Long> LAST = new HashMap<>();

    /** Whether a tap comes too soon after the player's last; one answered is remembered. A time gone back (another world) is no wait. */
    static boolean tooSoon(final UUID player, final long now, final int every) {
        final Long last = LAST.get(player);
        if (last != null && now >= last && now - last < every) return true;
        LAST.put(player, now);
        return false;
    }

    /** A tap answered: played and shown to everyone near, from the server; false for one that gets no answer. */
    static boolean tap(final StepContext<?, ?> ctx, final Settings s, final int grid, final List<Anchor.Face> flaws, final List<Integer> taken, final SetProps.Place p) {
        final ServerPlayer player = ctx.player().orElse(null);
        if (player == null || !(p.u() >= 0 && p.u() <= 1 && p.v() >= 0 && p.v() <= 1)) return false;
        final Set<BlockPos> members = new java.util.HashSet<>(VeinFaces.members(ctx));
        final Predicate<BlockPos> full = VeinFaces.full(ctx.level());
        if (!members.contains(p.pos()) || !VeinFaces.exposed(members, full, p.pos(), p.face())) return false;
        if (tooSoon(player.getUUID(), ctx.now(), s.everyTicks())) return false;
        ctx.touch();
        final Vec3 at = new Anchor.Face(p.pos(), p.face(), p.u(), p.v()).world();
        final Band b = answer(s, flaws, taken, judged(p.pos(), p.face(), p.u(), p.v(), grid), f -> VeinFaces.exposed(members, full, f.pos(), f.face()));
        final Vec3 out = at.add(p.face().getStepX() * 0.05, p.face().getStepY() * 0.05, p.face().getStepZ() * 0.05);
        BuiltInRegistries.SOUND_EVENT.getOptional(b.sound()).ifPresent(snd -> ctx.level().playSound(null, at.x, at.y, at.z, snd, SoundSource.BLOCKS, 1F, b.pitch()));
        final BlockState rock = ctx.level().getBlockState(p.pos());
        if (b.dust() == 0) ctx.level().sendParticles(ParticleTypes.CRIT, out.x, out.y, out.z, 1, 0, 0, 0, 0.1);
        else ctx.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, rock), out.x, out.y, out.z, b.dust(), 0.03, 0.03, 0.03, 0.02);
        if (b.runs()) ctx.level().sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, rock), out.x, out.y, out.z, b.dust(), 0.06, 0.02, 0.06, 0);
        if (dev.acemagex.stint.Stint.TEST) TEST_HEARD.add(ctx.record().identity().asKey() + " " + b.sound() + " " + b.pitch());
        return true;
    }

    /** Test only: the answers given, "<identity key> <sound> <pitch>"; filled only under the test switch. */
    public static final List<String> TEST_HEARD = java.util.Collections.synchronizedList(new ArrayList<>());

    /** The settings a file gives, or none. */
    static Optional<Settings> of(final StepSettings in) {
        return in.json().has("sounding") ? Optional.of(read(in.json().get("sounding"), in)) : Optional.empty();
    }
}
