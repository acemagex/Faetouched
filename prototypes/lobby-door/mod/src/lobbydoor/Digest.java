package lobbydoor;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;

/** What a running save holds, and what it left on the disk, as sorted lines, to lay an opening beside the lobby against a normal one. */
final class Digest {
    static volatile boolean plant;

    private Digest() {}

    static void tables(MinecraftServer s, String label) {
        List<String> o = new ArrayList<>();
        ModConfigSpec.ConfigValue<Boolean> planted = plant ? firstBoolean() : null;
        if (planted != null) planted.set(!planted.get());
        try {
            for (Registry<?> r : BuiltInRegistries.REGISTRY) numbers(r, o);
            s.registryAccess().registries().forEach(e -> { tags(e.value(), o); for (var k : e.value().keySet()) o.add("key " + e.key().location() + " " + k); });
            s.reloadableRegistries().get().registries().forEach(e -> { for (var k : e.value().keySet()) o.add("reloadable " + e.key().location() + " " + k); });
            RegistryOps<JsonElement> ops = s.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            for (RecipeHolder<?> h : s.getRecipeManager().getRecipes()) o.add("recipe " + h.id() + " " + h.value().getClass().getName() + " " + hash(ops, h));
            for (ModConfig c : ModConfigs.getConfigSet(ModConfig.Type.SERVER)) {
                o.add("config " + c.getFileName() + " loaded " + (c.getLoadedConfig() != null));
                if (c.getSpec() instanceof ModConfigSpec m) values(c.getFileName(), m.getValues(), o);
            }
            OtherMods.settings(o);
            write("tables-" + label, o);
        } finally { if (planted != null) planted.set(!planted.get()); }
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

    /** level.dat, the player's own file and the list of files, after the save was closed. */
    static void saved(String save) {
        Path d = Path.of("saves", save);
        List<String> o = new ArrayList<>();
        try {
            lines("level", NbtIo.readCompressed(d.resolve("level.dat"), NbtAccounter.unlimitedHeap()), o);
            try (Stream<Path> l = Files.list(d.resolve("playerdata"))) { for (Path p : l.filter(x -> x.toString().endsWith(".dat")).toList()) lines("player", NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap()), o); }
            try (Stream<Path> l = Files.walk(d)) { for (Path p : l.filter(Files::isRegularFile).toList()) o.add("file " + d.relativize(p).toString().replace('\\', '/')); }
        } catch (IOException e) { throw new IllegalStateException(e); }
        write("saved-" + save, o);
    }

    private static void lines(String at, Tag t, List<String> o) {
        if (t instanceof CompoundTag c) for (String k : c.getAllKeys()) lines(at + "/" + k, c.get(k), o);
        else if (t instanceof ListTag l) { o.add(at + " # " + l.size()); for (int i = 0; i < l.size(); i++) lines(at + "/" + i, l.get(i), o); }
        else o.add(at + " = " + t.getAsString());
    }

    private static void write(String name, List<String> o) {
        Collections.sort(o);
        try {
            Path f = Path.of("lobbydoor", name + ".txt");
            Files.createDirectories(f.getParent());
            Files.write(f, o);
        } catch (IOException e) { throw new IllegalStateException(e); }
        Out.line("written", "name", name, "lines", o.size());
    }
}
