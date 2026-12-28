package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Ambience: the camera asks here for the colours of the sky, clouds and fog. */
@Mixin(EnvironmentAttributeProbe.class)
abstract class EnvironmentProbeMixin {
	@ModifyReturnValue(method = "getValue", at = @At("RETURN"))
	private Object rift$color(Object real, EnvironmentAttribute<?> what, float partial) {
		return Modules.AMBIENCE.color(what, real);
	}
}
