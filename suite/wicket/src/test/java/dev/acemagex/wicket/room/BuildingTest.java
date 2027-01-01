package dev.acemagex.wicket.room;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.flight.Plan;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BuildingTest {

    @TempDir
    Path at;

    @BeforeAll
    static void game() {
        // the game's own classes ask NeoForge for the mods found at launch; here there are none
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static byte[] zip(final Map<String, String> files) throws IOException {
        final ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(all)) {
            for (final Map.Entry<String, String> e : files.entrySet()) {
                out.putNextEntry(new ZipEntry(e.getKey()));
                out.write(e.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return all.toByteArray();
    }

    private static List<String> files(final Path in) throws IOException {
        if (!Files.exists(in)) return List.of();
        try (var all = Files.walk(in)) {
            return all.filter(Files::isRegularFile).map(p -> in.relativize(p).toString().replace('\\', '/')).sorted().toList();
        }
    }

    @Test
    void wicketsOwnCastleIsACastle() throws IOException {
        final Path world = at.resolve("world");
        final Plan p = Building.put(at, world);
        assertEquals(p.distance(), Building.plan(world).distance(), "the game reads what the castle wrote");
        assertTrue(files(world).stream().anyMatch(n -> n.startsWith("region/r.")), files(world).toString());
    }

    /** What the author builds on and saves is the same castle, without the empty land one meets while flying about. */
    @Test
    void aCastleCanBeSavedAndPutUpAgain() throws IOException {
        final Path world = at.resolve("world"), own = at.resolve(Building.OWN);
        Building.put(at, world);
        final int all = Building.pack(world, own, Files.createDirectory(at.resolve("work")));
        final Path far = world.resolve("region/r.5.5.mca");
        try (RegionFile f = new RegionFile(new RegionStorageInfo("castle", Level.OVERWORLD, "region"), far, far.getParent(), false); DataOutputStream d = f.getChunkDataOutputStream(new ChunkPos(165, 165))) {
            NbtIo.write(new CompoundTag(), d);
        }
        final Path again = at.resolve("again");
        Building.put(at, again);
        assertFalse(files(again).contains("region/r.5.5.mca"));
        assertEquals(all, Building.pack(world, own, Files.createDirectory(at.resolve("work-2"))), "the empty chunk counts");
        assertEquals(all, Building.pack(again, own, Files.createDirectory(at.resolve("work-3"))), "some of it was lost");
        assertTrue(all >= 16, "only " + all + " chunks");
    }

    /** A building whose level.dat was lost is none that the game could open, and is somebody's work all the same. */
    @Test
    void whatLiesInTheWayIsKept() throws IOException {
        final Path world = at.resolve("saves/wickets_castle");
        assertNull(Building.aside(world), "nothing was there");
        for (final String work : List.of("the first", "the second")) {
            Files.createDirectories(world.resolve("region"));
            Files.writeString(world.resolve("region/r.0.0.mca"), work);
            final Path left = Building.aside(world);
            assertFalse(Files.exists(world), "its place is free");
            assertEquals(work, Files.readString(left.resolve("region/r.0.0.mca")));
        }
        assertEquals("the first", Files.readString(at.resolve("saves/wickets_castle-left-1/region/r.0.0.mca")), "the one before it is still there");
    }

    @Test
    void aFileCanPutNothingElsewhere() throws IOException {
        final Path world = at.resolve("deep/world");
        Building.put(at, at.resolve("first"));
        final String plan = Files.readString(at.resolve("first/castle.json"));
        Building.unpack(new ByteArrayInputStream(zip(Map.of("castle.json", plan, "region/r.0.0.mca", "", "../evil.txt", "", "region/../../r.0.0.mca", "", "level.dat", "", "datapacks/a.zip", "", "/region/r.1.1.mca", "", "region/r.0.0.mca.exe", ""))), world);
        assertEquals(List.of("castle.json", "region/r.0.0.mca"), files(world));
        assertEquals(List.of("world/castle.json", "world/region/r.0.0.mca"), files(at.resolve("deep")));
    }

    @Test
    void aBrokenOneWritesNothingAndWicketsTakesItsPlace() throws IOException {
        for (final Map<String, String> broken : List.of(Map.of("region/r.0.0.mca", ""), Map.of("castle.json", "{}", "region/r.0.0.mca", ""), Map.of("notes.txt", ""))) {
            final Path world = at.resolve("broken");
            assertThrows(Exception.class, () -> Building.unpack(new ByteArrayInputStream(zip(broken)), world), broken.toString());
            assertEquals(List.of(), files(world));
        }
        final Path own = at.resolve(Building.OWN);
        Files.createDirectories(own.getParent());
        Files.writeString(own, "no zip at all");
        Building.put(at, at.resolve("world"));
        assertTrue(files(at.resolve("world")).size() > 1);
    }
}
