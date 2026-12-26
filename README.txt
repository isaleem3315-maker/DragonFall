Dragonfall Minecraft 26.3 world-generation fix — v3

Use this patch INSTEAD of the earlier worldgen fix v1 or v2.

Why v3 is different:
- Minecraft 26.3 moved configured-feature configuration inline to the root
  of each worldgen/feature JSON (no `config` wrapper).
- Minecraft 26.3 renamed Block State `Name` to `id`.
- gradle.properties is included with mod version 1.0.1 so the new output JAR
  is named dragonfall-1.0.1.jar (assuming the V8 build.gradle is installed).
  This makes it easier to distinguish from the previous 1.0.0 JAR.

Install:
1. Close Minecraft and Modrinth completely.
2. Extract this ZIP into the Dragonfall project ROOT (the folder containing
   build.gradle and BUILD.bat), preserving folders.
3. Replace files if Windows asks.
4. Double-click BUILD.bat.
5. Wait for BUILD SUCCESSFUL. If it fails, open build_log.txt and do NOT use
   the old OUTPUT JAR; the build script only replaces OUTPUT JARs after a
   successful build.
6. After success, OUTPUT should contain dragonfall-1.0.1.jar.
7. In the Modrinth profile mods folder, remove the old Dragonfall 1.0.0 JAR
   and copy in dragonfall-1.0.1.jar. Make sure only one Dragonfall JAR exists.
8. Launch Minecraft. Its mod list/log should show dragonfall 1.0.1.

Correct example feature file:
{
  "type": "minecraft:simple_block",
  "to_place": {
    "id": "dragonfall:fire_flower"
  }
}

This patch addresses the seven block_state_provider registry entries shown
in the provided log. It does not claim to fix other errors that may be
revealed after registry loading succeeds.
