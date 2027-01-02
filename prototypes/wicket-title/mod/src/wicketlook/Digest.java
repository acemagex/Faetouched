package wicketlook;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.management.JMException;
import javax.management.ObjectName;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.registries.DataPackRegistriesHooks;

/** What a running world holds, and what it left on the disk, as sorted lines, to lay an opening beside the castle against a normal one. */
final class Digest {
    static volatile boolean plant;

    private Digest() {}

    /** On the world's own server. */
    static void tables(MinecraftServer s, String label) {
        List<String> o = new ArrayList<>();
        ModConfigSpec.ConfigValue<Boolean> planted = plant ? firstBoolean() : null;
        if (planted != null) planted.set(!planted.get());
        try {
            for (Registry<?> r : BuiltInRegistries.REGISTRY) numbers(r, o);
            s.registryAccess().registries().forEach(e -> { tags(e.value(), o); for (var k : e.value().keySet()) o.add("key " + e.key().location() + " " + k); });
            s.reloadableRegistries().get().registries().forEach(e -> { for (var k : e.value().keySet()) o.add("reloadable " + e.key().location() + " " + k); });
            RegistryOps<JsonElement> ops = s.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            // which of two recipes for the same things wins goes by their order
            Map<Object, List<ResourceLocation>> order = new LinkedHashMap<>();
            for (RecipeHolder<?> h : s.getRecipeManager().getRecipes()) {
                o.add("recipe " + h.id() + " " + h.value().getClass().getName() + " " + hash(ops, h));
                order.computeIfAbsent(BuiltInRegistries.RECIPE_TYPE.getKey(h.value().getType()), k -> new ArrayList<>()).add(h.id());
            }
            int slots = slots(s.getRecipeManager().getRecipes().size());
            order.forEach((k, v) -> o.add("order " + k + " " + Integer.toHexString(withoutChance(v, slots).hashCode())));
            for (AdvancementHolder a : s.getAdvancements().getAllAdvancements()) holds("advancement " + a.id(), Advancement.CODEC, ops, a.value(), o);
            DataPackRegistriesHooks.getDataPackRegistriesWithDimensions().forEach(r -> dataPacks(s.registryAccess(), r, o));
            LootDataType.values().forEach(t -> loot(s.reloadableRegistries().get(), t, o));
            for (ResourceLocation f : s.getFunctions().getFunctionNames()) o.add("function " + f);
            for (ModConfig c : ModConfigs.getConfigSet(ModConfig.Type.SERVER)) {
                o.add("config " + c.getFileName() + " loaded " + (c.getLoadedConfig() != null));
                if (c.getSpec() instanceof ModConfigSpec m) values(c.getFileName(), m.getValues(), o);
            }
            spectre(o);
            write("tables-" + label, o);
        } finally { if (planted != null) planted.set(!planted.get()); }
    }

    /**
     * KubeJS puts the recipes into a hash map from several threads at once (RecipesKubeEvent.applyChanges). Two that share a slot of it then stand
     * in the order in which their threads came, at every reading of a world's data by anybody. Those are put in the order of their names; all else stays as it is.
     */
    private static List<ResourceLocation> withoutChance(List<ResourceLocation> ids, int slots) {
        List<ResourceLocation> o = new ArrayList<>(ids);
        for (int from = 0, to; from < o.size(); from = to) {
            for (to = from + 1; to < o.size() && slot(o.get(to), slots) == slot(o.get(from), slots); ) to++;
            Collections.sort(o.subList(from, to));
        }
        return o;
    }

    /** As java.util.HashMap does it. */
    private static int slot(ResourceLocation id, int slots) { int h = id.hashCode(); return (h ^ h >>> 16) & slots - 1; }
    private static int slots(int things) { int n = 16; while (things > n * 3 / 4) n *= 2; return n; }

