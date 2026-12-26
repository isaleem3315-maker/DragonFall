package dev.dragonfall.mixin;

import dev.dragonfall.Dragonfall;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Our biomes take over half of a similar vanilla biome's climate slot, so they always border sensible neighbours. */
@Mixin(OverworldBiomeBuilder.class)
public class OverworldBiomeMixin {
    @ModifyVariable(method = "addSurfaceBiome", at = @At("HEAD"), argsOnly = true)
    private ResourceKey<Biome> dragonfall$swap(ResourceKey<Biome> biome, Consumer<?> out, Climate.Parameter temperature,
            Climate.Parameter humidity, Climate.Parameter continentalness, Climate.Parameter erosion, Climate.Parameter weirdness) {
        if (weirdness.min() < 0) return biome;
        String name = biome == Biomes.SAVANNA ? "ashlands" : biome == Biomes.SNOWY_TAIGA ? "frost_forest"
                : biome == Biomes.WINDSWEPT_HILLS ? "storm_hills" : biome == Biomes.DARK_FOREST ? "moss_forest"
                : biome == Biomes.DESERT ? "scorched_dunes" : biome == Biomes.SWAMP ? "tide_marsh" : biome == Biomes.BADLANDS ? "void_wastes" : null;
        return name == null ? biome : ResourceKey.create(Registries.BIOME, Dragonfall.id(name));
    }
}
