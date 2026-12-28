package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** BetterTab. */
@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
	@ModifyExpressionValue(method = "getPlayerInfos", at = @At(value = "CONSTANT", args = "longValue=80"))
	private long rift$most(long vanilla) { return Modules.BETTER_TAB.most(vanilla); }

	@ModifyExpressionValue(method = "render", at = @At(value = "CONSTANT", args = "intValue=20"))
	private int rift$rows(int vanilla) { return Modules.BETTER_TAB.rows(vanilla); }

	@ModifyExpressionValue(method = "render", at = @At(value = "CONSTANT", args = "intValue=13"))
	private int rift$room(int vanilla) { return Modules.BETTER_TAB.room(vanilla); }

	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component rift$self(Component name, PlayerInfo who) { return Modules.BETTER_TAB.name(who, name); }

	@Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)
	private void rift$ping(GuiGraphics g, int width, int x, int y, PlayerInfo who, CallbackInfo ci) {
		if (Modules.BETTER_TAB.ping(g, x + width, y, who.getLatency())) ci.cancel();
	}
}
