package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherEffectRenderer.class)
abstract class WeatherEffectRendererMixin {
	@Inject(method = {"render", "tickRainParticles"}, at = @At("HEAD"), cancellable = true)
	private void rift$noWeather(CallbackInfo ci) {
		if (Modules.NO_WEATHER.isActive()) ci.cancel();
	}

	/** WeatherChanger: also where the biome would have none. */
	@ModifyReturnValue(method = "getPrecipitationAt", at = @At("RETURN"))
	private Biome.Precipitation rift$falling(Biome.Precipitation real, Level level, BlockPos at) {
		return Modules.WEATHER.isActive() && level.canHaveWeather() ? Modules.WEATHER.falling() : real;
	}
}
