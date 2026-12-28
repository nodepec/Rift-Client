package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.rift.module.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	/** The second call draws the coloured line; the first is the dark backing of high-contrast mode. */
	@ModifyArg(method = "renderBlockOutline", index = 6, at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/renderer/LevelRenderer;renderHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;DDDLnet/minecraft/client/renderer/state/BlockOutlineRenderState;IF)V"))
	private int rift$outline(int color) {
		return Modules.BLOCK_OUTLINE.isActive() ? Modules.BLOCK_OUTLINE.color() : color;
	}

	@ModifyArg(method = "renderBlockOutline", index = 7, at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/renderer/LevelRenderer;renderHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;DDDLnet/minecraft/client/renderer/state/BlockOutlineRenderState;IF)V"))
	private float rift$outlineWidth(float width) {
		return Modules.BLOCK_OUTLINE.width(width);
	}

	/** NoRender: without this the sky stays black while blind. */
	@ModifyReturnValue(method = "doesMobEffectBlockSky", at = @At("RETURN"))
	private boolean rift$sky(boolean blocked) { return blocked && !Modules.NO_RENDER.hides(Modules.NO_RENDER.blindness); }

	/** Just before the game adds its own shapes for the frame. Not inside that call, as some mods skip it when the game has none. */
	@Inject(method = "renderLevel", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/debug/DebugRenderer;emitGizmos(Lnet/minecraft/client/renderer/culling/Frustum;DDDF)V"))
	private void rift$frame(CallbackInfo ci, @Local(argsOnly = true) DeltaTracker delta, @Local(argsOnly = true) Camera camera) {
		Modules.frame(camera.position(), delta.getGameTimeDeltaPartialTick(true));
	}
}
