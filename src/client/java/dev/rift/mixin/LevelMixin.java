package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** TimeChanger. The single-player server is a Level too, and must keep the real time. */
@Mixin(Level.class)
abstract class LevelMixin {
	@ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
	private long rift$time(long time) {
		return (Object) this instanceof ClientLevel && Modules.TIME.isActive() ? Modules.TIME.time() : time;
	}
}
