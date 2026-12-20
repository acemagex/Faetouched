package net.faetouched.fixes.fix.attributesetter;

import java.util.function.Predicate;

/**
 * Fix {@code attributesetter_apothic_id}. AttributeSetter 2.3 sets its {@code isApothic} flag in
 * {@code commonSetup} from {@code ModList.get().isLoaded("attributeslib")}, which was Apothic
 * Attributes' mod id on 1.20. On 1.21.1 the mod id is {@code apothic_attributes}, so the flag
 * stays false and AttributeSetter's tooltip merger overwrites NeoForge's merged attribute tooltips.
 * This also accepts {@code apothic_attributes}, leaving the original answer intact when it is
 * already true.
 */
public final class ApothicCheck {

    public static final String APOTHIC_MOD_ID = "apothic_attributes";

    private ApothicCheck() {
    }

    /** True when AttributeSetter's own check already passed or {@code apothic_attributes} is loaded. */
    public static boolean apothicPresent(boolean original, Predicate<String> isLoaded) {
        return original || isLoaded.test(APOTHIC_MOD_ID);
    }
}
