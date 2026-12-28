package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Block.class)
abstract class BlockMixin {
	@ModifyReturnValue(method = "shouldRenderFace", at = @At("RETURN"))
	private static boolean rift$xray(boolean shown, BlockState state, BlockState neighbour, Direction side) {
		return Modules.XRAY.isActive() ? Modules.XRAY.shows(state) : shown;
	}
}
