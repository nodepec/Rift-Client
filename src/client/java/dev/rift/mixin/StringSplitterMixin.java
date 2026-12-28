package dev.rift.mixin;

import dev.rift.module.Modules;
import net.minecraft.client.StringSplitter;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NameProtect: text is measured apart from drawing it, and has to come out as wide as what is shown. */
@Mixin(StringSplitter.class)
abstract class StringSplitterMixin {
	@Shadow public abstract float stringWidth(FormattedCharSequence text);

	@ModifyVariable(method = "stringWidth(Ljava/lang/String;)F", at = @At("HEAD"), argsOnly = true)
	private String rift$plain(String text) { return Modules.NAME_PROTECT.hide(text); }

	@ModifyVariable(method = "stringWidth(Lnet/minecraft/util/FormattedCharSequence;)F", at = @At("HEAD"), argsOnly = true)
	private FormattedCharSequence rift$styled(FormattedCharSequence text) { return Modules.NAME_PROTECT.hide(text); }

	@Inject(method = "stringWidth(Lnet/minecraft/network/chat/FormattedText;)F", at = @At("HEAD"), cancellable = true)
	private void rift$component(FormattedText text, CallbackInfoReturnable<Float> cir) {
		if (Modules.NAME_PROTECT.isActive()) cir.setReturnValue(stringWidth(Language.getInstance().getVisualOrder(text)));
	}
}
