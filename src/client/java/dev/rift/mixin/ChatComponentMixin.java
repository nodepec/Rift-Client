package dev.rift.mixin;

import dev.rift.module.Modules;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
	@Unique private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("'['HH:mm'] '");
	@Shadow @Final private List<GuiMessage> allMessages;
	@Shadow private int chatScrollbarPos;
	@Shadow private void refreshTrimmedMessages() { throw new AssertionError(); }
	/** The last message as it arrived, as it was shown, and how many times in a row. */
	@Unique private String rift$text;
	@Unique private Component rift$shown;
	@Unique private int rift$repeats;

	@ModifyVariable(argsOnly = true, at = @At("HEAD"),
		method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V")
	private Component rift$format(Component message) {
		Component out = message;
		if (Modules.CHAT_STACK.isActive()) {
			String text = message.getString();
			// Leave the list alone while you are scrolled up, or it would jump.
			boolean repeat = text.equals(rift$text) && chatScrollbarPos == 0 && !allMessages.isEmpty() && allMessages.getFirst().content() == rift$shown;
			rift$repeats = repeat ? rift$repeats + 1 : 1;
			rift$text = text;
			if (repeat) {
				allMessages.removeFirst();
				refreshTrimmedMessages();
				out = Component.empty().append(message).append(Component.literal(" (x" + rift$repeats + ")").withStyle(ChatFormatting.GRAY));
			}
		}
		if (Modules.CHAT_TIME.isActive())
			out = Component.empty().append(Component.literal(LocalTime.now().format(TIME)).withStyle(ChatFormatting.GRAY)).append(out);
		return rift$shown = out;
	}
}
