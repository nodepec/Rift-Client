package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.rift.module.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float rift$zoom(float fov) {
		return Modules.ZOOM.apply(fov);
	}

	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void rift$noHurtCam(PoseStack pose, float partial, CallbackInfo ci) {
		if (Modules.NO_HURT_CAM.isActive()) ci.cancel();
	}

	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void rift$noHandInFreecam(CallbackInfo ci) {
		if (Modules.FREECAM.isActive()) ci.cancel();
	}
}
