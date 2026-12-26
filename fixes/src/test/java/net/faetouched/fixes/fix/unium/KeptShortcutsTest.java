package net.faetouched.fixes.fix.unium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Holds the names {@link KeptShortcuts} relies on against Unium's own jar; none of its code is run. */
class KeptShortcutsTest {

    private static final List<String> LEFT_OUT = List.of(
            "Preview", "Flight", "Resend", "Farsight", "Xaero", "JourneyMap", "FtbChunks", "Bobby", "EarlySend",
            "MovePlayerZone", "PlayerChunkPackets", "CompanionChunkWaits");

    /**
     * Unium is on CurseForge only, where this build takes nothing from: the jar is the one {@code UNIUM_JAR} names, or
     * the one in the pack's own mods folder. Without either (a clean clone, GitHub) these tests are skipped, and the
     * fix's line in the log at every start is what tells.
     */
    private static Path jar() throws IOException {
        final String named = System.getenv("UNIUM_JAR");
        if (named != null) {
            return Path.of(named);
        }
        final Path mods = Path.of("..", "minecraft", "mods");
        if (Files.isDirectory(mods)) {
            try (DirectoryStream<Path> found = Files.newDirectoryStream(mods, "unium-neoforge-1.21.1-2.1.jar")) {
                for (Path jar : found) {
                    return jar;
                }
            }
        }
        return null;
    }

    private static InputStream open(String name) throws IOException {
        final Path jar = jar();
        assumeTrue(jar != null, "no Unium jar here: set UNIUM_JAR");
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            final ZipEntry entry = zip.getEntry(name);
            assertNotNull(entry, name + " is not in " + jar);
            return new ByteArrayInputStream(zip.getInputStream(entry).readAllBytes());
        }
    }

    private static ClassNode companion() throws IOException {
        try (InputStream in = open(KeptShortcuts.COMPANION.replace('.', '/') + ".class")) {
            final ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    private static MethodNode method(ClassNode owner, String name) {
        return owner.methods.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
    }

    @Test
    void uniumListsEveryMixinThatIsKept() throws IOException {
        final Set<String> listed = new HashSet<>();
        try (InputStream in = open(KeptShortcuts.CONFIG)) {
            final JsonObject config = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String list : List.of("mixins", "client")) {
                final JsonArray entries = config.getAsJsonArray(list);
                for (JsonElement entry : entries) {
                    listed.add(entry.getAsString());
                }
            }
        }
        for (String name : KeptShortcuts.SHORTCUTS) {
            assertTrue(listed.contains(name), name);
        }
        for (String name : KeptShortcuts.REPAIRS) {
            assertTrue(listed.contains(name), name);
        }
    }

    /** Unium applies a mixin beside C2ME only if its own companion list names it. */
    @Test
    void uniumsCompanionListNamesThem() throws IOException {
        final Set<String> named = new HashSet<>();
        for (AbstractInsnNode insn : method(companion(), "<clinit>").instructions) {
            if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof String text) {
                named.add(text);
            }
        }
        for (String name : KeptShortcuts.SHORTCUTS) {
            assertTrue(named.contains(name), name);
        }
    }

    @Test
    void theAnswerIsKeptWhereItIsSet() throws IOException {
        final ClassNode companion = companion();
        final FieldNode choice = companion.fields.stream().filter(f -> f.name.equals(KeptShortcuts.CHOICE)).findFirst().orElseThrow();
        assertEquals("Ljava/lang/Boolean;", choice.desc);
        assertTrue((choice.access & Opcodes.ACC_STATIC) != 0);
        assertEquals(0, choice.access & Opcodes.ACC_FINAL);

        // It is asked first, and worked out only when empty: read, stored, never written elsewhere.
        int reads = 0;
        int writes = 0;
        for (MethodNode m : companion.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof FieldInsnNode field && field.name.equals(KeptShortcuts.CHOICE)) {
                    assertEquals("dhFixesOnly", m.name);
                    if (field.getOpcode() == Opcodes.GETSTATIC) {
                        reads++;
                    } else {
                        writes++;
                    }
                }
            }
        }
        assertEquals(1, reads);
        assertEquals(1, writes);
    }

    @Test
    void nothingOfItsPreviewsOrFlightIsKept() {
        for (String name : KeptShortcuts.SHORTCUTS) {
            for (String part : LEFT_OUT) {
                assertFalse(name.contains(part), name);
            }
        }
    }
}
