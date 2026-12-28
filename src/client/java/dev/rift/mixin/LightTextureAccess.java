package dev.rift.mixin;

import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LightTexture.class)
public interface LightTextureAccess {
	@Accessor("updateLightTexture")
	void rift$update(boolean wanted);
}
