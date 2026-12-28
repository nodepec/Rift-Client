package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Where the game itself adds shapes for the coming frame. */
@Mixin(DebugRenderer.class)
abstract class DebugRendererMixin {
	@Inject(method = "emitGizmos", at = @At("HEAD"))
	private void rift$frame(Frustum frustum, double x, double y, double z, float partial, CallbackInfo ci) {
		Modules.frame(new Vec3(x, y, z));
	}
}
