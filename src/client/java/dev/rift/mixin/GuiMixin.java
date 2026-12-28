package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NoRender. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@Inject(method = "renderTextureOverlay", at = @At("HEAD"), cancellable = true)
	private void rift$pumpkin(GuiGraphics g, Identifier texture, float alpha, CallbackInfo ci) {
		String path = texture.getPath();
		if (path.contains("pumpkinblur") && Modules.NO_RENDER.hides(Modules.NO_RENDER.pumpkin) || path.contains("powder_snow") && Modules.NO_RENDER.hides(Modules.NO_RENDER.frost)) ci.cancel();
	}

	@Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
	private void rift$portal(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.portal)) ci.cancel();
	}

	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void rift$effects(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.effects)) ci.cancel();
	}

	@Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
	private void rift$vignette(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.vignette)) ci.cancel();
	}

	@Inject(method = "renderBossOverlay", at = @At("HEAD"), cancellable = true)
	private void rift$bossBars(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.bossBars)) ci.cancel();
	}

	@Inject(method = "renderScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void rift$scoreboard(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.scoreboard)) ci.cancel();
	}
}
