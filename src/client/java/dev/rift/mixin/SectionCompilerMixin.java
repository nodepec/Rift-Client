package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rift.module.Modules;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** XRay leaves blocks out here, so plants and other blocks without full sides go too. */
@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
	@WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
	private RenderShape rift$block(BlockState state, Operation<RenderShape> original) {
		return Modules.XRAY.hides(state) ? RenderShape.INVISIBLE : original.call(state);
	}

	@WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;isEmpty()Z"))
	private boolean rift$fluid(FluidState fluid, Operation<Boolean> original) {
		return Modules.XRAY.hides(fluid) || original.call(fluid);
	}
}
