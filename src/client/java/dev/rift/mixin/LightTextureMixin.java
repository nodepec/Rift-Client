package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.rift.module.Modules;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Fullbright: raises the lightmap's ambient light towards full white. */
@Mixin(LightTexture.class)
abstract class LightTextureMixin {
	/** AmbientLightFactor is the first float in the shader's LightmapInfo block. */
	@ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;"))
	private float rift$ambientFactor(float factor) {
		return Mth.lerp(Modules.FULLBRIGHT.amount(), factor, 1);
	}

	/** NoRender: the Darkness effect also dims the light in pulses. */
	@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
	private float rift$noDarkness(float amount) { return Modules.NO_RENDER.hides(Modules.NO_RENDER.blindness) ? 0 : amount; }

	/** AmbientColor is the second vec3. */
	@ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", ordinal = 1,
		target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;"))
	private Vector3fc rift$ambientColor(Vector3fc color) {
		float amount = Modules.FULLBRIGHT.amount();
		return amount == 0 ? color : new Vector3f(color).lerp(new Vector3f(1), amount);
	}
}
