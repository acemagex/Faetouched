package dev.acemagex.gobo.client;

import com.lowdragmc.lowdraglib2.configurator.accessors.TypesAccessor;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.ui.Configurator;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunctionConfig;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.HDRGradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.configurator.NumberFunctionConfigurator;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.CurveConfig;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Offers {@link SpellColour} in the dropdown of every field that takes a colour over a life. Photon lists only the kinds that a
 * field's annotation names; this maker of rows is asked before Photon's (a higher priority) and hands Photon's own row a longer
 * list. No mixin.
 */
@LDLRegisterClient(name = "spell_colour_choice", registry = "ldlib2:configurator_accessor", priority = 100)
public final class SpellColourChoice extends TypesAccessor<NumberFunction> {

    public SpellColourChoice() {
        super(NumberFunction.class);
    }

    @Override
    public NumberFunction defaultValue(final Field field, final Class<?> type) {
        return NumberFunction.constant(0);
    }

    @Override
    public Configurator create(final String name, final Supplier<NumberFunction> supplier, final Consumer<NumberFunction> consumer, final boolean forceUpdate, final Field field, final Object owner) {
        final NumberFunctionConfig own = field.getAnnotation(NumberFunctionConfig.class);
        final List<Class<? extends NumberFunction>> types = Arrays.asList(own.types());
        return new NumberFunctionConfigurator(name, supplier, consumer, forceUpdate, types.contains(Gradient.class) || types.contains(HDRGradient.class) ? new Longer(own) : own);
    }

    @SuppressWarnings("ClassExplicitlyAnnotation")
    private record Longer(NumberFunctionConfig own) implements NumberFunctionConfig {
        @Override
        public Class<? extends NumberFunction>[] types() {
            final Class<? extends NumberFunction>[] t = Arrays.copyOf(own.types(), own.types().length + 1);
            t[t.length - 1] = SpellColour.class;
            return t;
        }

        @Override
        public float min() {
            return own.min();
        }

        @Override
        public float max() {
            return own.max();
        }

        @Override
        public float wheelDur() {
            return own.wheelDur();
        }

        @Override
        public double defaultValue() {
            return own.defaultValue();
        }

        @Override
        public ConfigNumber.Type numberType() {
            return own.numberType();
        }

        @Override
        public CurveConfig curveConfig() {
            return own.curveConfig();
        }

        @Override
        public Class<? extends Annotation> annotationType() {
            return NumberFunctionConfig.class;
        }
    }
}
