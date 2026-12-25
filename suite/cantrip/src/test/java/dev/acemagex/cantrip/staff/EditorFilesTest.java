package dev.acemagex.cantrip.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.DataReader;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.engine.Harness;
import dev.acemagex.cantrip.engine.Instruments;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.Pipeline;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A gem, a spell and all a staff needs, made and saved with the visualizer's magic editor ({@code editor/made/}, written by
 * {@code node visualizer/src/magic-editor/record.ts}): Cantrip's own loader reads every file, and its codecs the staff.
 */
class EditorFilesTest {

    private static final ResourceLocation SPELL = ResourceLocation.parse("cantrip_made:lance");

    /** The game's own items, and the component a cut gem carries: a plain test starts with neither. */
    @BeforeAll
    @SuppressWarnings("deprecation")   // unfreeze: NeoForge keeps it for its own registering, which no mod does here
    static void theGamesItems() {
        // The game's own classes ask NeoForge for the mods found at launch; here there are none.
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        final MappedRegistry<DataComponentType<?>> components = (MappedRegistry<DataComponentType<?>>) BuiltInRegistries.DATA_COMPONENT_TYPE;
        components.unfreeze();
        cutGem = Registry.register(components, ResourceLocation.parse("cantrip:cut_gem"), DataComponentType.<CutGem>builder().persistent(CutGem.CODEC).build());
        components.freeze();
    }

    private static DataComponentType<CutGem> cutGem;

    private static Path made(final String name) throws URISyntaxException {
        return Path.of(Objects.requireNonNull(EditorFilesTest.class.getResource("/editor/made/" + name), name).toURI());
    }

    @Test
    void cantripReadsWhatTheEditorSaved() throws IOException, URISyntaxException {
        final DataReader.Result r = DataReader.read(TestEnv.withFolder(made("data")), TestEnv.env());
        assertEquals(List.of(), r.log());
        assertEquals(List.of(), r.reports());
        final Definitions d = r.definitions();
        assertEquals(Optional.of(ResourceLocation.parse("cantrip_made:shard")), d.spells().get(SPELL).gem());
        assertTrue(d.gems().containsKey(ResourceLocation.parse("cantrip_made:shard")));

        final JsonElement text = JsonParser.parseString(Files.readString(made("staff.json")));
        final StaffData staff = StaffData.CODEC.parse(JsonOps.INSTANCE, text).getOrThrow();
        assertTrue(staff.readable() && staff.rest().isEmpty(), "every field is one Cantrip knows: " + staff.rest());
        assertEquals(text, StaffData.CODEC.encodeStart(JsonOps.INSTANCE, staff).getOrThrow());

        final GemStack gem = staff.faces().get(0).gem();
        assertFalse(gem.unreadable(), "a staff keeps a gem it can't read as it is, and that gem casts nothing: " + gem);
        assertEquals(d.gems().get(ResourceLocation.parse("cantrip_made:shard")).cut(), BuiltInRegistries.ITEM.getKey(gem.stack().getItem()));
        final CutGem cut = gem.stack().get(cutGem);
        assertEquals(CutGem.of(SPELL), cut, "and nothing beside it: " + cut);

        // The parts of that staff do what the author asked of them: three bolts of 6 - 40% + 50%, rounded up.
        final Loadout parts = new Loadout(1, staff.frame(), staff.wood(), staff.enchantment(),
                List.of(Loadout.Face.of(cut.spell(), staff.faces().get(0).glyph().orElseThrow())), List.of(), List.of());
        final ResolvedSpell spell = new Pipeline(TestEnv.REREAD, new Harness.Host(), new Instruments())
                .resolve(d, new UUID(0, 1), parts, 0, List.of(), 0, TestEnv::context).orElseThrow();
        assertEquals(ResolvedSpell.Design.DESIGNED, spell.design());
        assertEquals(7, spell.whole(ResourceLocation.parse("cantrip:damage"), 0));
        assertEquals(3, spell.whole(ResourceLocation.parse("cantrip:num_projectiles"), 0));
        assertEquals(30, spell.whole(ResourceLocation.parse("cantrip:range"), 0));
    }
}
