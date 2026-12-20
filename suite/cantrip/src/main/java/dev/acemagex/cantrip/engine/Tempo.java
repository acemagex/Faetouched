package dev.acemagex.cantrip.engine;

/**
 * A player's casting tempo [contract 2.7]: the recovery after a paid cast and the time until it is out of combat, on
 * the player's own clock. Kept on the player (M2b: its PlayerData), apart from the charges, which live on the staff (the
 * author, 2026-12-12: "They are stored on the staff.").
 */
public final class Tempo {

    private long recoveryUntil;
    private long combatUntil;

    /** The tempo a player had when they left. */
    public static Tempo of(final long recoveryUntil, final long combatUntil) {
        final Tempo t = new Tempo();
        t.recoveryUntil = recoveryUntil;
        t.combatUntil = combatUntil;
        return t;
    }

    public long recoveryUntil() {
        return recoveryUntil;
    }

    public long combatUntil() {
        return combatUntil;
    }

    public boolean recovering(final long now) {
        return now < recoveryUntil;
    }

    public void recover(final long now, final int recovery) {
        recoveryUntil = now + recovery;
    }

    public boolean inCombat(final long now) {
        return now < combatUntil;
    }

    public void pushCombat(final long now, final int linger) {
        combatUntil = Math.max(combatUntil, now + linger);
    }
}
