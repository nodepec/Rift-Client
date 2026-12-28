package dev.rift.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.Config;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** A screen of Rift's own: menus and dialogs that open over it, typing, tooltips and messages. */
abstract class UiScreen extends Screen {
	/** Something open over the screen. A click beside it closes it. */
	interface Layer {
		void draw(Ui ui);
		default boolean blurs() { return false; }
		default void closed() {}
	}

	private static final int TIP_MS = 350, SAY_MS = 4000, SAY_WIDE = 190;
	private static String said;
	private static long saidAt;

	final Ui ui = new Ui();
	private final List<Layer> layers = new ArrayList<>();
	private Field typing;
	/** The row waiting for a key press, and what to do with it. */
	private Object binding;
	private IntConsumer bound;
	private Ui.Area held, tipped;
	private long tippedAt;

	UiScreen(String title) { super(Component.literal(title)); }

	/** Everything under the open layers. */
	abstract void base(Ui ui);

	/** Shows a message in the corner for a few seconds. */
	public static void say(String text) {
		said = text;
		saidAt = System.currentTimeMillis();
	}

	final void open(Layer l) {
		layers.add(l);
		tipped = null;
		ui.forget();
	}

	/** Closes a layer and all that opened from it. */
	final void close(Layer l) {
		int i = layers.indexOf(l);
		if (i < 0) return;
		while (layers.size() > i) layers.removeLast().closed();
		type(null);
		stopBinding();
		ui.forget();
	}

	final void closeAll() { if (!layers.isEmpty()) close(layers.getFirst()); }
	final boolean isOpen(Layer l) { return layers.contains(l); }
	final boolean anyOpen() { return !layers.isEmpty(); }

	final void type(Field f) {
		if (typing != null) typing.focus(false);
		typing = f;
		if (f != null) f.focus(true);
	}

	final boolean isTyping() { return typing != null; }

	final void bind(Object row, IntConsumer to) {
		binding = row;
		bound = to;
	}
	final boolean isBinding(Object row) { return binding == row; }
	private void stopBinding() { binding = bound = null; }

	private double units(double at) { return at * Theme.toUnits(); }

	@Override
	public final void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		var mouse = minecraft.mouseHandler;
		var window = minecraft.getWindow();
		Theme.push(g);
		ui.begin(g, units(mouse.getScaledXPos(window)), units(mouse.getScaledYPos(window)));
		base(ui);
		int wide = Theme.unitsWide(), high = Theme.unitsHigh();
		for (Layer l : List.copyOf(layers)) {
			ui.layer();
			if (l.blurs()) ui.blur();
			ui.area(0, 0, wide, high).press((button, x, y) -> close(l));
			l.draw(ui);
			ui.alpha = 1;
		}
		messages(wide, high);
		tip(wide, high);
		Theme.pop(g);
		ui.blurred = false;
	}

	final boolean dialogOpen() { return layers.stream().anyMatch(Layer::blurs); }

	private void messages(int wide, int high) {
		int y = high - 6;
		long age = System.currentTimeMillis() - saidAt;
		if (said != null && age < SAY_MS) y = message(said, Math.min(age, SAY_MS - age), wide, y, ui.t.hud());
		if (Config.problem != null) message(Config.problem, Integer.MAX_VALUE, wide, y, 0xFFFF5555);
	}

	/** Slides in from the right. Gives the space left above it. */
	private int message(String text, long since, int wide, int bottom, int color) {
		var lines = font.getSplitter().splitLines(text, SAY_WIDE, Style.EMPTY).stream().map(l -> l.getString()).toList();
		int w = 14 + lines.stream().mapToInt(font::width).max().orElse(0), h = 6 + lines.size() * 10, y = bottom - h;
		double in = Ui.motion() ? Math.clamp(since / 160.0, 0.0, 1.0) : 1;
		int x = wide - (int) ((w + 6) * (1 - (1 - in) * (1 - in)));
		ui.layer();
		ui.raised(x, y, w, h, Ui.WINDOW);
		ui.fill(x + 3, y + 3, 2, h - 6, color);
		for (int i = 0; i < lines.size(); i++) ui.text(lines.get(i), x + 9, y + 4 + i * 10, ui.t.text());
		return y - 4;
	}

	/** What is under the pointer, once it has rested there. */
	private void tip(int wide, int high) {
		Ui.Area a = held != null ? null : ui.at(ui.mx, ui.my);
		if (a == null || a.tip == null) {
			tipped = null;
			return;
		}
		if (!a.same(tipped)) tippedAt = System.currentTimeMillis();
		tipped = a;
		if (System.currentTimeMillis() - tippedAt < TIP_MS) return;
		List<String> lines = a.tip.get();
		if (lines.isEmpty()) return;
		int w = 8 + lines.stream().mapToInt(font::width).max().orElse(0), h = 5 + lines.size() * 10;
		int x = Math.clamp((int) ui.mx + 4, 2, Math.max(2, wide - w - 2)), y = a.bottom + 3;
		if (y + h > high) y = Math.max(0, a.top - h - 3);
		ui.layer();
		ui.raised(x, y, w, h, Ui.WINDOW);
		for (int i = 0; i < lines.size(); i++) ui.text(lines.get(i), x + 4, y + 3 + i * 10, i == 0 ? ui.t.text() : ui.t.muted());
	}

	@Override
	public final boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
		double x = units(e.x()), y = units(e.y());
		stopBinding();
		type(null);
		tippedAt = Long.MAX_VALUE;
		Ui.Area a = ui.at(x, y);
		if (a == null) return true;
		if (a.press != null) a.press.at(e.button(), x, y);
		if (e.button() == 0 && a.drag != null) a.drag.to(x, y);
		if (e.button() == 0 && (a.drag != null || a.drop != null)) held = a;
		return true;
	}

	@Override
	public final boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (held != null && held.drag != null) held.drag.to(units(e.x()), units(e.y()));
		return true;
	}

	@Override
	public final boolean mouseReleased(MouseButtonEvent e) {
		if (e.button() != 0 || held == null) return true;
		Ui.Area was = held;
		held = null;
		if (was.drop != null) was.drop.run();
		return true;
	}

	/** Lets go without dropping. */
	final void letGo() { held = null; }
	final boolean isHolding() { return held != null; }

	@Override public final boolean mouseScrolled(double x, double y, double dx, double dy) { return dy == 0 || ui.wheel(units(x), units(y), dy); }

	@Override
	public final boolean keyPressed(KeyEvent e) {
		if (binding != null) {
			boolean clear = e.isEscape() || e.key() == InputConstants.KEY_DELETE || e.key() == InputConstants.KEY_BACKSPACE;
			bound.accept(clear ? -1 : e.key());
			stopBinding();
			return true;
		}
		if (typing != null) {
			if (typing.keys.test(e)) return true;
			if (e.isEscape() || e.isConfirmation()) type(null);
			else typing.press(e);
			return true;
		}
		if (e.isEscape() && anyOpen()) {
			close(layers.getLast());
			return true;
		}
		return unusedKey(e) || super.keyPressed(e);
	}

	/** A key that nothing open wants. */
	boolean unusedKey(KeyEvent e) { return false; }
	void unusedCharacter(int character) {}

	@Override
	public final boolean charTyped(CharacterEvent e) {
		if (typing != null) typing.type(e.codepoint());
		else if (binding == null && !anyOpen()) unusedCharacter(e.codepoint());
		return true;
	}

	@Override public void removed() { Config.flush(); }
	@Override public final boolean isPauseScreen() { return false; }
}
