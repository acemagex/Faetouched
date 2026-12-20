package dev.acemagex.knack.run;

import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.Claims;
import dev.acemagex.heddle.api.Keep;
import dev.acemagex.heddle.api.WhenOutranked;
import dev.acemagex.knack.api.RunningKind;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Knack's two activity kinds (api-sketch-0.1.md, section 6; choice P1). */
public final class Kinds {

    /** {@code knack:run}: priority 0, no claims, so any number run side by side. */
    public static final ResourceLocation RUN = ResourceLocation.fromNamespaceAndPath("knack", "run");
    /** {@code knack:mode}: claims {@code heddle:attack} and {@code heddle:beat} at priority 10, paused when outranked. */
    public static final ResourceLocation MODE = ResourceLocation.fromNamespaceAndPath("knack", "mode");

    private Kinds() {
    }

    /** Kept through logout and travel; ended by death and a reload; survival only (the author's calls). */
    static ActivityRules.Builder knackRules() {
        return ActivityRules.builder().onLogout(Keep.KEEP).onChangeDimension(Keep.KEEP).onDeath(Keep.END).onReload(Keep.END).survivalOnly();
    }

    public static ActivityRules runRules() {
        return knackRules().build();
    }

    public static ActivityRules modeRules() {
        return knackRules().claims(Set.of(Claims.ATTACK, Claims.BEAT)).priority(10).whenOutranked(WhenOutranked.PAUSE).build();
    }

    public static ResourceLocation of(final RunningKind kind) {
        return kind == RunningKind.MODE ? MODE : RUN;
    }

    public static boolean isKnacks(final ResourceLocation kind) {
        return RUN.equals(kind) || MODE.equals(kind);
    }
}
