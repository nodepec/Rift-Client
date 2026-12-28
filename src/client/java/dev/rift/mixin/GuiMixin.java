package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.rift.module.Modules;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NoRender, Crosshair and BetterChat. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@Inject(method = "renderTextureOverlay", at = @At("HEAD"), cancellable = true)
	private void rift$pumpkin(GuiGraphics g, Identifier texture, float alpha, CallbackInfo ci) {
		String path = texture.getPath();
		if (path.contains("pumpkinblur") && Modules.NO_RENDER.hides(Modules.NO_RENDER.pumpkin) || path.contains("powder_snow") && Modules.NO_RENDER.hides(Modules.NO_RENDER.frost)) ci.cancel();
	}

	@Inject(method = "renderConfusionOverlay", at = @At("HEAD"), cancellable = true)
	private void rift$nausea(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.nausea)) ci.cancel();
	}

	@Inject(method = "renderTitle", at = @At("HEAD"), cancellable = true)
	private void rift$titles(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.titles)) ci.cancel();
	}

	@Inject(method = "renderSelectedItemName", at = @At("HEAD"), cancellable = true)
	private void rift$itemNames(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.itemNames)) ci.cancel();
	}

	/** Crosshair: in place of the picture only, so the attack indicator under it stays. */
	@WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void rift$crosshair(GuiGraphics g, RenderPipeline how, Identifier sprite, int x, int y, int w, int h, Operation<Void> original) {
		if (Modules.CROSSHAIR.isActive()) Modules.CROSSHAIR.guarded(() -> Modules.CROSSHAIR.draw(g));
		else original.call(g, how, sprite, x, y, w, h);
	}

	/** BetterChat can keep the chat when you leave a world. */
	@WrapOperation(method = "onDisconnected", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;clearMessages(Z)V"))
	private void rift$keepChat(ChatComponent chat, boolean history, Operation<Void> original) {
		if (!Modules.BETTER_CHAT.keeps()) original.call(chat, history);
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
