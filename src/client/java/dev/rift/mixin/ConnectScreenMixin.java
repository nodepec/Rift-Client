package dev.rift.mixin;

import dev.rift.module.Tweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reconnect: remembers the server, also when it could not be reached. A server that sends you on to another is not the one you chose. */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin {
	@Inject(method = "startConnecting", at = @At("HEAD"))
	private static void rift$remember(Screen from, Minecraft mc, ServerAddress address, ServerData server, boolean quick, TransferState transfer, CallbackInfo ci) {
		if (transfer == null) Tweaks.Reconnect.remember(server);
	}
}
