package dev.rift.mixin.sodium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.rift.module.Modules;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** XRay with Sodium, which draws the world itself. Hooks are optional, as Sodium changes often. XRay says so if none is found. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap = false)
abstract class BlockRendererMixin {
	@Inject(method = "renderModel", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
	private void rift$block(CallbackInfo ci, @Local(argsOnly = true) BlockState state) {
		if (Modules.XRAY.hides(state)) ci.cancel();
	}

	/** Sodium takes a block's light from its neighbours, which are solid here, so ores would be nearly black. */
	@ModifyExpressionValue(method = "processQuad", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/model/MutableQuadViewImpl;emissive()Z"), remap = false, require = 0)
	private boolean rift$lit(boolean lit) {
		return lit || Modules.XRAY.isActive();
	}
}
