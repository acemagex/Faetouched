package dev.acemagex.heddle.client.effect;

import dev.acemagex.heddle.client.effect.MomentRun.Place;
import dev.acemagex.heddle.effect.EffectMoment;
import dev.acemagex.heddle.effect.LayeredEffect;
import dev.acemagex.heddle.effect.Showing;
import dev.acemagex.heddle.effect.SpellFile;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * One effect shown over and over before the player while its file is worked on: a spell from its charge to its fade, flying
 * across the view, with what it costs above the hotbar. Begun anew the moment its file is saved. Client thread only. Internal.
 */
public final class Preview {

    /** How a Photon layer starts at a place. */
    public interface PhotonAt extends BiFunction<Vec3, Float, MomentRun.Photon> { }

    private static final Showing NOTHING = new Showing(Map.of(), 40);
    private static final double AWAY = 6;
    private static final double ACROSS = 8;
    /** From the eye to just over the ground, where a zone lies. */
    private static final double DOWN = 1.55;
    private static final int LINE_EVERY = 10;
    /** How long a spell file's moment is watched that says no length, in ticks. */
    private static final int REST = 40;

    private final LayeredEffects effects;
    private final PhotonAt photon;
    private final EffectBudget.Meter meter = new EffectBudget.Meter();
    private @Nullable ResourceLocation id;
    private int gem;
    private int wood;
    private Vec3 from = Vec3.ZERO;
    private Vector3f way = new Vector3f(1, 0, 0);
    private int age;
    private int frames;
    private int ticks;
    private @Nullable String refused;
    private final List<MomentRun> runs = new ArrayList<>();
    private Showing showing = NOTHING;

    public Preview(final LayeredEffects effects, final PhotonAt photon) {
        this.effects = effects;
        this.photon = photon;
    }

    public @Nullable ResourceLocation id() {
        return id;
    }

