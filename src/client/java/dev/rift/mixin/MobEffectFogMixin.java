package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** NoRender: the fog of Blindness and Darkness. */
@Mixin(MobEffectFogEnvironment.class)
abstract class MobEffectFogMixin {
	@ModifyReturnValue(method = "isApplicable", at = @At("RETURN"))
	private boolean rift$noBlindness(boolean applies) { return applies && !Modules.NO_RENDER.hides(Modules.NO_RENDER.blindness); }
}
