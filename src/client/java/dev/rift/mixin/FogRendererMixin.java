package dev.rift.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.rift.module.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NoRender: moves the fog out of sight just before it is handed to the shaders. */
@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	@Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;", ordinal = 0))
	private void rift$noFog(CallbackInfoReturnable<Vector4f> cir, @Local(argsOnly = true) Camera camera, @Local FogData fog) {
		var no = Modules.NO_RENDER;
		boolean open = camera.getFluidInCamera() == FogType.NONE;
		if (!no.hides(open ? no.fog : no.thickFog)) return;
		// Blindness and Darkness are fog too, and have a switch of their own.
		if (!no.hides(no.blindness) && camera.entity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) return;
		fog.environmentalStart = fog.renderDistanceStart = 1e6f;
		fog.environmentalEnd = fog.renderDistanceEnd = 1.1e6f;
	}
}
