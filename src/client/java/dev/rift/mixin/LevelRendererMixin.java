package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	/** The second call draws the coloured line; the first is the dark backing of high-contrast mode. */
	@ModifyArg(method = "renderBlockOutline", index = 6, at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/renderer/LevelRenderer;renderHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;DDDLnet/minecraft/client/renderer/state/BlockOutlineRenderState;IF)V"))
	private int rift$outline(int color) {
		return Modules.BLOCK_OUTLINE.isActive() ? Modules.BLOCK_OUTLINE.color() : color;
	}
}
