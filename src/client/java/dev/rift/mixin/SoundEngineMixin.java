package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** SoundFilter. */
@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void rift$mute(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (Modules.SOUND_FILTER.mutes(sound.getIdentifier())) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
	}
}
