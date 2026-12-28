package dev.rift.gui;

import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

/** Somewhere to type, using the game's own text box in the menu's scale. */
final class Field {
	private final EditBox box;
	private final IntPredicate accepts;
	/** What to put between pasted lines. */
	String between = " ";
	/** Keys that mean something here other than typing. Says whether it used one. */
	Predicate<KeyEvent> keys = e -> false;

	Field(String text, int most, IntPredicate accepts, Consumer<String> changed) {
		this.accepts = accepts;
		box = new EditBox(Minecraft.getInstance().font, 0, 0, 100, 9, Component.empty());
		box.setBordered(false);
		box.setMaxLength(most);
		box.setValue(text);
		box.setResponder(changed);
	}

	String text() { return box.getValue(); }
	void set(String text) { if (!text.equals(box.getValue())) box.setValue(text); }
	void focus(boolean on) { box.setFocused(on); }
	boolean focused() { return box.isFocused(); }

	void type(int character) { if (accepts.test(character)) box.insertText(Character.toString(character)); }

	void press(KeyEvent e) {
		if (e.isPaste()) {
			box.insertText(Minecraft.getInstance().keyboardHandler.getClipboard().strip().replaceAll("[\\r\\n]+", between).codePoints().filter(accepts)
				.collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString());
		} else {
			box.keyPressed(e);
		}
	}

	void draw(Ui ui, UiScreen screen, int x, int y, int w, String hint) {
		ui.round(x, y, w, Ui.ROW, Ui.CONTROL, ui.t.track());
		if (focused()) ui.outline(x, y, w, Ui.ROW, Ui.CONTROL, Theme.second());
		else if (Theme.highContrast()) ui.outline(x, y, w, Ui.ROW, Ui.CONTROL, ui.t.border());
		box.setX(x + 4);
		box.setY(y + 2);
		box.setWidth(w - 8);
		box.setTextColor(ui.fade(ui.t.text()));
		if (text().isEmpty()) ui.text(ui.fit(hint, w - 8), x + (focused() ? 7 : 4), y + 2, ui.t.muted());
		box.renderWidget(ui.g, -1, -1, 0);
		ui.area(x, y, w, Ui.ROW).press((button, px, py) -> {
			screen.type(this);
			box.onClick(new MouseButtonEvent(px, py, new MouseButtonInfo(button, 0)), false);
		});
	}
}
