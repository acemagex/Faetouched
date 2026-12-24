package dev.acemagex.haftandhelm;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.ReadEnv;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.rule.HaftRules;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** What the plain tests read files with: Heddle's real rule reader, holding its own types and ours, and a few made-up items. */
public final class TestEnv {

    private static final Set<String> ITEMS = Set.of("my:pick", "my:axe", "my:stick", "my:bow", "my:stone", "my:head", "my:pole", "my:wedge", "my:coat");
    public static final ReadEnv ENV = env(null, id -> ITEMS.contains(id.toString()));

    private TestEnv() {
    }

    /** @param registries what a file with components is read by, for a test that has started the game's registries */
    public static ReadEnv env(@Nullable final HolderLookup.Provider registries, final Predicate<ResourceLocation> itemExists) {
        return new ReadEnv(rules(registries), itemExists, id -> !id.getPath().equals("stick"), id -> id.getPath().equals("coat"),
                Set.of("axe_strip", "sword_sweep")::contains, id -> id.toString().equals("minecraft:generic.attack_damage"), id -> id.toString().equals("minecraft:arrow"));
    }

    private static Reader rules(@Nullable final HolderLookup.Provider registries) {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        final Object registrar = Proxy.newProxyInstance(TestEnv.class.getClassLoader(), new Class<?>[] {RegisterHeddleEvent.Registrar.class}, (self, method, args) -> {
            switch (method.getName()) {
                case "condition" -> lookup.registerJava(RuleKind.CONDITION, (ResourceLocation) args[0], (ConditionType) args[1]);
                case "quantity" -> lookup.registerJava(RuleKind.QUANTITY, (ResourceLocation) args[0], (QuantityType) args[1]);
                default -> throw new AssertionError(method);
            }
            return null;
        });
        HaftRules.register(new RegisterHeddleEvent((RegisterHeddleEvent.Registrar) registrar), new HaftRules.Host() {
            @Override
            public Optional<Tool> toolOf(final ItemStack stack, final Level level) {
                return Optional.empty();
            }

            @Override
            public Wear wearOf(final ItemStack stack) {
                return Wear.NONE;
            }
        });
        lookup.fixJava();
        return new Reader(lookup, registries);
    }

    /** The files of one load, each written {@code kind/name} and its JSON with single quotes; a name is in {@code my:}. */
    public static Catalog read(final Map<String, String> files, final Consumer<String> log) {
        return read(files, ENV, log);
    }

    public static Catalog read(final Map<String, String> files, final ReadEnv env, final Consumer<String> log) {
        final Map<String, Map<ResourceLocation, JsonElement>> by = Map.of("part", new TreeMap<>(), "tool", new TreeMap<>(), "piece", new TreeMap<>(), "trait", new TreeMap<>(), "build", new TreeMap<>(),
                "mend", new TreeMap<>(), "cause", new TreeMap<>());
        files.forEach((name, text) -> by.get(name.split("/")[0]).put(ResourceLocation.fromNamespaceAndPath("my", name.split("/")[1]), json(text)));
        return Catalog.read(new Catalog.Files(by.get("part"), by.get("tool"), by.get("piece"), by.get("trait"), by.get("build"), by.get("mend"), by.get("cause"), Map.of()), env, log);
    }

    public static JsonObject json(final String text) {
        return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
    }

    public static final String EDGE = "{'format':1,'name':'Edge','most':30,'states':[{'id':'keen','name':'keen','from':0},{'id':'dull','name':'dull','from':20,'fault':true}]}";
    public static final String HAFT = "{'format':1,'name':'Haft','most':8,'states':[{'id':'sound','name':'sound','from':0},{'id':'cracked','name':'cracked','from':5}]}";
    public static final String PICK = "{'format':1,'items':'my:pick','parts':{'edge':'my:edge','haft':'my:haft'}}";
    public static final String AXE = "{'format':1,'items':['my:axe'],'parts':{'edge':'my:edge'},'abilities':['axe_strip']}";

    /** An edge, a haft, a pick of both and an axe with an edge alone, and these files too. */
    public static Catalog catalog(final Consumer<String> log, final String... more) {
        final Map<String, String> files = new TreeMap<>(Map.of("part/edge", EDGE, "part/haft", HAFT, "tool/pick", PICK, "tool/axe", AXE));
        for (int i = 0; i < more.length; i += 2) files.put(more[i], more[i + 1]);
        return read(files, log);
    }

    public static final Level LEVEL = allocate();

    /** An empty Level subclass made without running a constructor, as Heddle's own tests do: only for rules that never read it. */
    private static Level allocate() {
        try {
            final org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
            cw.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_SUPER, "dev/acemagex/haftandhelm/TestLevel", null, "net/minecraft/world/level/Level", null);
            cw.visitEnd();
            final Class<?> c = java.lang.invoke.MethodHandles.lookup().defineClass(cw.toByteArray());
            final java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (Level) ((sun.misc.Unsafe) f.get(null)).allocateInstance(c);
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    public static RuleContext context() {
        return RuleContext.of(LEVEL).build();
    }

    /** What a list of lines says, for a failed test's message. */
    public static String all(final List<String> lines) {
        return String.join("\n", lines);
    }
}
