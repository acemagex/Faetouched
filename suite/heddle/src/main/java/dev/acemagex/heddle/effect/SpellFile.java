package dev.acemagex.heddle.effect;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.effect.Reading.Refused;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import org.jetbrains.annotations.Nullable;

/**
 * One spell's effects in one file: a project saved by Photon's editor as text, in which every object lies under a "Spell moment"
 * and a colour may be a "Spell colour". Taken apart here into an effect of Photon's own for each moment, or refused with the
 * reason. It goes by the file's shape alone, and names no class of Photon's. Pure. Internal.
 */
public final class SpellFile {

    /** How such a file's name ends; a layered file's ends in {@code .json}. */
    public static final String ENDING = ".spellfx";
    /** The most particles of a moment whose file names no number. */
    public static final int MOST = 200;

    static final String MOMENT = "spell_moment";
    private static final String PARTICLES = "particle_emitter";
    /** What Photon lets an emitter have whose file says nothing. */
    private static final int PHOTONS_MOST = 2000;
    private static final String TOP = "00000000-0000-0000-0000-000000000000";
    /** The tracks that move an object, and so do nothing without one. */
    private static final Set<String> OF_AN_OBJECT = Set.of("activator", "animation", "speed", "control");

    /** One moment of a spell. Its effect is kept packed: it is needed only when a new pair of colours is played. */
    public static final class Part {
        private final byte[] packed;
        private final int most;
        private final int length;

        private Part(final CompoundTag fx, final int most, final int length) {
            this.packed = pack(fx);
            this.most = most;
            this.length = length;
        }

        /** The effect, as Photon reads one, but for its spell colours ({@link SpellColour#bind}); a new copy each time. */
        public CompoundTag fx() {
            try {
                return NbtIo.readCompressed(new ByteArrayInputStream(packed), NbtAccounter.unlimitedHeap());
            } catch (final IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        /**
         * The effect as {@link #fx()} gives it, to be stretched between two points. Photon by default draws a sprite out as it
         * stretches its emitter, upwards on the screen whichever way the line runs; so here only where sprites begin is stretched.
         */
        public CompoundTag line() {
            final CompoundTag fx = fx();
            for (final Tag t : fx.getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND)) {
                final CompoundTag config = ((CompoundTag) t).getCompound("data").getCompound("config");
                if (config.getString("scalingMode").equals("Hierarchy")) config.putString("scalingMode", "Shape");
            }
            return fx;
        }

        /** The most particles it may show at once, all its emitters together. */
        public int most() {
            return most;
        }

        /** How many ticks it was made for; 0 where the file says none, and its longest emitter then says it. */
        public int length() {
            return length;
        }

        private static byte[] pack(final CompoundTag tag) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            try {
                NbtIo.writeCompressed(tag, out);
            } catch (final IOException e) {
                throw new UncheckedIOException(e);
            }
            return out.toByteArray();
        }
    }

    /** An object of the file, with the moment it plays in. */
    private record Thing(String id, String parent, String type, CompoundTag tag) {
        CompoundTag data() {
            return tag.getCompound("data");
        }

        String shown() {
            final String name = data().getString("name");
            return "\"" + (name.isBlank() ? type : name) + "\"";
        }
    }

    private final Map<EffectMoment, Part> parts;

    private SpellFile(final Map<EffectMoment, Part> parts) {
        this.parts = Collections.unmodifiableMap(parts);
    }

    public Map<EffectMoment, Part> parts() {
        return parts;
    }

    /** Whether the fade follows a moment by itself, as in a layered file. */
    public boolean fadesAfter(final EffectMoment m) {
        return EffectMoment.fadesAfter(parts.keySet(), m);
    }

    /** A file's text as the project it holds. */
    public static DataResult<CompoundTag> parse(final String text) {
        if (text.isBlank()) return DataResult.error(() -> "the file is empty");
        try {
            return DataResult.success(TagParser.parseTag(text.startsWith(String.valueOf((char) 0xFEFF)) ? text.substring(1) : text));
        } catch (final CommandSyntaxException | RuntimeException e) {
            return DataResult.error(() -> "it is no saved project: " + e.getMessage());
        }
    }

    /**
     * The spell in an effect that was brought up to date for the Photon that is to play it, or why not, in words for the
     * file's author; never a throw.
     */
    public static DataResult<SpellFile> read(final CompoundTag effect) {
        try {
            return DataResult.success(new SpellFile(parts(effect.getCompound("fxData"))));
        } catch (final Refused e) {
            return DataResult.error(e::getMessage);
        } catch (final RuntimeException e) {
            return DataResult.error(() -> "it could not be read: " + e);
        }
    }

