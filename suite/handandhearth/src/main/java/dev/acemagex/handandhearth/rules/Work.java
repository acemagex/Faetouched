package dev.acemagex.handandhearth.rules;

import java.util.Map;

/** One piece of work: its process, how far it is, and what has gathered in this stage. What a half-worked piece remembers. */
public record Work(String process, String stage, Map<String, Long> doses) {

    public Work {
        doses = Map.copyOf(doses);
    }

    public long dose(final String name) {
        return doses.getOrDefault(name, 0L);
    }
}
