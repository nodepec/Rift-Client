package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
	@Shadow @Final protected AbstractContainerMenu menu;
	@Shadow protected Slot hoveredSlot;

	@Inject(method = "render", at = @At("HEAD"))
	private void rift$pointed(CallbackInfo ci) { Modules.ITEM_HIGHLIGHT.point(hoveredSlot); }

	@Inject(method = "renderSlot", at = @At("HEAD"))
	private void rift$behind(GuiGraphics g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) { Modules.ITEM_HIGHLIGHT.behind(g, slot); }

	@Inject(method = "renderSlot", at = @At("TAIL"))
	private void rift$over(GuiGraphics g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) { Modules.ITEM_HIGHLIGHT.over(g, slot); }

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void rift$sort(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (Modules.SORT.press(menu, hoveredSlot, event.key())) cir.setReturnValue(true);
	}
}
