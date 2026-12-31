package dev.acemagex.instinct.world;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.RuleTypes;
import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.Haunt;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.Vocabulary;
import dev.acemagex.instinct.core.group.Group;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.tune.Changes;
import dev.acemagex.instinct.core.tune.Dial;
import dev.acemagex.instinct.way.Judge;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The trees of the loaded data: every {@code data/<namespace>/instinct/**.tree.json}, with its body and declarations
 * beside it as the command line reads them, so one folder serves both. A file with a fault is refused whole and every
 * fault is logged; the tree it gave before goes on running.
 */
public final class Trees extends SimplePreparableReloadListener<Map<ResourceLocation, String>> {
    public static final String FOLDER = "instinct";
    private static final String TREE = ".tree.json";
    private static final String DECLARES = ".declares.json";
    private static final String GROUP = ".group.json";
    private static final String GUARDIAN = ".guardian.json";
    private static final Logger LOG = LogUtils.getLogger();

    /** A tree that runs, and the texts it was read from: its own, and by name those beside it that it was read with. */
    public record Grown(ResourceLocation file, ResourceLocation creature, Tree tree, String text, Map<String, String> beside) {
        /** Whether another was read from the same texts: a creature whose files did not change goes on as it is. */
        boolean same(final Grown other) {
            return other != null && file.equals(other.file) && text.equals(other.text) && beside.equals(other.beside);
        }

        String name() {
            return file.getPath().substring(file.getPath().lastIndexOf('/') + 1);
        }

        Grown without(final Set<String> off) {
            return new Grown(file, creature, tree.without(off), text, beside);
        }
    }

    /** A group that is in force, and the texts it was read from: two of the same texts are the same. */
    public record Grouped(ResourceLocation file, Group group, String text, Map<String, String> beside) {
        @Override
        public boolean equals(final Object o) {
            return o instanceof Grouped g && file.equals(g.file) && text.equals(g.text) && beside.equals(g.beside);
        }

        @Override
        public int hashCode() {
            return file.hashCode();
        }
    }

    /** Where a kind of creature with a tree may guard its area by itself. */
    public record Haunted(ResourceLocation file, Haunt haunt) {
        /** As commands call it: its file without the folder and the end. */
        ResourceLocation name() {
            return file.withPath(p -> p.substring(FOLDER.length() + 1, p.length() - GUARDIAN.length()));
        }
    }

    private Map<ResourceLocation, Haunted> haunts = Map.of();
    private Map<ResourceLocation, Grouped> groupFiles = Map.of();
    /** By each kind of creature that may belong to one. */
    private Map<String, Grouped> groups = Map.of();
    private Map<ResourceLocation, Grown> byFile = Map.of();
    private volatile Map<ResourceLocation, Grown> byCreature = Map.of();
    private final Runnable after;
    /** The registries of the data being loaded, for the rules a tree writes; set before each load. */
    HolderLookup.Provider registries;
    /** Every file of the last load, as read. */
    Map<ResourceLocation, String> files = Map.of();
    /** Those that the trees in place were read from, and the numbers of them that somebody turned since ({@link Tuner}). */
    private Map<ResourceLocation, String> base = Map.of();
    private Changes changes = Changes.NONE;
    /** The files of trees, groups and guardians that the last load refused, though some may go on by what they said before. */
    private Set<ResourceLocation> refused = Set.of();
    /** By each file the data pack that it came from; as the last load read it. */
    volatile Map<ResourceLocation, String> packs = Map.of();

    /** @param after run once a load has put its trees in place */
    public Trees(final Runnable after) {
        this.after = after;
    }

    /** The world is closed: what another world's files say is not what these said before. */
    void clear() {
        byFile = Map.of();
        byCreature = Map.of();
        groupFiles = Map.of();
        haunts = Map.of();
        groups = Map.of();
        files = Map.of();
        base = Map.of();
        changes = Changes.NONE;
        refused = Set.of();
        packs = Map.of();
    }

    /** The tree that drives creatures of this type, or null. */
    public Grown of(final EntityType<?> type) {
        final Map<ResourceLocation, Grown> now = byCreature;
        return now.isEmpty() ? null : now.get(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    Map<String, Grouped> groups() {
        return groups;
    }

    Collection<Haunted> haunts() {
        return haunts.values();
    }

    @Nullable
    Haunted haunt(final ResourceLocation file) {
        return haunts.get(file);
    }

    /** The tree of the creature that a guardian file names: each has one that says its area, or it is refused. */
    Grown of(final Haunted by) {
        return byCreature.get(ResourceLocation.parse(by.haunt().creature));
    }

    public List<Grown> all() {
        return List.copyOf(byCreature.values());
    }

    @Override
    protected Map<ResourceLocation, String> prepare(final ResourceManager resources, final ProfilerFiller profiler) {
        final Map<ResourceLocation, String> out = new TreeMap<>();
        final Map<ResourceLocation, String> from = new HashMap<>();
        for (final Map.Entry<ResourceLocation, Resource> e : resources.listResources(FOLDER, p -> p.getPath().endsWith(".json")).entrySet()) {
            try (BufferedReader reader = e.getValue().openAsReader()) {
                out.put(e.getKey(), reader.lines().collect(Collectors.joining("\n", "", "\n")));
                from.put(e.getKey(), e.getValue().sourcePackId());
            } catch (final IOException ex) {
                LOG.error("Instinct: could not read {} ({}): left out", e.getKey(), ex.toString());
            }
        }
        packs = from;
        return out;
    }

    @Override
    protected void apply(final Map<ResourceLocation, String> files, final ResourceManager resources, final ProfilerFiller profiler) {
        this.files = files;
        take(files);
    }

    /** Puts these files' trees in place of those that run. Gives every fault found, as it was logged. */
    public List<String> take(final Map<ResourceLocation, String> files) {
        final Changes turned = changes;
        tune(Changes.NONE); // what is refused now goes on by what its file said, not by what somebody tried
        final Map<ResourceLocation, Grown> grown = new LinkedHashMap<>();
        final Map<ResourceLocation, Grown> creatures = new LinkedHashMap<>();
        final List<String> told = new ArrayList<>();
        final Set<String> rules = rules();
        refused = new HashSet<>();
        for (final Map.Entry<ResourceLocation, String> e : new TreeMap<>(files).entrySet()) {
            final ResourceLocation file = e.getKey();
            if (!file.getPath().endsWith(TREE)) continue;
            final List<String> faults = new ArrayList<>();
            Grown g = read(file, e.getValue(), files, rules, faults);
            if (g != null && creatures.containsKey(g.creature())) {
                faults.add("creature: " + g.creature() + " has a tree already: " + creatures.get(g.creature()).file());
                g = null;
            }
            if (g == null) {
                refused.add(file);
                final Grown before = byFile.get(file);
                if (before != null && !creatures.containsKey(before.creature())) g = before;
                final String text = file + " is refused" + (g != null ? ", and its creatures go on by what it said before" : "") + ":\n  " + String.join("\n  ", faults);
                LOG.error("Instinct: {}", text);
                told.add(text);
            }
            if (g == null) continue;
            final Grown was = byCreature.get(g.creature());
            if (was != null && was != g && !was.tree().off.isEmpty()) {
                final Set<String> off = new HashSet<>(was.tree().off);
                off.retainAll(g.tree().switches()); // what is switched off stays so, where it is still there
                g = g.without(off);
            }
            grown.put(file, g);
            creatures.put(g.creature(), g);
        }
        byFile = grown;
        byCreature = Map.copyOf(creatures);
        groups(files, told);
        haunts(files, told);
        LOG.info("Instinct: {} tree(s), {} group(s) and {} guardian file(s) loaded, {} refused", grown.size(), groupFiles.size(), haunts.size(), told.size());
        again(files, turned);
        after.run();
        return told;
    }

    // ---- numbers turned while the game runs ----

    Changes changes() {
        return changes;
    }

    /** A file as it was read, or null. */
    @Nullable
    String base(final ResourceLocation file) {
        return base.get(file);
    }

    /** The data pack that a file came from, or null where the last load didn't read it from one. */
    @Nullable
    String pack(final ResourceLocation file) {
        return packs.get(file);
    }

    /** What a group's file says without what was turned; one that was refused goes on by what it said before. */
    String says(final Grouped g) {
        return refused.contains(g.file()) ? g.text() : base.get(g.file());
    }

    /** What a file says of a number, or null: there is none, or the file can't be read. */
    @Nullable
    Double number(final ResourceLocation file, final List<String> place) {
        final String text = base.get(file);
        try {
            return text == null ? null : Json.number(text, place);
        } catch (final Json.Bad ex) {
            return null;
        }
    }

    /**
     * Why no number of a file can be turned, or null: the last load refused it, or one that is read with it. Its creatures go
     * on by what it said before, and the text that is there now must not come into force by a number.
     */
    @Nullable
    String stuck(final ResourceLocation file) {
        for (final ResourceLocation f : refused) {
            final Map<String, String> beside = byFile.containsKey(f) ? byFile.get(f).beside() : groupFiles.containsKey(f) ? groupFiles.get(f).beside() : Map.of();
            if (touches(f, beside, Set.of(file))) return f + " was refused when it was loaded: mend it and load it again with /reload, and its numbers can be turned";
        }
        return null;
    }

    /** A file on the disk says now what was only turned: it is what was read, and no change any more. Nothing else becomes another by it. */
    void saved(final ResourceLocation file, final String text, final Collection<Dial.Key> keys) {
        final Map<ResourceLocation, String> next = new TreeMap<>(base);
        next.put(file, text);
        base = next;
        changes = changes.without(keys);
    }

    /** Other files, and what was turned holds over them too, where it still can. */
    private void again(final Map<ResourceLocation, String> files, final Changes before) {
        base = new TreeMap<>(files); // whoever gave them may change theirs
        changes = Changes.NONE;
        Changes all = changes;
        for (final Map.Entry<Dial.Key, Changes.Change> e : before.all().entrySet()) {
            final ResourceLocation file = ResourceLocation.parse(e.getKey().file());
            final String stuck = stuck(file);
            final Double says = stuck == null ? number(file, e.getKey().place()) : null;
            if (says == null) dropped(e.getKey(), e.getValue(), stuck == null ? "there is no such number any more" : stuck);
            else all = all.with(e.getKey(), says, e.getValue().to(), e.getValue().by());
        }
        if (all.all().isEmpty() || tune(all).isEmpty()) return;
        // together they don't fit: each that does by itself, over those before it
        for (final Map.Entry<Dial.Key, Changes.Change> e : all.all().entrySet()) {
            final Changes.Change c = e.getValue();
            final List<String> faults = tune(changes.with(e.getKey(), c.from(), c.to(), c.by()));
            if (!faults.isEmpty()) dropped(e.getKey(), c, String.join("; ", faults));
        }
    }

    private static void dropped(final Dial.Key k, final Changes.Change c, final String why) {
        LOG.warn("Instinct: {} is no longer turned to {}: {}", k, Json.number(c.to()), why);
    }

    /**
     * Puts trees, groups and guardian files with these numbers in place of those that run: all of them, or none, with what is
     * wrong in words. What they do not touch stays the same object.
     */
    List<String> tune(final Changes next) {
        final Map<ResourceLocation, String> now = new TreeMap<>(base);
        final Set<ResourceLocation> others = new HashSet<>();
        for (final Changes c : List.of(changes, next)) for (final Dial.Key k : c.all().keySet()) others.add(ResourceLocation.parse(k.file()));
        for (final ResourceLocation f : List.copyOf(others)) {
            final String text = base.get(f);
            if (text == null) return List.of(f + " is no file of the loaded data");
            now.put(f, next.over(f.toString(), text));
            if (now.get(f).equals(changes.over(f.toString(), text))) others.remove(f);
        }
        final List<String> faults = new ArrayList<>();
        final Map<ResourceLocation, Grown> grown = new LinkedHashMap<>(byFile);
        grown.replaceAll((f, g) -> touches(f, g.beside(), others) ? tuned(g, now, faults) : g);
        final Map<ResourceLocation, Grown> creatures = new LinkedHashMap<>();
        for (final Grown g : grown.values()) creatures.put(g.creature(), g);
        final Map<ResourceLocation, Grouped> grouped = new LinkedHashMap<>(groupFiles);
        grouped.replaceAll((f, g) -> {
            if (!touches(f, g.beside(), others)) return g;
            final Map<String, String> beside = beside(f, g.beside(), now);
            final Group.Result r = Group.check(now.get(f), beside::get);
            faults.addAll(r.errors());
            return new Grouped(f, r.group(), now.get(f), beside);
        });
        final Map<ResourceLocation, Haunted> haunted = new LinkedHashMap<>(haunts);
        haunted.replaceAll((f, h) -> {
            final ResourceLocation of = ResourceLocation.parse(h.haunt().creature);
            if (!others.contains(f) && creatures.get(of) == byCreature.get(of)) return h;
            final Haunt.Result r = Haunt.check(now.get(f));
            faults.addAll(r.errors());
            if (r.haunt() != null) faults.addAll(cannot(r.haunt(), creatures));
            return others.contains(f) ? new Haunted(f, r.haunt()) : h;
        });
        if (!faults.isEmpty()) return faults;
        byFile = grown;
        byCreature = Map.copyOf(creatures);
        groupFiles = grouped;
        final Map<String, Grouped> kinds = new LinkedHashMap<>();
        for (final Grouped g : grouped.values()) for (final String k : g.group().kinds()) kinds.put(k, g);
        groups = Map.copyOf(kinds);
        haunts = haunted;
        changes = next;
        return List.of();
    }

    /** Switches states and doors of a kind of creature off, and all others of it on. */
    void switched(final Grown g, final Set<String> off) {
        final Grown next = g.without(off);
        final Map<ResourceLocation, Grown> files = new LinkedHashMap<>(byFile);
        files.put(g.file(), next);
        byFile = files;
        final Map<ResourceLocation, Grown> creatures = new LinkedHashMap<>(byCreature);
        creatures.put(g.creature(), next);
        byCreature = Map.copyOf(creatures);
    }

    /** The tree as its files say it, without what was turned. */
    Grown plain(final Grown g) {
        return touches(g.file(), g.beside(), changes.all().keySet().stream().map(k -> ResourceLocation.parse(k.file())).collect(Collectors.toSet())) ? tuned(g, base, new ArrayList<>()) : g;
    }

    private static String folder(final ResourceLocation file) {
        return file.getPath().substring(0, file.getPath().lastIndexOf('/') + 1);
    }

    /** The file that one names beside itself. */
    static ResourceLocation beside(final ResourceLocation file, final String name) {
        return file.withPath(folder(file) + name);
    }

    private static Map<String, String> beside(final ResourceLocation file, final Map<String, String> of, final Map<ResourceLocation, String> now) {
        final Map<String, String> out = new TreeMap<>(of);
        out.replaceAll((name, text) -> now.getOrDefault(beside(file, name), text));
        return out;
    }

    private static boolean touches(final ResourceLocation file, final Map<String, String> beside, final Set<ResourceLocation> others) {
        return others.contains(file) || beside.keySet().stream().anyMatch(n -> others.contains(beside(file, n)));
    }

    /** One of the same files but for their numbers: what it names is known already, and its body stays the same object where its file does. */
    private static Grown tuned(final Grown g, final Map<ResourceLocation, String> now, final List<String> faults) {
        final Map<String, String> beside = beside(g.file(), g.beside(), now);
        final Checker.Result r = Checker.check(g.name(), now.get(g.file()), g.tree().vocabulary, beside::get);
        faults.addAll(r.errors());
        if (!r.errors().isEmpty()) return g;
        if (beside.equals(g.beside())) r.tree().body = g.tree().body;
        r.tree().off = g.tree().off;
        return new Grown(g.file(), g.creature(), r.tree(), now.get(g.file()), beside);
    }

    /** The groups of these files, as with trees: one with a fault is refused whole, and what it said before goes on. */
    private void groups(final Map<ResourceLocation, String> files, final List<String> told) {
        final Map<ResourceLocation, Grouped> read = new LinkedHashMap<>();
        final Map<String, Grouped> kinds = new LinkedHashMap<>();
        for (final Map.Entry<ResourceLocation, String> e : new TreeMap<>(files).entrySet()) {
            final ResourceLocation file = e.getKey();
            if (!file.getPath().endsWith(GROUP)) continue;
            final String folder = file.getPath().substring(0, file.getPath().lastIndexOf('/') + 1);
            final Map<String, String> beside = new TreeMap<>();
            final Group.Result r = Group.check(e.getValue(), name -> {
                final ResourceLocation at = ResourceLocation.tryBuild(file.getNamespace(), folder + name);
                final String found = at == null ? null : files.get(at);
                if (found != null) beside.put(name, found);
                return found;
            });
            final List<String> faults = new ArrayList<>(r.errors());
            if (r.group() != null) {
                for (final String k : r.group().kinds()) {
                    final ResourceLocation id = ResourceLocation.tryParse(k);
                    if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) faults.add("members." + k + ": there is no such creature in this game");
                    if (kinds.containsKey(k)) faults.add("members." + k + ": belongs to a group already: " + kinds.get(k).file());
                }
            }
            Grouped g = faults.isEmpty() ? new Grouped(file, r.group(), e.getValue(), beside) : null;
            if (g == null) {
                refused.add(file);
                final Grouped before = groupFiles.get(file);
                if (before != null && before.group().kinds().stream().noneMatch(kinds::containsKey)) g = before;
                final String text = file + " is refused" + (g != null ? ", and its creatures go on by what it said before" : "") + ":\n  " + String.join("\n  ", faults);
                LOG.error("Instinct: {}", text);
                told.add(text);
            }
            if (g == null) continue;
            read.put(file, g);
            for (final String k : g.group().kinds()) kinds.put(k, g);
        }
        for (final Grown t : byCreature.values()) {
            final Grouped g = kinds.get(t.creature().toString());
            for (final Tree.State s : t.tree().states.values()) {
                for (final Tree.TaskSpec k : s.tasks) {
                    if (!k.type.equals("summon")) continue;
                    if (g == null || !g.group().kinds().contains(called(k).toString()) || !byCreature.containsKey(called(k))) LOG.warn("Instinct: {} calls in {}, which has no tree, or is in no group with it: nobody comes", t.file(), called(k));
                }
            }
            if (g == null) continue;
            for (final String a : attacks(t.tree())) {
                if (g.group().attack(t.creature().toString(), a) == null) LOG.warn("Instinct: {} asks for its turn to \"{}\", which {} does not name for it: it always has it", t.file(), a, g.file());
            }
        }
        groupFiles = read;
        groups = Map.copyOf(kinds);
    }

    /** The guardian files, each refused whole for a fault: then none appears by it until it is mended. */
    private void haunts(final Map<ResourceLocation, String> files, final List<String> told) {
        final Map<ResourceLocation, Haunted> read = new LinkedHashMap<>();
        for (final Map.Entry<ResourceLocation, String> e : new TreeMap<>(files).entrySet()) {
            if (!e.getKey().getPath().endsWith(GUARDIAN)) continue;
            final Haunt.Result r = Haunt.check(e.getValue());
            final List<String> faults = new ArrayList<>(r.errors());
            if (r.haunt() != null) faults.addAll(cannot(r.haunt(), byCreature));
            if (faults.isEmpty()) {
                read.put(e.getKey(), new Haunted(e.getKey(), r.haunt()));
                continue;
            }
            refused.add(e.getKey());
            final String text = e.getKey() + " is refused, and no guardian appears by it:\n  " + String.join("\n  ", faults);
            LOG.error("Instinct: {}", text);
            told.add(text);
        }
        haunts = read;
    }

    /** What keeps a creature from guarding land by itself, as its tree is. */
    private static List<String> cannot(final Haunt by, final Map<ResourceLocation, Grown> trees) {
        final Grown of = trees.get(ResourceLocation.parse(by.creature));
        final Map<String, Double> area = of == null ? null : of.tree().area;
        if (area == null) return List.of("creature: " + by.creature + (of == null ? " has no tree" : " has no area to guard: its tree names none"));
        if (area.containsKey("free")) return List.of("creature: " + by.creature + " lives beneath the surface, and no place is chosen there yet");
        if (area.get("radius") > Judge.WIDEST) return List.of("creature: " + by.creature + " has an area of " + Json.number(area.get("radius")) + " blocks to every side, and land for more than " + Json.number(Judge.WIDEST) + " can't be judged");
        return by.fits(area.get("radius")) ? List.of() : List.of("square: is too small for areas of " + Json.number(area.get("radius")) + " blocks to every side");
    }

    /** The kind of creature that a `summon` calls in, or null where the game has none of that name. */
    @Nullable
    private static ResourceLocation called(final Tree.TaskSpec summon) {
        final ResourceLocation id = ResourceLocation.tryParse(String.valueOf(summon.settings.get("kind")));
        return id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id) ? id : null;
    }

    /** The attacks a tree asks for a turn to. */
    private static Set<String> attacks(final Tree tree) {
        final Set<String> out = new LinkedHashSet<>();
        for (final Json.Obj f : tree.facts.values()) if ("my_turn".equals(f.get("type"))) out.add(String.valueOf(f.get("attack")));
        for (final Tree.State s : tree.states.values()) for (final Tree.TaskSpec k : s.tasks) if (k.type.equals("hold_turn")) out.add(String.valueOf(k.settings.get("attack")));
        return out;
    }

    /** Heddle's rule names and every mod's that registered with it, as a tree may write them. */
    private static Set<String> rules() {
        final RuleTypes types = HeddleApi.types();
        final Set<String> out = new LinkedHashSet<>();
        for (final Set<ResourceLocation> ids : List.of(types.conditionIds(), types.quantityIds(), types.outcomeIds())) for (final ResourceLocation id : ids) out.add(id.toString());
        return out;
    }

    private Grown read(final ResourceLocation file, final String text, final Map<ResourceLocation, String> files, final Set<String> rules, final List<String> faults) {
        final String path = file.getPath();
        final String folder = path.substring(0, path.lastIndexOf('/') + 1);
        final Map<String, String> beside = new TreeMap<>();
        // the shelf's names and the folder's own first, and what the game knows last: a pack that declares another mod's rule
        // for the command line is not refused for it once that mod is there
        Vocabulary v = Vocabulary.shelf();
        for (final Map.Entry<ResourceLocation, String> e : files.entrySet()) {
            final String p = e.getKey().getPath();
            if (!e.getKey().getNamespace().equals(file.getNamespace()) || !p.startsWith(folder) || !p.endsWith(DECLARES) || p.indexOf('/', folder.length()) >= 0) continue;
            final String name = p.substring(folder.length());
            beside.put(name, e.getValue());
            try {
                v = v.with(name, e.getValue());
            } catch (final Vocabulary.Refused ex) {
                faults.addAll(ex.faults);
            }
        }
        v = v.withRules(rules);
        final Checker.Result r = Checker.check(path.substring(folder.length()), text, v, name -> {
            final ResourceLocation at = ResourceLocation.tryBuild(file.getNamespace(), folder + name);
            final String found = at == null ? null : files.get(at);
            if (found != null) beside.put(name, found);
            return found;
        });
        faults.addAll(r.errors());
        // such as a rule whose name no mod has: Heddle takes it, and answers no
        if (!r.warnings().isEmpty()) LOG.warn("Instinct: {} runs, but:\n  {}", file, String.join("\n  ", r.warnings()));
        if (!faults.isEmpty()) return null;
        final ResourceLocation creature = ResourceLocation.tryParse(String.valueOf(r.tree().creature));
        if (creature == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(creature)) faults.add("creature: there is no creature " + r.tree().creature + " in this game");
        faults.addAll(cannot(r.tree()));
        for (final Map.Entry<String, Json.Obj> f : r.tree().facts.entrySet()) {
            for (final String kind : List.of("condition", "quantity", "where")) {
                if (f.getValue().get(kind) == null) continue;
                final var json = JsonParser.parseString(Json.write(f.getValue().get(kind)));
                final RuleReader rules0 = HeddleApi.rules(registries);
                (kind.equals("quantity") ? rules0.quantity(json).error() : rules0.condition(json).error()).ifPresent(e -> faults.add("facts." + f.getKey() + "." + kind + ": " + e.message()));
            }
        }
        for (final Map.Entry<String, Json.Obj> f : r.tree().facts.entrySet()) {
            final Object tag = f.getValue().get("structures");
            if (tag != null && ResourceLocation.tryParse(String.valueOf(tag)) == null) faults.add("facts." + f.getKey() + ".structures: \"" + tag + "\" is no name of a tag: write it as mypack:ruins, without a #");
        }
        for (final Tree.State s : r.tree().states.values()) {
            for (final Tree.TaskSpec k : s.tasks) {
                if (k.type.equals("summon") && called(k) == null) faults.add("states." + k.at + ".kind: there is no creature " + k.settings.get("kind") + " in this game");
                if (!k.type.equals("hit") || k.settings.get("then") == null) continue;
                HeddleApi.rules(registries).outcome(JsonParser.parseString(Json.write(k.settings.get("then")))).error().ifPresent(e -> faults.add("states." + k.at + ".then: " + e.message()));
            }
        }
        return faults.isEmpty() ? new Grown(file, creature, r.tree(), text, beside) : null;
    }

    /** What the tree asks for that the shelf names and the game side does not do yet. */
    static List<String> cannot(final Tree tree) {
        final List<String> out = new ArrayList<>();
        if (!attacks(tree).isEmpty() && tree.states.values().stream().noneMatch(s -> s.holds.containsKey("hunts"))) out.add("states: it asks for its turn, and no state says whom it \"hunts\": in a group it would never have it");
        for (final Map.Entry<String, Json.Obj> f : tree.facts.entrySet()) {
            final String type = String.valueOf(f.getValue().get("type"));
            if (Boolean.TRUE.equals(tree.vocabulary.facts().get(type).get("own"))) continue;
            if (!Senses.known(type)) out.add("facts." + f.getKey() + ": \"" + type + "\" cannot be read in the game yet");
        }
        for (final Tree.State s : tree.states.values()) {
            for (final Tree.TaskSpec k : s.tasks) {
                final String no = Tasks.cannot(k.type, tree.body);
                if (no != null) out.add("states." + s.name + ".do: " + no);
            }
            for (final Map.Entry<String, Object> h : s.holds.entrySet()) {
                final String no = Aspects.cannot(h.getKey(), h.getValue(), tree.body);
                if (no != null) out.add("states." + s.name + ".while." + h.getKey() + ": " + no);
            }
        }
        return out;
    }
}
