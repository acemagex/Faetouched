package dev.acemagex.cantrip.engine;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * One stat a spell may carry [contract 2.3; sketch 6.1]: whether it is whole (rounded up) or kept to 0.01, and its floor
 * (none for knockback, whose negative strength pulls, contract 2.12). A radius is kept to 0.01, so 2.5 blocks stay 2.5. The built-in stats are Cantrip's.
 */
public record StatDef(ResourceLocation id, boolean whole, @Nullable BigDecimal floor) {

    private static final Map<ResourceLocation, StatDef> BUILT_IN = new LinkedHashMap<>();

    public static final ResourceLocation DAMAGE = add("damage", true, 0);
    public static final ResourceLocation RANGE = add("range", true, 1);
    public static final ResourceLocation RADIUS = add("radius", false, 0);
    public static final ResourceLocation DURATION = add("duration", true, 1);
    public static final ResourceLocation MAX_CHARGES = add("max_charges", true, 0);
    public static final ResourceLocation COOLDOWN = add("cooldown", true, 0);
    public static final ResourceLocation RECOVERY = add("recovery", true, 0);
    public static final ResourceLocation NUM_TARGETS = add("num_targets", true, 0);
    public static final ResourceLocation NUM_PROJECTILES = add("num_projectiles", true, 0);
    public static final ResourceLocation NUM_SUMMONS = add("num_summons", true, 0);
    public static final ResourceLocation MINION_HEALTH = add("minion_health", true, 0);
    public static final ResourceLocation MINION_DAMAGE = add("minion_damage", true, 0);
    public static final ResourceLocation MINION_DURATION = add("minion_duration", true, 0);
    public static final ResourceLocation PULSE = add("pulse", true, 1);
    public static final ResourceLocation SPEED = add("speed", false, 0);
    public static final ResourceLocation KNOCKBACK = add("knockback", false, null);
    public static final ResourceLocation CAST_TIME = add("cast_time", true, 1);
    public static final ResourceLocation HEAL = add("heal", true, 0);
    public static final ResourceLocation WARD = add("ward", true, 0);

    /** The recovery every spell has unless its data says otherwise (contract 2.7; choice 8.8's default). */
    public static final BigDecimal DEFAULT_RECOVERY = BigDecimal.TEN;

    private static ResourceLocation add(final String path, final boolean whole, @Nullable final Integer floor) {
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("cantrip", path);
        BUILT_IN.put(id, new StatDef(id, whole, floor == null ? null : BigDecimal.valueOf(floor)));
        return id;
    }

    public static Optional<StatDef> get(final ResourceLocation id) {
        return Optional.ofNullable(BUILT_IN.get(id));
    }

    public static Map<ResourceLocation, StatDef> all() {
        return Collections.unmodifiableMap(BUILT_IN);
    }
}
