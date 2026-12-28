package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
	@Inject(method = "renderFire", at = @At("HEAD"), cancellable = true)
	private static void rift$noFire(CallbackInfo ci) {
		if (Modules.NO_FIRE.isActive()) ci.cancel();
	}

	@Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true)
	private void rift$noTotem(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.totem)) ci.cancel();
	}
}
