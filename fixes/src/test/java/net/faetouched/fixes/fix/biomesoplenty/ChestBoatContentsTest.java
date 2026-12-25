package net.faetouched.fixes.fix.biomesoplenty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Reads the real boat: alone it never saves its contents, and the mixin names it and adds the missing calls. That they
 * are applied, and the loss itself, need a game: the fault mod's {@code chest_boat} (fixes/docs/item-losses.md).
 */
class ChestBoatContentsTest {

    private static final String BOAT = "biomesoplenty/entity/ChestBoatBOP";
    private static final String VANILLA = "net/minecraft/world/entity/vehicle/ChestBoat";
    private static final String MIXIN = "net/faetouched/fixes/mixin/biomesoplenty/ChestBoatContentsMixin";
    private static final String HELPER = "net/faetouched/fixes/fix/biomesoplenty/ChestBoatContents";
    private static final String DESC = "(Lnet/minecraft/nbt/CompoundTag;)V";
    /** Each save method and the call the game's own chest boat makes in it. */
    private static final Map<String, String> CALLS = Map.of("addAdditionalSaveData", "addChestVehicleSaveData",
            "readAdditionalSaveData", "readChestVehicleSaveData");

    /** Everything the boat does in them, which is about its wood. */
    static final Map<String, List<String>> ONLY_THE_WOOD = Map.of(
            "addAdditionalSaveData", List.of("getModel", "getName", "putString"),
            "readAdditionalSaveData", List.of("contains", "getString", "byName", "ordinal", "valueOf", "set"));

    /** When this fails, look whether Biomes O' Plenty saves the contents itself; then retire the fix. */
    @Test
    void theBoatAloneForgetsItsContents() throws IOException {
        assertEquals(VANILLA, read(BOAT).superName);
        for (Map.Entry<String, List<String>> only : ONLY_THE_WOOD.entrySet()) {
            assertEquals(only.getValue(), calls(method(read(BOAT), only.getKey())), only.getKey());
        }
    }

    @Test
    void theGamesOwnBoatMakesTheCallsTheFixAdds() throws IOException {
        for (Map.Entry<String, String> call : CALLS.entrySet()) {
            assertTrue(calls(method(read(VANILLA), call.getKey())).contains(call.getValue()), call.getKey());
        }
        assertTrue(calls(method(read(HELPER), "save")).contains("addChestVehicleSaveData"));
        assertTrue(calls(method(read(HELPER), "load")).contains("readChestVehicleSaveData"));
    }

    /** Mixin only logs a target that does not exist, and the fix would still say that it is armed. */
    @Test
    void theMixinIsForThisBoat() throws IOException {
        assertEquals(List.of(BOAT.replace('/', '.')), targets(MIXIN));
    }

    @Test
    void savingSavesAndLoadingLoadsAtTheEndOfTheBoatsOwnMethods() throws IOException {
        assertEquals("save", addedTo(MIXIN, "addAdditionalSaveData"));
        assertEquals("load", addedTo(MIXIN, "readAdditionalSaveData"));
    }

    static Object targets(String mixin) throws IOException {
        return value(read(mixin).invisibleAnnotations.stream()
                .filter(annotation -> annotation.desc.endsWith("/Mixin;")).findFirst().orElseThrow(), "targets");
    }

    /** What the mixin calls at the end of this method of the boat. */
    static String addedTo(String mixin, String name) throws IOException {
        List<String> helpers = new ArrayList<>();
        for (MethodNode handler : read(mixin).methods) {
            for (AnnotationNode inject : handler.visibleAnnotations == null ? List.<AnnotationNode>of() : handler.visibleAnnotations) {
                if (inject.desc.endsWith("/Inject;") && ((List<?>) value(inject, "method")).contains(name + DESC)) {
                    assertEquals("TAIL", value((AnnotationNode) ((List<?>) value(inject, "at")).get(0), "value"));
                    helpers.addAll(calls(handler));
                }
            }
        }
        return String.join(",", helpers);
    }

    static MethodNode method(ClassNode type, String name) {
        return type.methods.stream().filter(method -> method.name.equals(name)).findFirst().orElseThrow();
    }

    static List<String> calls(MethodNode method) {
        List<String> names = new ArrayList<>();
        method.instructions.forEach(instruction -> {
            if (instruction instanceof MethodInsnNode call) {
                names.add(call.name);
            }
        });
        return names;
    }

    private static Object value(AnnotationNode annotation, String name) {
        return annotation.values.get(annotation.values.indexOf(name) + 1);
    }

    static ClassNode read(String type) throws IOException {
        try (InputStream in = ChestBoatContentsTest.class.getClassLoader().getResourceAsStream(type + ".class")) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }
}
