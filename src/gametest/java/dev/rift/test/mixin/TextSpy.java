package dev.rift.test.mixin;

import dev.rift.test.Seen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notes where text was drawn. All text ends up here, so the test can click on words as a player would. */
@Mixin(GuiGraphics.class)
abstract class TextSpy {
	@Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"))
	private void rift$note(Font font, FormattedCharSequence line, int x, int y, int color, boolean shadow, CallbackInfo info) {
		GuiGraphics g = (GuiGraphics) (Object) this;
		if (line == null) return;
		StringBuilder text = new StringBuilder();
		line.accept((at, style, c) -> {
			text.appendCodePoint(c);
			return true;
		});
		Vector2f from = g.pose().transformPosition(new Vector2f(x, y)), to = g.pose().transformPosition(new Vector2f(x + font.width(line), y + 8));
		if (g.containsPointInScissor((int) (from.x + to.x) / 2, (int) (from.y + to.y) / 2)) Seen.add(this, text.toString(), from.x, from.y, to.x, to.y);
	}
}
