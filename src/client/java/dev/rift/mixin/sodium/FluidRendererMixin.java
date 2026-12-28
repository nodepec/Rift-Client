package dev.rift.mixin.sodium;

import com.llamalad7.mixinextras.sugar.Local;
import dev.rift.module.Modules;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
abstract class FluidRendererMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
	private void rift$fluid(CallbackInfo ci, @Local(argsOnly = true) FluidState fluid) {
		if (Modules.XRAY.hides(fluid)) ci.cancel();
	}
}
