package dev.rift.gui;

import dev.rift.module.Setting;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.chat.Style;

/** A list that drops down, with more lists that open beside it. */
final class Menu implements UiScreen.Layer {
	static final class Item {
		private final String label;
		private String hint = "";
		private Runnable act;
		private Supplier<List<Item>> more;
		private BooleanSupplier ticked, lit;
		private boolean stays, picked;
		private List<String> note;

		private Item(String label) { this.label = label; }

		static Item of(String label, Runnable act) {
			Item i = new Item(label);
			i.act = act;
			return i;
		}
		/** A switch, which leaves the menu open. */
		static Item tick(String label, BooleanSupplier on, Runnable act) {
			Item i = of(label, act);
			i.ticked = on;
			i.stays = true;
			return i;
		}
		static Item more(String label, Supplier<List<Item>> items) {
			Item i = new Item(label);
			i.more = items;
			return i;
		}
		static Item line() { return new Item(""); }
		/** Text that does nothing. */
		static Item note(String text) {
			Item i = new Item("");
			i.note = net.minecraft.client.Minecraft.getInstance().font.getSplitter().splitLines(text, 150, Style.EMPTY).stream().map(l -> l.getString()).toList();
			return i;
		}
		Item hint(String s) { hint = s; return this; }
		/** In the colour of something switched on. */
		Item lit(BooleanSupplier on) { lit = on; return this; }

		private boolean isLine() { return act == null && more == null && note == null; }
		private int height() { return isLine() ? 5 : note != null ? note.size() * 10 + 2 : Ui.ROW; }
	}

	private static final class Level {
		final List<Item> items;
		final Ui.Scroll scroll = new Ui.Scroll();
		final long born = System.currentTimeMillis();
		int x, y, w, open = -1;
		/** When the pointer went to another row than the open one. */
		long strayed;
		Level(List<Item> items) { this.items = items; }
	}

	private static final int EDGE = 2, STRAY_MS = 220, GROW_MS = 110;
	private final UiScreen screen;
	private final List<Level> levels = new ArrayList<>();
	/** Drawn first, in the same layer, so it can still be used. */
	private Consumer<Ui> beneath = ui -> {};
	private final int above, least;
	/** Lines up its right side with this, or -1. */
	private final int right;

	/** Opens at y, or upwards from above if there is no room. */
	Menu(UiScreen screen, List<Item> items, int x, int y, int above, int least, int right) {
		this.screen = screen;
		this.above = above;
		this.least = least;
		this.right = right;
		Level l = new Level(items);
		l.x = x;
		l.y = y;
		levels.add(l);
	}

	static Menu at(UiScreen screen, List<Item> items, double x, double y) { return new Menu(screen, items, (int) x, (int) y, (int) y, 0, -1); }

	/** The options of a setting, under its button. */
	static Menu options(UiScreen screen, Setting.Choice c, int x, int y, int w) {
		List<Item> items = new ArrayList<>();
		for (String option : c.options) {
			Item i = Item.of(option, () -> c.set(option)).lit(() -> c.is(option));
			i.picked = true;
			items.add(i);
		}
		return new Menu(screen, items, x, y + Ui.ROW + 1, y - 1, w, x + w);
	}

	Menu over(Consumer<Ui> what) { beneath = what; return this; }

	@Override public void draw(Ui ui) {
		beneath.accept(ui);
		for (int i = 0; i < levels.size(); i++) {
			if (i > 0) ui.layer();
			draw(ui, levels.get(i), i);
		}
	}

