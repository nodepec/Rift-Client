package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void rift$popups(CallbackInfo ci) {
		if (Modules.NO_RENDER.hides(Modules.NO_RENDER.popups)) ci.cancel();
	}
}
