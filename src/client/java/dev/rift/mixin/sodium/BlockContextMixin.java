package dev.rift.mixin.sodium;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Ores show every side, though the blocks around them are only hidden, not gone. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext", remap = false)
abstract class BlockContextMixin {
	@ModifyReturnValue(method = "shouldDrawSide", at = @At("RETURN"), remap = false, require = 0)
	private boolean rift$side(boolean shown) {
		return shown || Modules.XRAY.isActive();
	}
}
