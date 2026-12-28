package dev.rift.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultiPlayerGameMode.class)
public interface GameModeAccess {
	@Accessor("destroyProgress")
	float rift$progress();

	@Accessor("destroyBlockPos")
	BlockPos rift$at();
}
