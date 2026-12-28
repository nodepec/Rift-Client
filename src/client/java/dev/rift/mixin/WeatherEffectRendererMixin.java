package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.renderer.WeatherEffectRenderer;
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
}
