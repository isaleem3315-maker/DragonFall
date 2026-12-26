package dev.dragonfall;

/** Everything that makes one dragon kind different from another. */
public enum Species {
    // id, scale, health, damage, speed, wing length, neck pitch, horns, spines, incubator fuel
    EMBER("ember", 1.85f, 200, 14, 0.26, 30, -0.35f, 2, 5, "minecraft:netherrack"),
    FROST("frost", 1.6f, 220, 12, 0.23, 26, -0.55f, 4, 8, "minecraft:packed_ice"),
    STORM("storm", 1.2f, 160, 11, 0.32, 38, -0.20f, 1, 3, "minecraft:copper_block"),
    MOSS("moss", 1.7f, 260, 10, 0.19, 22, -0.10f, 3, 6, "minecraft:moss_block"),
    SAND("sand", 2.15f, 420, 15, 0.17, 28, -0.30f, 2, 7, "minecraft:sandstone"),
    TIDE("tide", 1.5f, 230, 11, 0.24, 32, -0.45f, 3, 9, "minecraft:prismarine"),
    VOID("void", 2.0f, 240, 15, 0.29, 36, -0.25f, 4, 6, "minecraft:crying_obsidian");

    public final String id, fuel;
    public final float scale, neckPitch;
    public final double health, damage, speed;
    public final int wing, horns, spines;

    Species(String id, float scale, double health, double damage, double speed, int wing, float neckPitch, int horns, int spines, String fuel) {
        this.id = id; this.scale = scale; this.health = health; this.damage = damage; this.speed = speed;
        this.wing = wing; this.neckPitch = neckPitch; this.horns = horns; this.spines = spines; this.fuel = fuel;
    }
}
