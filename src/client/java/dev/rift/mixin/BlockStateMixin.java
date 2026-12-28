package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** XRay: blocks it hides must not shade the ores they surround. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateMixin {
	@ModifyReturnValue(method = "getShadeBrightness", at = @At("RETURN"))
	private float rift$noShade(float brightness) {
		return Modules.XRAY.isActive() ? 1 : brightness;
	}
}
