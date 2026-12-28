package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
	/** Stops them here, not where they are made, as fireworks use the particle afterwards. */
	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void rift$noParticles(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.particles)) ci.cancel();
	}
}
