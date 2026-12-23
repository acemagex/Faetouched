package dev.acemagex.heddle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Medium;
import dev.acemagex.heddle.api.Mergers;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.RuleTypes;
import dev.acemagex.heddle.medium.MediumService;
import dev.acemagex.heddle.merge.MergersImpl;
import dev.acemagex.heddle.outside.OutsideInstaller;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import java.lang.reflect.Field;
import net.minecraft.core.HolderLookup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Proves {@link HeddleApi#install(HeddleApi.Services)} accepts only callers in Heddle's module and
 * {@code dev.acemagex.heddle}, and refuses callers in any other package (B-114).
 */
class InstallTest {

    private HeddleApi.Services previous;

    @BeforeEach
    void saveAndClearServices() throws Exception {
        final Field field = servicesField();
        previous = (HeddleApi.Services) field.get(null);
        field.set(null, null);
    }

    @AfterEach
    void restoreServices() throws Exception {
        servicesField().set(null, previous);
    }

    private static Field servicesField() throws NoSuchFieldException {
        final Field field = HeddleApi.class.getDeclaredField("services");
        field.setAccessible(true);
        return field;
    }

    private static HeddleApi.Services stub(final TypeLookup types, final MergersImpl mergers, final MediumService medium,
            final Reader reader) {
        return new HeddleApi.Services() {
            @Override
            public RuleReader rules() {
                return reader;
            }

            @Override
            public RuleReader rules(final HolderLookup.Provider registries) {
                return reader;
            }

            @Override
            public RuleTypes types() {
                return types;
            }

            @Override
            public Mergers mergers() {
                return mergers;
            }

            @Override
            public Medium medium() {
                return medium;
            }

            @Override
            public dev.acemagex.heddle.api.ToolRules tools() {
                return new dev.acemagex.heddle.tool.ToolRulesImpl();
            }

            @Override
            public dev.acemagex.heddle.api.PlayerActions actions() {
                return new dev.acemagex.heddle.action.PlayerActionsImpl(tools());
            }

            @Override
            public dev.acemagex.heddle.api.Activities activities() {
                return null;                       // needs the game's attachment registry; install never asks for it
            }

            @Override
            public dev.acemagex.heddle.api.TimedInputs timedInputs() {
                return null;                       // built on the arbiter, as above
            }

            @Override
            public dev.acemagex.heddle.api.Targets targets() {
                return null;                       // 0.9.0: not reached by these tests
            }

            @Override
            public dev.acemagex.heddle.api.Describers describers() {
                return null;                       // 0.9.0: not reached by these tests
            }

            @Override
            public dev.acemagex.heddle.api.ZoneWatches zoneWatches() {
                return null;                       // 0.9.0: not reached by these tests
            }

            @Override
            public dev.acemagex.heddle.api.Effects effects() {
                return null;                       // 0.10.0: not reached by these tests
            }

            @Override
            public dev.acemagex.heddle.api.InputClaims inputClaims() {
                return null;                       // 0.11.0: not reached by these tests
            }

            @Override
            public dev.acemagex.heddle.api.ChunkHolds chunkHolds() {
                return null;                       // 0.22.0: not reached by these tests
            }

            @Override
            public dev.acemagex.heddle.api.StackParts parts() {
                return null;                       // 0.24.0: not reached by these tests
            }

            @Override
            public dev.acemagex.heddle.api.Worn worn() {
                return null;                       // 0.11.0: not reached by these tests
            }
        };
    }

    /**
     * Proves a call to {@link HeddleApi#install} from a class in another package ({@code dev.acemagex.heddle.outside})
     * is refused with {@link IllegalStateException}, leaves Heddle unloaded, and rejects even a null argument before
     * checking {@code impl} (B-114).
     */
    @Test
    void callFromAnotherPackageIsRefused() {
        final TypeLookup types = new TypeLookup();
        final MergersImpl mergers = new MergersImpl(type -> "test");
        final MediumService medium = new MediumService(level -> true, stack -> 0, stack -> stack);
        final Reader reader = new Reader(types, null);
        final HeddleApi.Services impl = stub(types, mergers, medium, reader);

        final IllegalStateException refused = assertThrows(IllegalStateException.class, () -> OutsideInstaller.install(impl));
        assertEquals("HeddleApi.install is Heddle's own", refused.getMessage());

        final IllegalStateException refusedNull = assertThrows(IllegalStateException.class, () -> OutsideInstaller.install(null));
        assertEquals("HeddleApi.install is Heddle's own", refusedNull.getMessage());

        assertThrows(IllegalStateException.class, HeddleApi::types, "a refused call must leave Heddle unloaded");
    }

    /**
     * Proves a call to {@link HeddleApi#install} from Heddle's own root package ({@code dev.acemagex.heddle}) installs
     * the services, a second call from the same package throws the already-installed message, and a call from another
     * package still fails with the caller-check message (B-114).
     */
    @Test
    void callFromHeddlesOwnPackageInstallsAndSecondCallThrows() {
        final TypeLookup types = new TypeLookup();
        final MergersImpl mergers = new MergersImpl(type -> "test");
        final MediumService medium = new MediumService(level -> true, stack -> 0, stack -> stack);
        final Reader reader = new Reader(types, null);
        final HeddleApi.Services impl = stub(types, mergers, medium, reader);

        HeddleApi.install(impl);
        assertSame(types, HeddleApi.types());
        assertSame(mergers, HeddleApi.mergers());
        assertSame(medium, HeddleApi.medium());
        assertSame(reader, HeddleApi.rules());

        final IllegalStateException second = assertThrows(IllegalStateException.class, () -> HeddleApi.install(impl));
        assertEquals("Heddle's services are already installed", second.getMessage());

        final IllegalStateException outside = assertThrows(IllegalStateException.class, () -> OutsideInstaller.install(impl));
        assertEquals("HeddleApi.install is Heddle's own", outside.getMessage());
    }
}
