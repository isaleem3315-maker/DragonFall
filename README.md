# Dragonfall

Dragonfall is a **Fabric mod for Minecraft 26.3** (Java 25). The Minecraft version, Fabric Loader version, and Fabric API version are set in `gradle.properties`; `fabric.mod.json` also declares the `~26.3` game dependency. This is not a Forge or NeoForge build.

## Build and GitHub upload

**Windows:** double-click `BUILD.bat`. It finds or offers to install JDK 25, builds the mod, copies the distributable JAR into `OUTPUT`, then commits and pushes the project to the configured Git remote. On the first upload only, it asks for the URL of an empty GitHub repository and, if Git has no identity configured, a commit name and email. GitHub authentication is handled by Git Credential Manager / your installed Git setup; no password or token is stored in this project.

To build without pushing, run `set "DRAGONFALL_SKIP_PUSH=1" && BUILD.bat` from Command Prompt, or run `gradlew.bat clean build --no-daemon` directly. On Linux/macOS, use `./gradlew build` with JDK 25. The JAR is written to `build/libs/`; Windows copies it to `OUTPUT/`. Build diagnostics are written to `build_log.txt`.

The GitHub Actions workflow builds on every push and can also be started manually from the repository's Actions tab. It uses Temurin JDK 25.

## Crimson Knight

The Crimson Knight is a persistent optional boss. A cartographer can give you an Arena Chart when you sneak-use the villager while holding 12 emeralds. Use the chart in the Overworld to create the underground arena; follow the red-lit ladder shaft to the altar and interact with it to summon the boss. His attacks have telegraphs, parryable openings, and a posture-break stun. The fight rewards dragonsteel and experience.

The Knight uses a custom nine-bone mesh. Its bind-pose pivots and single continuous, narrow crimson blade with sharp points at both ends (no separate spearheads or crossguards) are stored in `src/main/resources/assets/dragonfall/mesh/crimson_knight.bin`. The deterministic standard-library mesh builder is `tools/build_crimson_knight_mesh.py`; rerun it after changing that model. Its base mesh is kept in `tools/crimson_knight_base.bin`.

## Dragons (all wild ones are hostile)

Ember, Frost, Storm, Moss, Sand, Tide, Void. Stages 1-5, 25 in-game days per stage.
Stage 1 is harmless, 2+ attacks, 3+ flies, builds a nest, can be ridden and drops an egg.
Drops scale with stage: scales, dragonbone, flesh, heart (3+), skull (4+), egg (3+, wild only).

## Taming (hatching only)

1. Craft an Incubator (2 gold, 5 cobblestone). Right-click it with a dragon egg.
2. Feed it fuel (each item = 2 of the 10 steps): Ember netherrack, Frost packed ice, Storm copper block,
   Moss moss block, Sand sandstone, Tide prismarine, Void crying obsidian. About 6 minutes.
3. When hearts appear, right-click with an empty hand. The hatchling is yours.

Dragon Meal = +1 day of age. Meat heals. Dragon Staff cycles wander / sit / follow.
Sneak + empty hand: stage, age, health, fed. Dragon Flute calls your dragons.

## Riding (stage 3+)

Empty hand to mount. W fly where you look (look down to dive, up to climb), Space rise,
let go to hover, sprint to go faster, G breath, Sneak to dismount (gives slow falling).

## World and gear

Biomes: Ashlands, Frost Forest, Storm Hills, Moss Forest, Scorched Dunes, Tide Marsh, Void Wastes.
Creatures: Fire Wolf, Snow Deer, Mountain Ram, Moss Ox, Glow Moth, Sand Jackal, Void Stalker,
Ash Boar, Tide Turtle, Crystal Fox.
10 special weapons (right click), 9 armor sets (full set + R), 5 trinkets, silver and sapphire ore, dragonsteel.

`gen.py` rebuilds the generated world/assets and requires the matching `26.3-data` and `26.3-assets` branches in sibling folders `../mc_data` and `../mc_assets`.

**Asset note:** armor textures are recolored from Minecraft's netherite textures. Check the rights and platform rules before publicly redistributing the project or its assets.

A Minecraft-style concept render is included at `artwork/crimson_knight_voxel_preview.png`. It is a visual preview, not an in-game screenshot.
