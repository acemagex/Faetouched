package dev.acemagex.cantrip.engine;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * One of Cantrip's events [contract 2.9; sketch 6.5]: its kind, the record it happened under, its parties and place,
 * and the fields its kind carries. A {@code SUMMON_LOST} carries a second record, the summon's own, for its owner and
 * spell ({@code summonRecord}); {@code record} is then the killing hit's when a Cantrip hit killed it.
 */
public record Event(Model.EventKind kind, CastRecord record, Optional<UUID> caster, Optional<UUID> target, Optional<Vec3> position,
        Optional<CastRecord> summonRecord, Fields fields) {

    /** What an event's kind carries beside its parties. Absent fields are empty. */
    public record Fields(Optional<ResourceLocation> element, Optional<ResourceLocation> status, Optional<Boolean> fresh,
            boolean assist, Optional<Boolean> sourceLiving, int raw, int resisted, double dealt, int stacks, Optional<String> reason,
            Optional<Vec3> from, Map<String, Object> extra) {
        public static final Fields NONE = new Fields(Optional.empty(), Optional.empty(), Optional.empty(), false, Optional.empty(), 0, 0, 0, 0,
                Optional.empty(), Optional.empty(), Map.of());

        public Fields {
            extra = Map.copyOf(extra);
        }

        /** The same fields with a reason: why a hit stopped, a summon was lost, a status or a break ended, what healed. */
        Fields why(final String because) {
            return new Fields(element, status, fresh, assist, sourceLiving, raw, resisted, dealt, stacks, Optional.of(because), from, extra);
        }

        Fields dealt(final double amount) {
            return new Fields(element, status, fresh, assist, sourceLiving, raw, resisted, amount, stacks, reason, from, extra);
        }

        Fields stacks(final int count) {
            return new Fields(element, status, fresh, assist, sourceLiving, raw, resisted, dealt, count, reason, from, extra);
        }

        Fields of(final ResourceLocation what) {
            return new Fields(Optional.of(what), status, fresh, assist, sourceLiving, raw, resisted, dealt, stacks, reason, from, extra);
        }

        Fields with(final String key, final Object value) {
            final Map<String, Object> all = new HashMap<>(extra);
            all.put(key, value);
            return new Fields(element, status, fresh, assist, sourceLiving, raw, resisted, dealt, stacks, reason, from, all);
        }
    }

    /** Who killed the summon a {@code SUMMON_LOST} is about, if anyone did and it is known. */
    Optional<UUID> killer() {
        return fields.extra().get(KILLER) instanceof UUID by ? Optional.of(by) : Optional.empty();
    }

    /** Who struck the blow a {@code HURT} is about: a summon for its own attack, whose caster is its owner; else the caster. */
    public Optional<UUID> striker() {
        return fields.extra().get(STRIKER) instanceof UUID by ? Optional.of(by) : caster;
    }

    static final String STRIKER = "striker";
    /** The {@code extra} key of {@link #killer}; and of whether a break was a weapon's. */
    static final String KILLER = "killer";
    static final String WEAPON = "weapon";

    /** The spell an event is about: a summon's loss is about the summon's spell, anything else about its record's. */
    public Optional<ResourceLocation> spell() {
        if (kind == Model.EventKind.SUMMON_LOST && summonRecord.isPresent()) return summonRecord.get().spell();
        return record.spell();
    }
}
