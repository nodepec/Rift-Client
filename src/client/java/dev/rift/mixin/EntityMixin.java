package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The outline is drawn in the team colour. */
@Mixin(Entity.class)
abstract class EntityMixin {
	@ModifyReturnValue(method = "getTeamColor", at = @At("RETURN"))
	private int rift$esp(int color) {
		Entity self = (Entity) (Object) this;
		return self.level().isClientSide() && Modules.ESP.outlines(self) ? Modules.ESP.color(self) : color;
	}
}
