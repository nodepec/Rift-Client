package dev.rift.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rift.module.Modules;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"))
	private void rift$handView(float partial, PoseStack pose, SubmitNodeCollector out, LocalPlayer player, int light, CallbackInfo ci) {
		var v = Modules.HAND_VIEW;
		if (!v.isActive()) return;
		pose.translate(v.x.get(), v.y.get(), v.z.get());
		// Shrink towards where hands sit, a little in front of the eye, not towards the eye itself.
		float s = (float) v.size.get();
		pose.translate(0, -0.5f * (1 - s), -0.7f * (1 - s));
		pose.scale(s, s, s);
	}
}
