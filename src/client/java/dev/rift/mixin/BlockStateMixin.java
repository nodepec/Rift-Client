package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** XRay: blocks it hides must not shade the ores they surround. It answers first, as Iris replaces an answer given at the end. */
@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 500)
abstract class BlockStateMixin {
	@Inject(method = "getShadeBrightness", at = @At("HEAD"), cancellable = true)
	private void rift$noShade(CallbackInfoReturnable<Float> cir) {
		if (Modules.XRAY.isActive()) cir.setReturnValue(1f);
	}
}
