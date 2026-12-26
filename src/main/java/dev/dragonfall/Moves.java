package dev.dragonfall;

/** Dragon attacks. warn is the tick the blow lands; total is the whole animation. */
public final class Moves {
    public enum Shape { FRONT, AROUND, LUNGE, ORB, THROW, LINE, AT_TARGET, FEAR, TORNADO, PULL }
    // animation ids used by DragonMesh
    public static final int BITE = 1, STOMP = 2, LUNGE = 3, CLAW = 4, TAIL = 5, ROAR = 6, SPIT = 7;

    public record Move(String name, int anim, int warn, int total, Shape shape, float reach, float power, boolean parry, boolean air) {}

    private static Move m(String n, int anim, int warn, int total, Shape s, float reach, float power, boolean parry, boolean air) {
        return new Move(n, anim, warn, total, s, reach, power, parry, air);
    }

    private static final Move CHOMP = m("Chomp", BITE, 14, 28, Shape.FRONT, 3.5f, 0.8f, true, true),
            STOMPM = m("Stomp", STOMP, 18, 34, Shape.AROUND, 5, 0.9f, false, false),
            LUNGEM = m("Lunge", LUNGE, 16, 32, Shape.LUNGE, 9, 0.85f, true, true),
            CLAWM = m("Claw", CLAW, 13, 26, Shape.FRONT, 3.5f, 0.65f, true, false),
            TAILM = m("Tail Whip", TAIL, 15, 30, Shape.AROUND, 4.5f, 0.7f, true, false);

    private static Move[] western(String orb, Move unique) {
        return new Move[]{CHOMP, m(orb, SPIT, 16, 30, Shape.ORB, 30, 0.7f, true, true), STOMPM, LUNGEM, CLAWM, unique};
    }

    public static Move[] of(Species s) {
        return switch (s) {
            case EMBER -> western("Fireball", m("Inferno Ring", ROAR, 26, 44, Shape.AROUND, 9, 1.0f, false, true));
            case FROST -> western("Ice Ball", m("Glacier Spikes", STOMP, 22, 40, Shape.LINE, 14, 1.0f, false, false));
            case STORM -> western("Spark Orb", m("Thunderstrike", ROAR, 24, 40, Shape.AT_TARGET, 30, 1.0f, false, true));
            case TIDE -> western("Water Orb", m("Tidal Surge", ROAR, 22, 40, Shape.AROUND, 8, 0.8f, false, true));
            case SAND -> new Move[]{CHOMP, TAILM, m("Throw", BITE, 16, 32, Shape.THROW, 3.5f, 0.7f, true, false), STOMPM,
                    m("Rock Spikes", CLAW, 20, 36, Shape.LINE, 14, 0.9f, false, false),
                    m("Earthquake", STOMP, 30, 50, Shape.AROUND, 12, 1.0f, false, false)};
            case MOSS -> new Move[]{m("Grab and Chomp", BITE, 18, 36, Shape.THROW, 4, 1.0f, false, true), TAILM, LUNGEM,
                    m("Dragon Fear", ROAR, 24, 40, Shape.FEAR, 14, 0.1f, false, true),
                    m("Wind Tornado", ROAR, 22, 40, Shape.TORNADO, 18, 0.7f, false, true)};
            case VOID -> new Move[]{m("Grab and Chomp", BITE, 18, 36, Shape.THROW, 4, 1.0f, false, true), TAILM, LUNGEM,
                    m("Dragon Fear", ROAR, 24, 40, Shape.FEAR, 14, 0.1f, false, true),
                    m("Void Rift", ROAR, 24, 44, Shape.PULL, 14, 0.8f, false, true)};
        };
    }
}
