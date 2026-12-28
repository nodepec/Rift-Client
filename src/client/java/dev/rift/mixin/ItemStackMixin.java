package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.gui.ContainerPreview;
import dev.rift.module.Modules;
import java.util.Optional;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@ModifyReturnValue(method = "getTooltipImage", at = @At("RETURN"))
	private Optional<TooltipComponent> rift$contents(Optional<TooltipComponent> image) {
		return image.isPresent() || !Modules.TOOLTIPS.showsContents() ? image : ContainerPreview.of((ItemStack) (Object) this);
	}
}
