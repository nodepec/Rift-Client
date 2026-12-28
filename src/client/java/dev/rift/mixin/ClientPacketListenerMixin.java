package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	/** The end of the method runs once, on the game's own thread. */
	@Inject(method = "handleSetTime", at = @At("TAIL"))
	private void rift$tps(ClientboundSetTimePacket packet, CallbackInfo ci) {
		Modules.TPS.onTime(packet.gameTime());
	}
}
