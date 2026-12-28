package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.rift.module.Modules;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
	@Shadow @Final private List<GuiMessage> allMessages;
	@Shadow private int chatScrollbarPos;
	@Shadow @Final private List<GuiMessage.Line> trimmedMessages;

	/** BetterChat. */
	@Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), cancellable = true)
	private void rift$hide(Component message, MessageSignature signature, GuiMessageTag tag, CallbackInfo ci) {
		if (Modules.BETTER_CHAT.hides(message)) ci.cancel();
	}

	@ModifyExpressionValue(method = {"addMessageToQueue", "addMessageToDisplayQueue"}, at = @At(value = "CONSTANT", args = "intValue=100"))
	private int rift$longer(int vanilla) { return Modules.BETTER_CHAT.lines(vanilla); }

	/** The last message as it arrived, as it was shown, and how many times in a row. */
	@Unique private String rift$text;
	@Unique private Component rift$shown;
	@Unique private int rift$repeats;

	@ModifyVariable(argsOnly = true, at = @At("HEAD"),
		method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V")
	private Component rift$format(Component message) {
		Component out = Modules.BETTER_CHAT.highlight(message);
		if (Modules.CHAT_STACK.isActive()) {
			String text = message.getString();
			// Leave the list alone while you are scrolled up, or it would jump.
			boolean repeat = text.equals(rift$text) && chatScrollbarPos == 0 && !allMessages.isEmpty() && allMessages.getFirst().content() == rift$shown;
			rift$repeats = repeat ? rift$repeats + 1 : 1;
			rift$text = text;
			if (repeat) {
				allMessages.removeFirst();
				// Its lines come first, and the first of them is marked as its end.
				if (!trimmedMessages.isEmpty()) trimmedMessages.removeFirst();
				while (!trimmedMessages.isEmpty() && !trimmedMessages.getFirst().endOfEntry()) trimmedMessages.removeFirst();
				out = Component.empty().append(out).append(Component.literal(" (x" + rift$repeats + ")").withStyle(ChatFormatting.GRAY));
			}
		}
		if (Modules.CHAT_TIME.isActive()) out = Modules.CHAT_TIME.stamp(out);
		return rift$shown = out;
	}
}
