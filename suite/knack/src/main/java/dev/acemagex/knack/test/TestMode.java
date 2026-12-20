package dev.acemagex.knack.test;

import com.mojang.serialization.DataResult;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.ActivationRequest;
import dev.acemagex.knack.api.ActivationResult;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.RunStart;
import dev.acemagex.knack.api.RunningKind;
import dev.acemagex.knack.api.SettingsRead;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/**
 * {@code knack:test_mode}, registered only under {@code -Dknack.test=true}: a toggle in {@link RunningKind#MODE}, for the
 * mode's claims, a stint's pause, one mode per player (R1) and an outcome ending the mode it takes off (R2). No settings.
 */
public final class TestMode implements KnackBehaviour<TestMode.Settings> {

    public record Settings() { }

    @Override
    public BehaviourSpec spec() {
        return BehaviourSpec.builder(ActivationKind.TOGGLE).running(RunningKind.MODE).sounds(Set.of("on", "off")).build();
    }

    @Override
    public DataResult<Settings> settings(final SettingsRead r) {
        if (!r.settings().keySet().isEmpty()) return DataResult.error(() -> "knack:test_mode has no settings");
        return DataResult.success(new Settings());
    }

    @Override
    public ActivationResult activated(final ActivationRequest<Settings> a) {
        if (a.runs().current().isPresent()) {
            a.runs().stop();
            return new ActivationResult.Stopped();
        }
        return switch (a.runs().start(OptionalLong.empty())) {
            case RunStart.Started st -> new ActivationResult.Started(Optional.of(st.run()));
            case RunStart.AlreadyRunning ar -> new ActivationResult.Ignored();
            case RunStart.Refused r -> new ActivationResult.Refused(r.reason());
        };
    }
}