    private static Map<EffectMoment, Part> parts(final CompoundTag data) {
        final Map<String, Thing> all = things(data.getList("fxObjects", Tag.TAG_COMPOUND));
        final Map<EffectMoment, Thing> moments = moments(all);
        final Map<String, EffectMoment> owner = owners(all, moments);
        for (final Thing t : all.values()) check(t, t.data(), owner);
        final CompoundTag timeline = data.getCompound("timeline");
        if (!timeline.getList("sections", Tag.TAG_COMPOUND).isEmpty() || timeline.contains("release")) {
            throw new Refused("its timeline has sections, which belong to the whole file and not to a moment; take them out");
        }
        final ListTag tracks = timeline.getList("tracks", Tag.TAG_COMPOUND);
        homeless(tracks, null, moments.keySet(), owner);
        final Map<EffectMoment, Part> out = new EnumMap<>(EffectMoment.class);
        moments.forEach((m, top) -> {
            if (off(top.data())) return;   // switched off in the editor: as if it were not there
            final CompoundTag fxData = new CompoundTag();
            final int most = top.data().contains("most") ? Math.max(0, top.data().getInt("most")) : MOST;
            fxData.put("fxObjects", capped(under(all, m, top, owner), most));
            final ListTag mine = tracks(tracks, m, null, owner);
            // nothing in it that plays: as if it were not there, or a fade would wait for a linger that only the editor's list has
            if (mine.isEmpty() && all.values().stream().noneMatch(t -> t != top && owner.get(t.id()) == m && plays(t, all))) return;
            if (!mine.isEmpty()) {
                final CompoundTag t = new CompoundTag();
                t.put("tracks", mine);
                fxData.put("timeline", t);
            }
            final CompoundTag fx = new CompoundTag();
            fx.put("fxData", fxData);
            out.put(m, new Part(fx, most, Math.max(0, top.data().getInt("length"))));
        });
        if (out.isEmpty()) throw new Refused("nothing in it plays yet: every Spell moment is empty or switched off");
        return out;
    }

    private static Map<String, Thing> things(final ListTag list) {
        if (list.isEmpty()) throw new Refused("it holds no objects");
        final Map<String, Thing> out = new LinkedHashMap<>();
        for (final Tag t : list) {
            final CompoundTag o = (CompoundTag) t;
            final CompoundTag place = o.getCompound("data").getCompound("transform");
            final Thing thing = new Thing(place.getString("id"), place.getString("_parentId"), o.getString("type"), o);
            if (out.put(thing.id(), thing) != null) throw new Refused(thing.shown() + " has the same ID as another object; copy it in the editor and take the old one out");
        }
        return out;
    }

    private static Map<EffectMoment, Thing> moments(final Map<String, Thing> all) {
        final Map<EffectMoment, Thing> out = new EnumMap<>(EffectMoment.class);
        for (final Thing t : all.values()) {
            if (!t.type().equals(MOMENT)) continue;
            // Photon hangs an object whose parent is gone at the top, so an unknown parent is no parent
            final Thing above = all.get(t.parent());
            if (above != null) throw new Refused("the Spell moment " + t.shown() + " lies under " + above.shown() + "; a moment lies at the top");
            final String word = t.data().getString("moment");
            final EffectMoment m = EffectMoment.of(word).orElseThrow(() -> new Refused("the Spell moment " + t.shown() + " is for \"" + word + "\", which is no moment of a spell"));
            if (out.put(m, t) != null) throw new Refused("two Spell moments are for " + m.word() + "; put what they hold under one");
        }
        if (out.isEmpty()) throw new Refused("it holds no Spell moment, so nothing says when its objects play");
        return out;
    }

    /** The moment of every object, by its ID. */
    private static Map<String, EffectMoment> owners(final Map<String, Thing> all, final Map<EffectMoment, Thing> moments) {
        final Map<String, EffectMoment> out = new LinkedHashMap<>();
        moments.forEach((m, t) -> out.put(t.id(), m));
        for (final Thing t : all.values()) {
            final Set<String> seen = new HashSet<>();
            Thing at = t;
            while (at != null && !out.containsKey(at.id()) && seen.add(at.id())) at = at.parent().equals(TOP) ? null : all.get(at.parent());
            if (at == null || !out.containsKey(at.id())) throw new Refused(t.shown() + " lies under no Spell moment, so it would never play");
            out.put(t.id(), out.get(at.id()));
        }
        return out;
    }

