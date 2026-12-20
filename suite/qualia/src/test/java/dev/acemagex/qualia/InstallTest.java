package dev.acemagex.qualia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualiaApi;
import dev.acemagex.qualia.outside.OutsideInstaller;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.StackValues;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Proves {@link QualiaApi#install(QualiaApi.Services)} accepts only callers in Qualia's module and
 * {@code dev.acemagex.qualia}, and refuses callers in any other package (B-114).
 */
class InstallTest {

    private QualiaApi.Services previous;

    @BeforeEach
    void saveAndClearServices() throws Exception {
        final Field field = servicesField();
        previous = (QualiaApi.Services) field.get(null);
        field.set(null, null);
    }

    @AfterEach
    void restoreServices() throws Exception {
        servicesField().set(null, previous);
    }

    private static Field servicesField() throws NoSuchFieldException {
        final Field field = QualiaApi.class.getDeclaredField("services");
        field.setAccessible(true);
        return field;
    }

    private static QualiaCore coreWith(final Quale quale) {
        final Definitions definitions = new Definitions(TestQualia.reader(), Optional::empty);
        definitions.setServer(new QualeSet(List.of(quale)), Map.of());
        return new QualiaCore(TestQualia.shapes(), definitions, new StackValues(() -> null), () -> false);
    }

    /**
     * Proves a call to {@link QualiaApi#install} from a class in another package ({@code dev.acemagex.qualia.outside})
     * is refused with {@link IllegalStateException}, leaves Qualia unloaded, and rejects even a null argument before
     * checking {@code impl} (B-114).
     */
    @Test
    void callFromAnotherPackageIsRefused() {
        final Quale purity = TestQualia.quale("mypack:purity",
                "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}");
        final QualiaCore core = coreWith(purity);

        final IllegalStateException refused = assertThrows(IllegalStateException.class, () -> OutsideInstaller.install(core));
        assertEquals("QualiaApi.install is Qualia's own", refused.getMessage());

        final IllegalStateException refusedNull = assertThrows(IllegalStateException.class, () -> OutsideInstaller.install(null));
        assertEquals("QualiaApi.install is Qualia's own", refusedNull.getMessage());

        assertThrows(IllegalStateException.class, QualiaApi::qualia, "a refused call must leave Qualia unloaded");
    }

    /**
     * Proves a call to {@link QualiaApi#install} from Qualia's own root package ({@code dev.acemagex.qualia}) installs
     * the services, a second call from the same package throws the already-installed message, and a call from another
     * package still fails with the caller-check message (B-114).
     */
    @Test
    void callFromQualiasOwnPackageInstallsAndSecondCallThrows() {
        final Quale purity = TestQualia.quale("mypack:purity",
                "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}");
        final QualiaCore core = coreWith(purity);

        QualiaApi.install(core);
        assertSame(purity, QualiaApi.quale(purity.id()).orElseThrow());
        assertEquals(1, QualiaApi.qualia().size());

        final IllegalStateException second = assertThrows(IllegalStateException.class, () -> QualiaApi.install(core));
        assertEquals("Qualia's services are already installed", second.getMessage());

        final IllegalStateException outside = assertThrows(IllegalStateException.class, () -> OutsideInstaller.install(core));
        assertEquals("QualiaApi.install is Qualia's own", outside.getMessage());
    }
}