    /** SpectreLib keeps settings of its own beside the loader's. */
    private static void spectre(List<String> o) {
        if (!ModList.get().isLoaded("spectrelib")) return;
        try {
            Class<?> tracker = Class.forName("com.illusivesoulworks.spectrelib.config.SpectreConfigTracker");
            Map<?, ?> byMod = (Map<?, ?>) tracker.getMethod("getConfigsByMod").invoke(tracker.getField("INSTANCE").get(null));
            for (Object of : byMod.values()) for (Object set : ((Map<?, ?>) of).values()) for (Object c : (Collection<?>) set) {
                Object data = c.getClass().getMethod("getActiveConfigData").invoke(c);
                o.add("config spectrelib " + c.getClass().getMethod("getFileName").invoke(c) + " = " + (data == null ? "none" : ((UnmodifiableConfig) data).valueMap()));
            }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static <T> void dataPacks(RegistryAccess from, RegistryDataLoader.RegistryData<T> d, List<String> o) { registry(from, d.key(), d.elementCodec(), o); }
    private static <T> void loot(RegistryAccess from, LootDataType<T> t, List<String> o) { registry(from, t.registryKey(), t.codec(), o); }
    private static <T> void registry(RegistryAccess from, ResourceKey<? extends Registry<T>> key, Codec<T> codec, List<String> o) {
        RegistryOps<JsonElement> ops = from.createSerializationContext(JsonOps.INSTANCE);
        from.<T>registry(key).ifPresent(r -> r.entrySet().forEach(e -> holds("holds " + key.location() + " " + e.getKey().location(), codec, ops, e.getValue(), o)));
    }
    /** What it would read as in a data pack. One that can't be told is named, so that saves.js says how many were not compared. */
    private static <T> void holds(String what, Codec<T> codec, RegistryOps<JsonElement> ops, T it, List<String> o) {
        String told = null;
        try { told = codec.encodeStart(ops, it).result().map(JsonElement::toString).orElse(null); } catch (RuntimeException | StackOverflowError e) { /* named below */ }
        o.add(told == null ? "untold " + what : what + " " + Integer.toHexString(told.hashCode()));
    }

    private static String hash(RegistryOps<JsonElement> ops, RecipeHolder<?> h) {
        try { return Integer.toHexString(Recipe.CODEC.encodeStart(ops, h.value()).result().map(JsonElement::toString).orElse("not encoded").hashCode()); } catch (RuntimeException e) { return e.getClass().getSimpleName(); }
    }
    private static <T> void numbers(Registry<T> r, List<String> o) { for (T t : r) o.add("id " + r.key().location() + " " + r.getKey(t) + " " + r.getId(t)); }
    private static <T> void tags(Registry<T> r, List<String> o) {
        r.getTags().forEach(p -> {
            List<String> m = new ArrayList<>();
            p.getSecond().forEach(h -> m.add(h.unwrapKey().map(k -> k.location().toString()).orElse("?")));
            Collections.sort(m);
            o.add("tag " + r.key().location() + " " + p.getFirst().location() + " " + m.size() + " " + Integer.toHexString(m.hashCode()));
        });
    }
    private static void values(String file, UnmodifiableConfig c, List<String> o) {
        for (var e : c.valueMap().entrySet()) {
            if (e.getValue() instanceof UnmodifiableConfig u) values(file + "/" + e.getKey(), u, o);
            else if (e.getValue() instanceof ModConfigSpec.ConfigValue<?> v) o.add("config " + file + " " + e.getKey() + " = " + value(v));
        }
    }
    private static String value(ModConfigSpec.ConfigValue<?> v) { try { return String.valueOf(v.get()); } catch (RuntimeException e) { return e.getClass().getSimpleName(); } }
    private static ModConfigSpec.ConfigValue<Boolean> firstBoolean() {
        for (ModConfig c : ModConfigs.getConfigSet(ModConfig.Type.SERVER)) if (c.getLoadedConfig() != null && c.getSpec() instanceof ModConfigSpec m) { var v = find(m.getValues()); if (v != null) return v; }
        throw new IllegalStateException("no server setting to plant a fault in");
    }
    private static ModConfigSpec.ConfigValue<Boolean> find(UnmodifiableConfig c) {
        for (Object v : c.valueMap().values()) {
            if (v instanceof ModConfigSpec.BooleanValue b && b.getSpec().restartType() == ModConfigSpec.RestartType.NONE) return b;
            if (v instanceof UnmodifiableConfig u) { var r = find(u); if (r != null) return r; }
        }
        return null;
    }

    /** What stands in the chat: a player must read the same as after a normal opening, and nothing from the castle. */
    @SuppressWarnings("unchecked")
    static void chat(String label) {
        try {
            Field f = ChatComponent.class.getDeclaredField("allMessages");
            f.setAccessible(true);
            List<String> o = new ArrayList<>();
            for (GuiMessage m : (List<GuiMessage>) f.get(Minecraft.getInstance().gui.getChat())) o.add("chat " + m.content().getString().replace('\n', ' '));
            write("chat-" + label, o);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** After the save was closed: level.dat, whatever the player owns, has done or has reached, what mods keep, and the list of files. */
    static void saved(String save) {
        Path d = Path.of("saves", save);
        List<String> o = new ArrayList<>();
        try (Stream<Path> l = Files.walk(d)) {
            for (Path p : l.filter(Files::isRegularFile).toList()) {
                String at = d.relativize(p).toString().replace('\\', '/');
                o.add("file " + at);
                // land and creatures are left out: they change with every tick
                if (at.matches("(.*/)?(region|entities|poi)/.*") || at.endsWith("_old") || at.endsWith(".lock")) continue;
                if (at.equals("level.dat")) lines("level", NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap()), o);
                else if (at.startsWith("playerdata/") && at.endsWith(".dat")) lines("player", NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap()), o);
                else if (at.endsWith(".dat")) packed(at, p, o);
                else if (at.endsWith(".json")) json(at, JsonParser.parseString(Files.readString(p)), o);
                else if (at.matches(".*\\.(toml|snbt|txt|json5|cfg|properties)")) for (String t : Files.readString(p).split("\r?\n")) o.add(at + ": " + t);
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        write("saved-" + save, o);
    }

    /** So many lands of the game's own side there were at the last count. */
    static int lands;

    /** After a world was closed: how many worlds, servers and players the game still holds, once all that nobody needs was thrown away. */
    static long kept(String save) {
        try {
            String all = (String) ManagementFactory.getPlatformMBeanServer().invoke(new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram", new Object[] {new String[0]}, new String[] {String[].class.getName()});
            List<String> lines = all.lines().map(String::strip).toList();
            Files.write(Path.of("wicketlook", "kept-" + save + ".txt"), lines.subList(0, Math.min(400, lines.size())), StandardCharsets.UTF_8);
            StringBuilder o = new StringBuilder();
            for (String c : List.of("client.multiplayer.ClientLevel", "server.level.ServerLevel", "client.server.IntegratedServer", "client.renderer.LevelRenderer", "client.player.LocalPlayer", "world.level.chunk.LevelChunk"))
                o.append(c.substring(c.lastIndexOf('.') + 1)).append(' ').append(lines.stream().map(l -> l.split("\\s+")).filter(l -> l.length > 3 && l[3].equals("net.minecraft." + c)).map(l -> l[1]).findFirst().orElse("0")).append(", ");
            lands = Integer.parseInt(o.substring("ClientLevel ".length(), o.indexOf(",")));
            String[] total = lines.get(lines.size() - 1).split("\\s+");
            long mb = Long.parseLong(total[2]) >> 20;
            Scene.line("kept", "save", save, "what", o + "in all " + mb + " MB");
            return mb;
        } catch (JMException | IOException e) { throw new IllegalStateException(e); }
    }

    /** Who holds a land that should be gone can be read in a file then, with prototypes/performance/HeapHolders.java. */
    static String dumpedIfAny() {
        if (lands == 0) return "";
        Path to = Path.of("wicketlook", "kept.hprof");
        dump(to);
        return "written down in " + to.getFileName();
    }

    /** All that is reachable, for prototypes/performance/HeapHolders.java. Several GB, with the player's name and chat: it stays on the computer. */
    static void dump(Path to) {
        try {
            Files.deleteIfExists(to);
            ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).dumpHeap(to.toAbsolutePath().toString(), true);
            Scene.line("dump", "mb", Files.size(to) >> 20);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    private static void packed(String at, Path p, List<String> o) {
        try { lines(at, NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap()), o); } catch (IOException | RuntimeException e) { o.add(at + " can't be read as a table, " + p.toFile().length() + " bytes"); }
    }

    private static void json(String at, JsonElement j, List<String> o) {
        if (j instanceof JsonObject c) for (String k : c.keySet()) json(at + "/" + k, c.get(k), o);
        else o.add(at + " = " + j);
    }

    private static void lines(String at, Tag t, List<String> o) {
        if (t instanceof CompoundTag c) for (String k : c.getAllKeys()) lines(at + "/" + k, c.get(k), o);
        else if (t instanceof ListTag l) { o.add(at + " # " + l.size()); for (int i = 0; i < l.size(); i++) lines(at + "/" + i, l.get(i), o); }
        else o.add(at + " = " + t.getAsString());
    }

    private static void write(String name, List<String> o) {
        Collections.sort(o);
        try {
            Path f = Path.of("wicketlook", name + ".txt");
            Files.createDirectories(f.getParent());
            Files.write(f, o, StandardCharsets.UTF_8);
        } catch (IOException e) { throw new IllegalStateException(e); }
        Scene.line("written", "name", name, "lines", o.size());
    }
}
