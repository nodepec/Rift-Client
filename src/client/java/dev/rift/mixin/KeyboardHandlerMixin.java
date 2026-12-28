package dev.rift.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.module.Modules;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Module keys, as events rather than once a tick, so a quick tap is never missed. */
@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
	@Shadow @Final private Minecraft minecraft;

	@Inject(method = "keyPress", at = @At("HEAD"))
	private void rift$key(long window, int action, KeyEvent event, CallbackInfo ci) {
		if (window != minecraft.getWindow().handle()) return;
		if (action == InputConstants.RELEASE) Modules.keyUp(event.key());
		// F3 with another key is a game shortcut.
		else if (action == InputConstants.PRESS && minecraft.screen == null && minecraft.player != null
			&& !InputConstants.isKeyDown(minecraft.getWindow(), InputConstants.KEY_F3)) Modules.keyDown(event.key());
	}
}
