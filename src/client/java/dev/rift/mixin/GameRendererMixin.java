package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.rift.module.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float rift$zoom(float fov, Camera camera, float partial, boolean world) {
		// The hand is drawn with a view of its own, and would fill the screen.
		return world ? Modules.ZOOM.apply(fov) : fov;
	}

	/** It would show what your body faces, not the camera. */
	@ModifyReturnValue(method = "shouldRenderBlockOutline", at = @At("RETURN"))
	private boolean rift$noOutlineInFreecam(boolean shown) {
		return shown && !Modules.FREECAM.blocksClicks();
	}

	/** NoRender: nausea wobbles the whole picture. */
	@ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
	private float rift$noNausea(float amount) { return Modules.NO_RENDER.hides(Modules.NO_RENDER.nausea) ? 0 : amount; }

	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void rift$noHurtCam(PoseStack pose, float partial, CallbackInfo ci) {
		if (Modules.NO_HURT_CAM.isActive()) ci.cancel();
	}

	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void rift$noHandInFreecam(CallbackInfo ci) {
		if (Modules.FREECAM.isActive()) ci.cancel();
	}
}