	private void draw(Ui ui, Level l, int depth) {
		int wide = Theme.unitsWide(), high = Theme.unitsHigh(), content = 0;
		if (l.w == 0) {
			boolean ticks = l.items.stream().anyMatch(i -> i.ticked != null);
			for (Item i : l.items) {
				int note = i.note == null ? 0 : i.note.stream().mapToInt(ui.font::width).max().orElse(0);
				l.w = Math.max(l.w, Math.max(note, ui.font.width(i.label) + (ticks ? 11 : 0) + (i.hint.isEmpty() ? 0 : ui.font.width(i.hint) + 14) + (i.more != null ? 14 : 0)) + 10);
			}
			l.w = Math.max(l.w, depth == 0 ? least : 0);
			if (depth == 0 && right >= 0) l.x = right - l.w;
		}
		for (Item i : l.items) content += i.height();
		int h = Math.min(content + 2 * EDGE, high - 4);
		if (depth == 0) {
			if (l.y + h > high - 2 && above - h >= 2) l.y = above - h;
		} else if (l.x + l.w > wide) {
			Level from = levels.get(depth - 1);
			l.x = Math.max(0, from.x - l.w + 1);
		}
		l.x = Math.clamp(l.x, 0, Math.max(0, wide - l.w));
		l.y = Math.clamp(l.y, 2, Math.max(2, high - h - 2));
		int shown = Math.max(6, (int) (h * Ui.grown(l.born, GROW_MS)));
		ui.raised(l.x, l.y, l.w, shown, Ui.WINDOW);
		ui.area(l.x, l.y, l.w, shown).wheel(l.scroll::by);
		int y = l.y + EDGE - l.scroll.update(ui, content, h - 2 * EDGE), hovered = -1;
		ui.clip(l.x, l.y + EDGE, l.w, shown - 2 * EDGE);
		for (int n = 0; n < l.items.size(); n++) {
			Item i = l.items.get(n);
			int ih = i.height();
			boolean over = !i.isLine() && i.note == null && ui.over(l.x, y, l.w, ih);
			if (over) hovered = n;
			if (y + ih > l.y && y < l.y + h) row(ui, l, i, y, over || l.open == n);
			if (i.act != null || i.more != null) {
				int at = n, top = y;
				ui.area(l.x, y, l.w, ih).press((button, px, py) -> {
					if (i.more != null) {
						openAt(depth, at, top);
						return;
					}
					if (!i.stays) screen.close(this);
					i.act.run();
				});
			}
			y += ih;
		}
		ui.endClip();
		ui.bar(l.scroll, l.x + l.w - 1, l.y + EDGE, h - 2 * EDGE, content);
		follow(l, depth, hovered);
	}

	private static void row(Ui ui, Level l, Item i, int y, boolean over) {
		if (i.isLine()) {
			ui.fill(l.x + 4, y + 2, l.w - 8, 1, ui.t.border());
			return;
		}
		if (i.note != null) {
			for (int n = 0; n < i.note.size(); n++) ui.text(i.note.get(n), l.x + 5, y + 1 + n * 10, ui.t.muted());
			return;
		}
		boolean lit = i.lit != null && i.lit.getAsBoolean();
		if (over || i.picked && lit) ui.fill(l.x + 1, y, l.w - 2, Ui.ROW, Theme.chosen());
		int x = l.x + 5;
		if (i.ticked != null) {
			ui.check(x, y + 2, i.ticked.getAsBoolean());
			x += 11;
		}
		ui.text(i.label, x, y + 2, lit ? Theme.second() : ui.t.text());
		if (!i.hint.isEmpty()) ui.text(i.hint, l.x + l.w - 5 - ui.font.width(i.hint), y + 2, ui.t.muted());
		if (i.more != null) ui.glyph(Ui.RIGHT, l.x + l.w - 8, y + 3, ui.t.muted());
	}

	private void openAt(int depth, int item, int y) {
		Level l = levels.get(depth);
		if (l.open == item) return;
		while (levels.size() > depth + 1) levels.removeLast();
		l.open = item;
		l.strayed = 0;
		Level next = new Level(l.items.get(item).more.get());
		next.x = l.x + l.w - 1;
		next.y = y - EDGE;
		levels.add(next);
	}

	/** Opens the list of the row the pointer is on. An open one stays a moment, so the pointer can cut the corner on its way there. */
	private void follow(Level l, int depth, int hovered) {
		if (hovered < 0 || hovered == l.open) {
			l.strayed = 0;
			return;
		}
		long now = System.currentTimeMillis();
		if (l.open >= 0) {
			if (l.strayed == 0) l.strayed = now;
			if (now - l.strayed < STRAY_MS) return;
		}
		if (l.items.get(hovered).more != null) {
			int y = l.y + EDGE - (int) Math.round(l.scroll.at);
			for (int n = 0; n < hovered; n++) y += l.items.get(n).height();
			openAt(depth, hovered, y);
		} else if (l.open >= 0) {
			while (levels.size() > depth + 1) levels.removeLast();
			l.open = -1;
			l.strayed = 0;
		}
	}
}
