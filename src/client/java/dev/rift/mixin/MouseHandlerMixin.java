package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rift.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow @Final private Minecraft minecraft;

	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void rift$turn(LocalPlayer player, double dx, double dy, Operation<Void> original) {
		double s = Modules.ZOOM.mouseScale();
		if (Modules.FREECAM.isActive()) Modules.FREECAM.turn(dx * s, dy * s);
		else if (Modules.FREE_LOOK.turns()) Modules.FREE_LOOK.turn(dx * s, dy * s);
		else original.call(player, dx * s, dy * s);
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void rift$zoom(long window, double x, double y, CallbackInfo ci) {
		if (window == minecraft.getWindow().handle() && minecraft.screen == null && (Modules.ZOOM.scroll(y) || Modules.FREECAM.scroll(y))) ci.cancel();
	}
}
