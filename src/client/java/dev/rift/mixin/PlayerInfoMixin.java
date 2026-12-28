package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** NameProtect. */
@Mixin(PlayerInfo.class)
abstract class PlayerInfoMixin {
	@ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
	private PlayerSkin rift$plainSkin(PlayerSkin skin) { return Modules.NAME_PROTECT.hidesSkin((PlayerInfo) (Object) this) ? DefaultPlayerSkin.getDefaultSkin() : skin; }
}
