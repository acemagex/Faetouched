package dev.acemagex.stint.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.Scenes;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.step.BeatStep;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.RecallState;
import dev.acemagex.stint.step.RecallStep;
import dev.acemagex.stint.step.SetProps;
import dev.acemagex.stint.step.Web;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

/**
 * A sequence may have two steps of one type, one after the other. A client half is told of every step of a record in turn
 * ({@code ClientMap.tell}), so the later one, not begun, comes right after the open one: it must leave the open one's scene
 * alone, or that step has no picks and nothing to see, and cannot be played. The real client halves run here, on a client
 * made without its constructor, with no player and no level.
 */
class SameTypeTwiceTest {

    private static final TargetIdentity VEIN = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), Level.OVERWORLD, new TargetId.AtBlock(new BlockPos(1, 2, 3)));

    private Object clientBefore;
    private Object servicesBefore;

    @BeforeEach
    void aClientWithNoWorld() throws ReflectiveOperationException {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        final Field u = Unsafe.class.getDeclaredField("theUnsafe");
        u.setAccessible(true);
        clientBefore = field(Minecraft.class, "instance").get(null);
        servicesBefore = field(HeddleClientApi.class, "services").get(null);
        field(Minecraft.class, "instance").set(null, ((Unsafe) u.get(null)).allocateInstance(Minecraft.class));
        final Scenes scenes = (Scenes) Proxy.newProxyInstance(Scenes.class.getClassLoader(), new Class<?>[] {Scenes.class},
                (self, method, args) -> method.getReturnType() == Optional.class ? Optional.empty() : null);
        field(HeddleClientApi.class, "services").set(null, Proxy.newProxyInstance(Scenes.class.getClassLoader(), new Class<?>[] {HeddleClientApi.Services.class},
                (self, method, args) -> method.getName().equals("scenes") ? scenes : null));
    }

    @AfterEach
    void asItWas() throws ReflectiveOperationException {
        field(Minecraft.class, "instance").set(null, clientBefore);
        field(HeddleClientApi.class, "services").set(null, servicesBefore);
    }

    @Test
    void theOpenPropsStayBesideALaterStepOfProps() throws ReflectiveOperationException {
        playsBoth(SetPropsClient.INSTANCE, SetProps.ID, "open", new CompoundTag());
    }

    @Test
    void theOpenMemoryStaysBesideALaterOne() throws ReflectiveOperationException {
        playsBoth(RecallClient.INSTANCE, RecallStep.ID, "drawn", new CompoundTag());
    }

    @Test
    void theOpenCarvingStaysBesideALaterOne() throws ReflectiveOperationException {
        final CompoundTag t = new CompoundTag();
        t.putInt("res", 1);
        playsBoth(CarveClient.INSTANCE, CarveStep.ID, "open", t);
    }

    @Test
    void theOpenWebStaysBesideALaterBeat() throws ReflectiveOperationException {
        final BeatClient beat = new BeatClient(key -> Optional.empty());
        final CompoundTag web = new CompoundTag();
        new Web(List.of(new Anchor.Face(BlockPos.ZERO, Direction.UP, 0, 0), new Anchor.Face(BlockPos.ZERO, Direction.UP, 1, 1)), List.of(0.5F)).write(web);
        tell(beat, step("a", BeatStep.ID, StepState.PENDING, web), step("b", BeatStep.ID, StepState.PENDING, null));
        assertEquals("a", drawnStep(beat, "drawn"), "the first web is drawn while it is played");
        tell(beat, step("a", BeatStep.ID, StepState.PASSED, web), step("b", BeatStep.ID, StepState.PENDING, web));
        assertEquals("b", drawnStep(beat, "drawn"));
        // a beat on the whole vein, begun after one along a web: the web of the first is over
        tell(beat, step("a", BeatStep.ID, StepState.PASSED, web), step("b", BeatStep.ID, StepState.PENDING, new CompoundTag()));
        assertTrue(held(beat, "drawn").isEmpty(), "a begun beat with no web takes the old web away");
        tell(beat, step("a", BeatStep.ID, StepState.PASSED, web), step("b", BeatStep.ID, StepState.PASSED, new CompoundTag()));
        assertTrue(held(beat, "drawn").isEmpty(), "and it stays away once that beat is over");
    }

    /** The first memory's last right answer comes in the same summary that opens the second: its highlight runs on all the same. */
    @Test
    void theLastHighlightOutlivesItsStep() throws ReflectiveOperationException {
        final RecallClient recall = RecallClient.INSTANCE;
        tell(recall, step("a", RecallStep.ID, StepState.PENDING, memory(1)), step("b", RecallStep.ID, StepState.PENDING, null));
        assertEquals("a", drawnStep(recall, "drawn"));
        tell(recall, step("a", RecallStep.ID, StepState.PASSED, memory(2)), step("b", RecallStep.ID, StepState.PENDING, memory(0)));
        assertEquals("b", drawnStep(recall, "drawn"));
        final Object second = held(recall, "drawn").get(VEIN.asKey());
        assertEquals(new BlockPos(1, 2, 3).above(2), highlighted(second), "the last answer's place is still highlighted");
        // the second's own first answer takes over from it
        tell(recall, step("a", RecallStep.ID, StepState.PASSED, memory(2)), step("b", RecallStep.ID, StepState.PENDING, memory(1)));
        assertEquals(new BlockPos(1, 2, 3).above(1), highlighted(second));
        tell(recall, step("a", RecallStep.ID, StepState.PASSED, memory(2)), step("b", RecallStep.ID, StepState.SKIPPED, null));
        assertTrue(held(recall, "drawn").isEmpty());
    }

    /** A memory's shown data with this many right answers, each a block above the last, and a highlight of ten ticks. */
    private static CompoundTag memory(final int answers) {
        final CompoundTag t = new CompoundTag();
        final List<Anchor.Face> at = new java.util.ArrayList<>();
        for (int i = 1; i <= answers; i++) at.add(new Anchor.Face(new BlockPos(1, 2, 3).above(i), Direction.UP, 0.5F, 0.5F));
        RecallState.writeFaces(t, "ans", at);
        final byte[] right = new byte[answers];
        java.util.Arrays.fill(right, (byte) 1);
        t.putByteArray("right", right);
        t.putInt("hl", 0xFF40C040);
        t.putByte("hl_ticks", (byte) 10);
        return t;
    }

    private static BlockPos highlighted(final Object drawn) throws ReflectiveOperationException {
        final Object h = field(drawn.getClass(), "highlight").get(drawn);
        return h == null ? null : ((Anchor.Face) field(h.getClass(), "at").get(h)).pos();
    }

    /** The first step open, then the second, then neither. */
    private static void playsBoth(final StepClient<?> client, final ResourceLocation type, final String field, final CompoundTag shown) throws ReflectiveOperationException {
        tell(client, step("a", type, StepState.PENDING, shown), step("b", type, StepState.PENDING, null));
        assertEquals("a", drawnStep(client, field), "the first is open, the second not begun");
        final Object first = held(client, field).get(VEIN.asKey());
        tell(client, step("a", type, StepState.PASSED, shown), step("b", type, StepState.PENDING, shown));
        assertEquals("b", drawnStep(client, field), "the first is done, the second open");
        final Object second = held(client, field).get(VEIN.asKey());
        assertFalse(first == second, "the second starts afresh");
        tell(client, step("a", type, StepState.PASSED, shown), step("b", type, StepState.PENDING, shown));
        assertTrue(second == held(client, field).get(VEIN.asKey()), "told again of the first, the second keeps what its client knew");
        tell(client, step("a", type, StepState.PASSED, shown), step("b", type, StepState.PASSED, shown));
        assertTrue(held(client, field).isEmpty(), "both are done");
    }

    private static ClientStep step(final String id, final ResourceLocation type, final StepState state, final CompoundTag shown) {
        return new ClientStep(id, type, state, OptionalDouble.empty(), OptionalLong.empty(), Optional.ofNullable(shown));
    }

    /** As {@code ClientMap.tell}: every step of the record in turn. */
    private static void tell(final StepClient<?> client, final ClientStep... steps) {
        final ClientRecord r = new ClientRecord(VEIN, ResourceLocation.parse("mypack:vein"), false, Optional.of(ResourceLocation.parse("mypack:seq")),
                List.of(steps), Map.of(), List.of(new BlockPos(1, 2, 3)), Set.of());
        for (final ClientStep s : steps) client.shown(new ClientStepQuery(r, s));
    }

    private static Map<?, ?> held(final StepClient<?> client, final String field) throws ReflectiveOperationException {
        return (Map<?, ?>) field(client.getClass(), field).get(client);
    }

    /** The ID of the step a client half draws on the vein, "none" when it draws none. */
    private static String drawnStep(final StepClient<?> client, final String field) throws ReflectiveOperationException {
        final Object o = held(client, field).get(VEIN.asKey());
        if (o == null) return "none";
        final Object s = field(o.getClass(), "step").get(o);
        return s instanceof ClientStep c ? c.id() : (String) s;
    }

    private static Field field(final Class<?> in, final String name) throws NoSuchFieldException {
        final Field f = in.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