    /** What an object may not hold, wherever it holds it. A part that is switched off holds nothing. */
    private static void check(final Thing t, final Tag tag, final Map<String, EffectMoment> owner) {
        if (t.type().equals("fx_instance")) {
            throw new Refused(t.shown() + " is another effect placed in this one: it would play past the spell's colours; copy its objects in instead");
        }
        if (tag instanceof final ListTag list) {
            for (final Tag e : list) check(t, e, owner);
            return;
        }
        if (!(tag instanceof final CompoundTag c) || c.contains("_enable") && !c.getBoolean("_enable")) return;
        if (SpellColour.is(c)) {
            SpellColour.check(c, t.shown());
            return;
        }
        if (c.contains("hierarchyTarget") && !c.getString("targetType").equals("Hierarchy") && !c.getString("fxLocation").isBlank()) {
            throw new Refused("a sub-emitter of " + t.shown() + " plays another effect, " + c.getString("fxLocation") + ", past the spell's colours; copy its objects in instead");
        }
        for (final String key : c.getAllKeys()) {
            final Tag v = c.get(key);
            if (key.equals("transform") || idle(c, key)) continue;
            if (v instanceof StringTag s) points(t, s.getAsString(), owner);
            else if (v instanceof ListTag l && l.getElementType() == Tag.TAG_STRING) for (final Tag e : l) points(t, e.getAsString(), owner);
            else check(t, v, owner);
        }
    }

    /** A pointer that another setting leaves without a use: the editor keeps it, and it does nothing. */
    private static boolean idle(final CompoundTag in, final String key) {
        return key.equals("customSpace") && (unlike(in, "simulationSpace") || unlike(in, "space")) || key.equals("gravityCustomSpace") && unlike(in, "gravitySpace")
                || key.equals("hierarchyTarget") && !in.getString("targetType").equals("Hierarchy");
    }

    private static boolean unlike(final CompoundTag in, final String space) {
        return in.contains(space) && !in.getString(space).equals("Custom");
    }

    /** Each moment plays by itself, so what points at an object of another finds nothing there. */
    private static void points(final Thing from, final String to, final Map<String, EffectMoment> owner) {
        final EffectMoment there = owner.get(to);
        final EffectMoment here = owner.get(from.id());
        if (there != null && there != here) throw new Refused(from.shown() + " of the " + here.word() + " points at an object of the " + there.word() + "; each moment plays by itself");
    }

    /** Photon writes the switch only where it is off, among what an object adds to its settings. */
    private static boolean off(final CompoundTag data) {
        final CompoundTag more = data.getCompound("_additional");
        return more.contains("enabled") && !more.getBoolean("enabled");
    }

    /** Whether an object shows something by itself: no plain empty one, and neither it nor one above it is switched off. */
    private static boolean plays(final Thing t, final Map<String, Thing> all) {
        if (t.type().equals("empty")) return false;
        for (Thing at = t; at != null; at = all.get(at.parent())) if (off(at.data())) return false;
        return true;
    }

    /** Shares a moment's most out among its emitters, in their own settings: so it holds also when the timeline starts one anew. */
    private static ListTag capped(final ListTag objects, final int most) {
        final List<CompoundTag> emitters = new ArrayList<>();
        for (final Tag t : objects) if (((CompoundTag) t).getString("type").equals(PARTICLES)) emitters.add(((CompoundTag) t).getCompound("data").getCompound("config"));
        final int[] shares = shares(most, emitters.stream().mapToInt(c -> c.contains("maxParticles") ? c.getInt("maxParticles") : PHOTONS_MOST).toArray());
        for (int i = 0; i < shares.length; i++) emitters.get(i).putInt("maxParticles", shares[i]);
        return objects;
    }

    /**
     * What each emitter of a moment may have, of the most that all may have together: its own most where that is less than an
     * equal share, and what it leaves goes to the others.
     */
    static int[] shares(final int most, final int[] own) {
        final int[] out = new int[own.length];
        final Integer[] smallestFirst = java.util.stream.IntStream.range(0, own.length).boxed().sorted(java.util.Comparator.comparingInt(i -> own[i])).toArray(Integer[]::new);
        int left = Math.max(0, most);
        for (int k = 0; k < own.length; k++) {
            final int i = smallestFirst[k];
            out[i] = Math.min(Math.max(0, own[i]), left / (own.length - k));
            left -= out[i];
        }
        return out;
    }

