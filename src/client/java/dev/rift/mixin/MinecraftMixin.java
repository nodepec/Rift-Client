package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
	private boolean rift$esp(boolean glowing, Entity entity) {
		return glowing || Modules.ESP.outlines(entity);
	}

	/** In Freecam the body would act on whatever it faces, which you cannot see. ToolSaver holds back worn tools. */
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void rift$noAttack(CallbackInfoReturnable<Boolean> cir) {
		if (Modules.FREECAM.blocksClicks() || Modules.TOOL_SAVER.stops()) cir.setReturnValue(false);
	}

	@Inject(method = {"startUseItem", "pickBlock"}, at = @At("HEAD"), cancellable = true)
	private void rift$noUse(CallbackInfo ci) {
		if (Modules.FREECAM.blocksClicks()) ci.cancel();
	}

	@ModifyVariable(method = "continueAttack", at = @At("HEAD"), argsOnly = true)
	private boolean rift$noMining(boolean mining) {
		return mining && !Modules.FREECAM.blocksClicks() && !Modules.TOOL_SAVER.stops();
	}
}
