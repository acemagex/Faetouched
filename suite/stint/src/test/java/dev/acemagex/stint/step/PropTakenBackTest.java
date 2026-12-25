package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.DrawResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

/**
 * A prop taken back ({@code "take_back": true}, the default) leaves nothing of itself behind: neither its accuracy in the
 * score, nor its hold on an ideal place, nor its input, which the next prop uses. The real step runs here on a vein of two
 * blocks in the open, its context held in memory.
 */
class PropTakenBackTest {

    private static final BlockPos LOW = new BlockPos(0, 64, 0);
    private static final List<BlockPos> VEIN = List.of(LOW, LOW.above());
    private static final TargetIdentity IDENTITY = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), Level.OVERWORLD, new TargetId.AtBlock(LOW));

    private static ServerLevel level;

    private final List<PropLine> props = new ArrayList<>();
    private SetProps.State state;
    private int held;
    private Double passed;

    @BeforeAll
    static void anOpenWorld() throws ReflectiveOperationException {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        final Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        level = (ServerLevel) ((Unsafe) f.get(null)).allocateInstance(OpenAir.class);
    }

    @BeforeEach
    void nothingSet() {
        props.clear();
        held = 64;
        passed = null;
    }

    @Test
    void itsAccuracyLeavesTheScore() {
        final SetProps.Settings s = settings(false);
        begin(s, 2);
        final Anchor.Face right = state.ideals().get(0);
        final Anchor.Face off = beside(right);
        for (int i = 0; i < 5; i++) {
            click(s, off);
            assertEquals(1, state.accuracy().size());
            click(s, off);
            assertEquals(List.of(), state.accuracy(), "taken back, round " + i);
        }
        assertTrue(props.isEmpty());
        click(s, off);
        click(s, beside(state.ideals().get(1)));
        assertEquals(0.5, passed, 0.01, "two props half a block off their places score a half, however often one was taken back");
    }

    @Test
    void itsPlaceIsFreeAgain() {
        final SetProps.Settings s = settings(false);
        begin(s, 2);
        final Anchor.Face right = state.ideals().get(0);
        click(s, right);
        click(s, right);
        assertEquals(List.of(), state.taken());
        click(s, right);
        click(s, state.ideals().get(1));
        assertEquals(1, passed, 1e-9, "both on their marks");
    }

    @Test
    void onlyItsOwnAccuracyAndPlaceGo() {
        final SetProps.Settings s = settings(false, 0.4);
        begin(s, 3);
        final Anchor.Face astray = farFrom(state.ideals());
        click(s, astray);                       // scores 0 and takes no place
        click(s, state.ideals().get(2));
        click(s, state.ideals().get(0));
        assertEquals(List.of(2, 0), state.taken());
        click(s, state.ideals().get(2));
        assertEquals(List.of(0), state.taken());
        assertEquals(List.of(0.0, 1.0), state.accuracy());
        assertEquals(2, state.set());
        click(s, astray);
        assertEquals(List.of(0), state.taken(), "a prop that took no place leaves the others'");
        assertEquals(List.of(1.0), state.accuracy());
    }

    @Test
    void itsInputServesTheNextProp() {
        final SetProps.Settings s = settings(true);
        begin(s, 2);
        held = 2;
        click(s, state.ideals().get(0));
        assertEquals(1, held);
        click(s, state.ideals().get(0));
        click(s, state.ideals().get(0));
        assertEquals(1, held, "set again, the prop takes no second input");
        assertNull(passed);
        click(s, state.ideals().get(1));
        assertEquals(0, held);
        assertEquals(1, passed, 1e-9, "two inputs are enough for two props");
    }

    @Test
    void theStoredStateKeepsTheSpareInput() {
        final SetProps.Settings s = settings(true);
        begin(s, 2);
        click(s, state.ideals().get(0));
        click(s, state.ideals().get(0));
        final var json = SetProps.State.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        assertEquals(state, SetProps.State.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        assertEquals(new SetProps.State(3, 1), SetProps.State.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"count\":3,\"set\":1}")).getOrThrow(), "one stored before");
    }

    // ---- the step's world, in memory ---------------------------------------------------------------------------------

    private static SetProps.Settings settings(final boolean each) {
        return settings(each, 1);
    }

    private static SetProps.Settings settings(final boolean each, final double radius) {
        return new SetProps.Settings(new PropModel.Model(ResourceLocation.parse("test:heddle_prop/spike")), Optional.empty(), 2, 0, 0, PropPose.DEFAULT, 0,
                Optional.empty(), each, true, 0, true, true, radius);
    }

    private void begin(final SetProps.Settings s, final int count) {
        state = new SetProps.State(count, 0, SetProps.ideals(s, VEIN, VeinFaces.full(level), count), List.of(), List.of());
        assertEquals(count, state.ideals().size());
    }

    private void click(final SetProps.Settings s, final Anchor.Face at) {
        new SetProps().act(new StepAct<>(context(s), new SetProps.Place(at.pos(), at.face(), at.u(), at.v()), ActSource.SERVER));
    }

    /** The cell beside one on its own face: half a block away on a grid of 2. */
    private static Anchor.Face beside(final Anchor.Face f) {
        return new Anchor.Face(f.pos(), f.face(), 1 - f.u(), f.v());
    }

    /** A cell at least half a block from every one of these places. */
    private static Anchor.Face farFrom(final List<Anchor.Face> places) {
        for (final BlockPos p : VEIN) {
            for (final Direction d : Direction.values()) {
                if (VEIN.contains(p.relative(d))) continue;
                for (int c = 0; c < 4; c++) {
                    final Anchor.Face f = VeinFaces.cell(p, d, 2, c % 2, c / 2);
                    if (places.stream().allMatch(o -> o.world().distanceTo(f.world()) >= 0.5)) return f;
                }
            }
        }
        throw new AssertionError("no cell half a block from " + places);
    }

    @SuppressWarnings("unchecked")
    private StepContext<SetProps.Settings, SetProps.State> context(final SetProps.Settings s) {
        final RecordView record = (RecordView) Proxy.newProxyInstance(RecordView.class.getClassLoader(), new Class<?>[] {RecordView.class}, (self, m, args) -> switch (m.getName()) {
            case "identity" -> IDENTITY;
            case "target" -> new Target(IDENTITY, VEIN);
            default -> throw new AssertionError(m.getName());
        });
        return (StepContext<SetProps.Settings, SetProps.State>) Proxy.newProxyInstance(StepContext.class.getClassLoader(), new Class<?>[] {StepContext.class}, (self, m, args) -> {
            switch (m.getName()) {
                case "level": return level;
                case "record": return record;
                case "step": return "spikes";
                case "settings": return s;
                case "now": return 100L;
                case "props": return List.copyOf(props);
                case "setProp": props.add((PropLine) args[0]); return null;
                case "removeProp": props.removeIf(l -> l.key().equals(args[1])); return null;
                case "pass": passed = (Double) args[0]; return null;
                case "touch", "refuse": return null;
                case "draw":
                    final int want = (Integer) args[0];
                    if (held < want) return new DrawResult.Lacking(held, want);
                    held -= want;
                    return new DrawResult.Drawn(List.of());
                case "state":
                    if (args == null) return state;
                    state = (SetProps.State) args[0];
                    return null;
                default: throw new AssertionError(m.getName());
            }
        });
    }

    /** A loaded world of air, made without its constructor. */
    private static final class OpenAir extends ServerLevel {
        private OpenAir() {
            super(null, null, null, null, null, null, null, false, 0, List.of(), false, null);
        }

        @Override
        public boolean isLoaded(final BlockPos pos) {
            return true;
        }

        @Override
        public BlockState getBlockState(final BlockPos pos) {
            return Blocks.AIR.defaultBlockState();
        }
    }
}