    /** What lies under a moment. A plain empty object of Photon's stands for the moment itself, with its place and turn. */
    private static ListTag under(final Map<String, Thing> all, final EffectMoment m, final Thing top, final Map<String, EffectMoment> owner) {
        final ListTag out = new ListTag();
        final CompoundTag stand = top.tag().copy();
        stand.putString("type", "empty");
        for (final String ours : List.of("moment", "most", "length")) stand.getCompound("data").remove(ours);
        out.add(stand);
        for (final Thing t : all.values()) if (t != top && owner.get(t.id()) == m) out.add(t.tag().copy());
        return out;
    }

    // ---- the timeline ----------------------------------------------------------------------------------------------------------

    /**
     * A track that would play in no moment, and so never, is refused. A sound, a post effect or a signal moves no object, so the
     * group it lies in has to say its moment, and one that the file has.
     */
    private static void homeless(final ListTag tracks, final @Nullable EffectMoment group, final Set<EffectMoment> has, final Map<String, EffectMoment> owner) {
        for (final Tag t : tracks) {
            final CompoundTag track = (CompoundTag) t;
            final CompoundTag data = track.getCompound("data");
            final String type = track.getString("type");
            if (data.getBoolean("mute")) continue;
            if (type.equals("group")) {
                homeless(data.getList("children", Tag.TAG_COMPOUND), moment(data).orElse(group), has, owner);
                continue;
            }
            final String shown = "the timeline's " + type.replace('_', ' ') + " track \"" + data.getString("name") + "\"";
            if (object(data, "target").filter(TOP::equals).isPresent()) throw new Refused(shown + " moves the whole project, which belongs to no moment; have it move the Spell moment");
            if (group != null && has.contains(group)) continue;
            if (!OF_AN_OBJECT.contains(type) && object(data, "target").filter(owner::containsKey).isEmpty()
                    && !(data.getList("clips", Tag.TAG_COMPOUND).isEmpty() && data.getList("signals", Tag.TAG_COMPOUND).isEmpty())) {
                throw new Refused(shown + (group == null ? " lies in no group named after a moment, such as \"impact\"" : " lies in the group of the " + group.word() + ", and the file has no Spell moment for that"));
            }
        }
    }

    /** The tracks of one moment: those that move an object of its own, and those of its group. A muted one is as if it were not there. */
    private static ListTag tracks(final ListTag all, final EffectMoment m, final EffectMoment group, final Map<String, EffectMoment> owner) {
        final ListTag out = new ListTag();
        for (final Tag t : all) {
            final CompoundTag track = (CompoundTag) t;
            final CompoundTag data = track.getCompound("data");
            if (data.getBoolean("mute")) continue;
            final String type = track.getString("type");
            if (type.equals("group")) {
                final ListTag children = tracks(data.getList("children", Tag.TAG_COMPOUND), m, moment(data).orElse(group), owner);
                if (!children.isEmpty()) out.add(with(track, "children", children));
            } else if (type.equals("control")) {   // each of its clips has an object of its own
                final ListTag clips = new ListTag();
                for (final Tag c : data.getList("clips", Tag.TAG_COMPOUND)) if (object((CompoundTag) c, "clipTarget").map(owner::get).filter(m::equals).isPresent()) clips.add(c.copy());
                if (!clips.isEmpty()) out.add(with(track, "clips", clips));
            } else {
                final Optional<String> target = object(data, "target").filter(owner::containsKey);
                if (target.isPresent() ? owner.get(target.get()) == m : group == m && !OF_AN_OBJECT.contains(type)) out.add(track.copy());
            }
        }
        return out;
    }

    private static CompoundTag with(final CompoundTag track, final String key, final ListTag list) {
        final CompoundTag out = track.copy();
        out.getCompound("data").put(key, list);
        return out;
    }

    private static Optional<EffectMoment> moment(final CompoundTag group) {
        return EffectMoment.of(group.getString("name").strip().toLowerCase(Locale.ROOT));
    }

    private static Optional<String> object(final CompoundTag in, final String key) {
        return in.hasUUID(key) ? Optional.of(in.getUUID(key).toString()) : Optional.empty();
    }
}
