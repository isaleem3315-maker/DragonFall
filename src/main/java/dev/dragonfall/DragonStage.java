package dev.dragonfall;

/** Ice and Fire style growth: five stages, 25 in-game days each. Plain Java so it is easy to tune and test. */
public final class DragonStage {
    public static final int DAY = 24000, DAYS_PER_STAGE = 25, MAX_DAYS = 125, RIDE_STAGE = 3, EGG_STAGE = 3;
    private static final float[] SIZE = {0.22f, 0.42f, 0.75f, 1.05f, 1.45f};
    private static final float[] HEALTH = {0.12f, 0.3f, 0.6f, 1.0f, 1.6f};
    private static final float[] DAMAGE = {0.2f, 0.4f, 0.7f, 1.0f, 1.35f};

    public static int stage(int days) { return Math.clamp(days / DAYS_PER_STAGE + 1, 1, 5); }

    /** Smoothly interpolates between stages so dragons grow a little every day. */
    private static float at(float[] table, int days) {
        float p = Math.clamp(days / (float) DAYS_PER_STAGE, 0f, 4f);
        int i = Math.min((int) p, 3);
        return table[i] + (table[i + 1] - table[i]) * (p - i);
    }
    public static float size(int days) { return at(SIZE, days); }
    public static float health(int days) { return at(HEALTH, days); }
    public static float damage(int days) { return at(DAMAGE, days); }
}
