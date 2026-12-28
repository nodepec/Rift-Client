package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** XRay: ores show every side. It answers first, as culling mods give their own answer early. */
@Mixin(value = Block.class, priority = 500)
abstract class BlockMixin {
	@Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
	private static void rift$xray(BlockState state, BlockState neighbour, Direction side, CallbackInfoReturnable<Boolean> cir) {
		if (Modules.XRAY.isActive()) cir.setReturnValue(Modules.XRAY.shows(state));
	}
}
