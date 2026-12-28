package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow private boolean detached;
	@Shadow protected abstract void setRotation(float yaw, float pitch);
	@Shadow protected abstract void setPosition(Vec3 position);

	@Inject(method = "setup", at = @At("TAIL"))
	private void rift$freecam(Level level, Entity entity, boolean third, boolean mirrored, float partial, CallbackInfo ci) {
		if (!Modules.FREECAM.isActive()) return;
		detached = true;
		setRotation(Modules.FREECAM.yaw, Modules.FREECAM.pitch);
		setPosition(Modules.FREECAM.position(partial));
	}

	/** Changes how far the camera asks to go. The game still stops it at walls. */
	@ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
	private float rift$distance(float vanilla) {
		return Modules.CAMERA_DISTANCE.apply(vanilla);
	}
}
