package dev.acemagex.knack;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.SettingsRead;
import dev.acemagex.knack.behaviour.Behaviours;
import dev.acemagex.knack.data.ReadEnv;
import dev.acemagex.knack.test.TestFlat;
import dev.acemagex.knack.test.TestMode;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;

/**
 * What Knack's plain tests read with: a real Heddle reader over Heddle's built-ins and two test condition types
 * ({@code test:client_safe}, answering on a client, and {@code test:server_only}), Knack's two test behaviours and a
 * passive one ({@code test:passive}), and every sound under {@code minecraft:} existing.
 */
public final class TestEnv {

    public static final ResourceLocation CLIENT_SAFE = ResourceLocation.parse("test:client_safe");
    public static final ResourceLocation SERVER_ONLY = ResourceLocation.parse("test:server_only");
    private static final TypeLookup LOOKUP = new TypeLookup();
    public static final Reader RULES = rules();
    public static final Behaviours BEHAVIOURS = behaviours();

    private TestEnv() {
    }

    private static Reader rules() {
        final TypeLookup lookup = LOOKUP;
        Builtins.register(lookup);
        lookup.registerJava(RuleKind.CONDITION, CLIENT_SAFE, new ConditionType() {
            @Override
            public DataResult<Condition> parse(final JsonObject settings, final dev.acemagex.heddle.api.RuleReader reader) {
                return DataResult.success(new Fixed(settings, true));
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }
        });
        lookup.registerJava(RuleKind.CONDITION, SERVER_ONLY, (ConditionType) (settings, reader) -> DataResult.success(new Fixed(settings, false)));
        lookup.fixJava();
        return new Reader(lookup, null);
    }

    private static Behaviours behaviours() {
        final Behaviours b = new Behaviours(() -> null);
        b.behaviour(ResourceLocation.parse("knack:test_flat"), new TestFlat());
        b.behaviour(ResourceLocation.parse("knack:test_mode"), new TestMode());
        b.behaviour(ResourceLocation.parse("test:passive"), new Passive());
        // Knack's own behaviours (segments 3 and 4), so their files are read as a pack's would be
        b.behaviour(dev.acemagex.knack.behaviour.ramp.Ramp.ID, dev.acemagex.knack.behaviour.ramp.Ramp.INSTANCE);
        b.behaviour(dev.acemagex.knack.behaviour.burst.Burst.ID, dev.acemagex.knack.behaviour.burst.Burst.INSTANCE);
        b.freeze();
        return b;
    }

    public static ReadEnv env(final LogicalSide side) {
        return new ReadEnv(side, RULES, BEHAVIOURS::get, BEHAVIOURS::spec, BEHAVIOURS.ids(), id -> id.getNamespace().equals("minecraft"),
                t -> LOOKUP.condition(t).isPresent() || LOOKUP.quantity(t).isPresent() || LOOKUP.outcome(t).isPresent());
    }

    private static final net.minecraft.world.level.Level LEVEL = allocate();

    /** As Heddle's TestContexts: an empty Level subclass allocated without running a constructor; anything that reads it
     *  fails, so only rules that never read the level may be tested with it. */
    private static net.minecraft.world.level.Level allocate() {
        try {
            final org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
            cw.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_SUPER, "dev/acemagex/knack/TestLevel", null, "net/minecraft/world/level/Level", null);
            cw.visitEnd();
            final Class<?> c = java.lang.invoke.MethodHandles.lookup().defineClass(cw.toByteArray());
            final java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (net.minecraft.world.level.Level) ((sun.misc.Unsafe) f.get(null)).allocateInstance(c);
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** An empty rule context over that level. */
    public static dev.acemagex.heddle.api.RuleContext context() {
        return dev.acemagex.heddle.api.RuleContext.of(LEVEL).build();
    }

    public static JsonObject json(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    /** A condition answering yes, on a client or not as told. */
    record Fixed(JsonObject source, boolean client) implements Condition {
        @Override
        public Verdict test(final RuleContext ctx) {
            return Verdict.yes();
        }

        @Override
        public boolean answersOnClient() {
            return client;
        }
    }

    /** A never-activated behaviour costed per block, which may sit in a passive slot. */
    static final class Passive implements KnackBehaviour<Object> {
        @Override
        public BehaviourSpec spec() {
            return BehaviourSpec.builder(ActivationKind.NONE).costs(Set.of(CostWhen.BLOCK)).build();
        }

        @Override
        public DataResult<Object> settings(final SettingsRead read) {
            return DataResult.success(new Object());
        }
    }
}
