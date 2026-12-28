package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Ambience: the colours of the ground. Mods that draw the world ask the biome for these too. */
@Mixin(Biome.class)
abstract class BiomeMixin {
	@ModifyReturnValue(method = "getWaterColor", at = @At("RETURN"))
	private int rift$water(int color) { return Modules.AMBIENCE.water(color); }

	@ModifyReturnValue(method = "getGrassColor", at = @At("RETURN"))
	private int rift$grass(int color) { return Modules.AMBIENCE.grass(color); }

	@ModifyReturnValue(method = "getFoliageColor", at = @At("RETURN"))
	private int rift$leaves(int color) { return Modules.AMBIENCE.leaves(color); }
}
