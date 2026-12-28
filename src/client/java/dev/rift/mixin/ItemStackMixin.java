package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import java.util.Optional;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	/** NoRender: only pictures ask this. */
	@ModifyReturnValue(method = "hasFoil", at = @At("RETURN"))
	private boolean rift$glint(boolean shines) { return shines && !Modules.NO_RENDER.hides(Modules.NO_RENDER.glint); }

	@ModifyReturnValue(method = "getTooltipImage", at = @At("RETURN"))
	private Optional<TooltipComponent> rift$contents(Optional<TooltipComponent> image) {
		return image.isPresent() ? image : Modules.TOOLTIPS.picture((ItemStack) (Object) this);
	}
}