    /** Shows an effect six blocks before the player, over and over; a spell's moment by itself when the ID names one. */
    public void show(final ResourceLocation effect, final int newGem, final int newWood) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        stop();
        final Vec3 look = mc.player.getLookAngle();
        final Vec3 flat = new Vec3(look.x, 0, look.z);
        final Vec3 ahead = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        final Vec3 right = ahead.cross(new Vec3(0, 1, 0));
        id = effect;
        gem = newGem;
        wood = newWood;
        way = right.toVector3f();
        from = mc.player.getEyePosition().add(ahead.scale(AWAY)).subtract(right.scale(ACROSS / 2));
        again();
    }

    /** From the start, with the files as they are now. */
    public void again() {
        runs.forEach(MomentRun::replace);
        runs.clear();
        meter.clear();   // what the last form had at most says nothing of this one
        refused = null;
        age = -1;
        plan();
    }

    /** Its file was refused: said in place of its cost, while the last good form goes on. Another file's refusal is not its own. */
    public void refused(final ResourceLocation file, final String why) {
        if (id != null && (file.equals(id) || EffectMoment.split(id).filter(p -> file.equals(p.file())).isPresent())) refused = why;
    }

    public void stop() {
        runs.forEach(MomentRun::replace);
        runs.clear();
        id = null;
    }

    private void plan() {
        showing = NOTHING;
        if (id == null) return;
        final ResourceLocation name = name();
        final Optional<EffectMoment> only = name.equals(id) ? Optional.empty() : EffectMoment.split(id).map(EffectMoment.Part::moment);
        if (effects.spells().has(name)) {
            // one that can't be played shows the mark at every moment
            final Set<EffectMoment> has = effects.moments(effects.spells().why(name).isPresent() ? LayeredEffects.MARK : name);
            final SpellFile file = effects.spells().files().get(name);
            final int rest = file == null ? REST : file.parts().values().stream().mapToInt(p -> p.length() > 0 ? p.length() : REST).max().orElse(REST);
            showing = only.map(m -> Showing.of(m, rest)).orElseGet(() -> Showing.of(has, rest));
            return;
        }
        final LayeredEffect file = effects.files().get(name);
        if (file != null) showing = only.map(m -> Showing.of(file, m)).orElseGet(() -> Showing.of(file));
    }

    /** The file shown: the ID itself, or its moment's. */
    private ResourceLocation name() {
        return effects.files().containsKey(id) || effects.spells().has(id) ? id : EffectMoment.split(id).map(EffectMoment.Part::file).orElse(id);
    }

    /** Each client tick. */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (id == null || mc.isPaused()) return;
        if (mc.level == null || mc.player == null) {
            stop();
            return;
        }
        if (!mc.level.tickRateManager().runsNormally()) return;
        if (mc.player.getEyePosition().distanceTo(from) > 64) {
            say("The preview of " + id + " is over: you walked away from it");
            stop();
            return;
        }
        if (++age > showing.ends()) age = 0;
        effects.counted(meter, () -> {
            if (showing.begins().isEmpty()) {
                if (age == 0) begin(id, 0, () -> place(ACROSS / 2, way));
            } else {
                showing.begins().forEach((m, at) -> {
                    if (age == at) begin(m.in(name()), Showing.lasts(m), where(m));
                });
            }
        });
        meter.most = Math.max(meter.most, sprites());
        if (++ticks >= LINE_EVERY) {
            line();
            meter.tickNanos = 0;
            meter.drawNanos = 0;
            ticks = 0;
            frames = 0;
        }
    }

    public void frame() {
        frames++;
    }

    private int sprites() {
        return effects.sprites(meter);
    }

    private void begin(final ResourceLocation effect, final int lasts, final Supplier<Optional<Place>> where) {
        runs.removeIf(r -> r.over() && r.clouds.isEmpty() && r.faded);
        final Vec3 at = where.get().map(Place::at).orElse(from);
        effects.begin(effect, lasts, 1, gem, wood, where, photon.apply(at, 1F)).ifPresent(runs::add);
    }

    private Supplier<Optional<Place>> where(final EffectMoment m) {
        final int began = age;
        return switch (m) {
            case CHARGE, RELEASE -> () -> place(0, way);
            case FLIGHT -> () -> place(Math.min(1, (age - began) / (double) Showing.FLIGHT) * ACROSS, way);
            // what lands throws back the way it came, and what lies there lies flat
            case IMPACT, FADE -> () -> place(ACROSS, new Vector3f(way).negate());
            case LINGER -> () -> place(ACROSS, new Vector3f(0, 1, 0)).map(p -> new Place(p.at().add(0, -DOWN, 0), p.way(), p.to()));
        };
    }

    private Optional<Place> place(final double along, final Vector3f facing) {
        return Optional.of(new Place(from.add(way.x * along, way.y * along, way.z * along), facing, Optional.empty()));
    }

    /** What it costs, where the eye already is. */
    private void line() {
        if (refused != null) {
            say("Not read: " + refused);
            return;
        }
        final ResourceLocation name = name();
        if (effects.spells().has(name)) {
            say(effects.spells().why(name).map(why -> "The plain mark, since " + name + " can't be played: " + why)
                    .orElseGet(() -> String.format(Locale.ROOT, "%s: %d sprites, %d at most", id, sprites(), meter.most)));
            return;
        }
        if (!effects.files().containsKey(name)) {
            say("There is no effect " + id);
            return;
        }
        final double draw = frames == 0 ? 0 : meter.drawNanos / 1.0E6 / frames;
        say(String.format(Locale.ROOT, "%s: %d sprites, %d at most, %.3f ms a frame, %.3f ms a tick; all effects %d of %d", id, sprites(), meter.most, draw,
                meter.tickNanos / 1.0E6 / LINE_EVERY, effects.live(), effects.cap()));
    }

    private static void say(final String text) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), true);
    }
}
