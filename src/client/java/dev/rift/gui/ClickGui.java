package dev.rift.gui;

import dev.rift.Config;
import dev.rift.RiftClient;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.Setting;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;

/**
 * A window for each category, with a menu bar above them.
 * Left click switches a module, right click opens its settings beside it, middle click stars it. Typing searches.
 */
public final class ClickGui extends UiScreen {
	static final int WIDTH = 96, HEADER = 13;
	private static final int GAP = 2, PAD = Ui.PAD, TOP = MenuBar.BOTTOM + 2, START = 94, SNAP = 3, FROM_EDGE = 4;
	private static final int OPEN_MS = 200, CLOSE_MS = 130, FADE_MS = 140;
	private static final Set<Module.Category> FOLDED = new HashSet<>();
	/** Folding away after it closed, while the game already has the mouse back. */
	private static ClickGui leaving;
	private static long leftAt;

	private final List<Window> windows = new ArrayList<>();
	private final MenuBar bar = new MenuBar(this);
	private final long opened = System.currentTimeMillis();
	/** The settings open beside a window, and those folding away as others open. */
	private Side side, closing;

	public ClickGui() {
		super("Rift");
		for (Module.Category c : Module.Category.values()) windows.add(new Window(c));
		leaving = null;
	}

	private final class Window {
		final Module.Category category;
		final Ui.Scroll scroll = new Ui.Scroll();
		int x, y;
		/** You put it where it is. */
		boolean placed;
		/** How far it is unfolded, from 0 to 1. */
		double unfolded;
		double grabX, grabY;
		Window(Module.Category category) {
			this.category = category;
			unfolded = FOLDED.contains(category) ? 0 : 1;
		}
		boolean hidden() { return Config.hiddenWindows.contains(category.title); }
		List<Module> modules() {
			List<Module> out = new ArrayList<>();
			for (boolean starred : new boolean[] {true, false}) for (Module m : Modules.ALL) if (m.category == category && m.favorite == starred && !m.hidden) out.add(m);
			return out;
		}
		/** The height there is for rows. */
		int room(int rows) { return Math.min(rows * Ui.ROW, Math.max(Ui.ROW, Theme.unitsHigh() - y - HEADER - 3)); }
	}

	/** Settings beside the row of their module. */
	private final class Side {
		final Module module;
		final SettingsView view;
		double shown = 1;
		Side(Module module) {
			this.module = module;
			view = new SettingsView(ClickGui.this, module);
		}
	}

	// Where the windows go.

	@Override
	protected void init() { arrange(); }

	/** Puts windows you have not moved in a row, stepping round any you have. Those that do not fit go under the shortest. */
	void arrange() {
		List<Window> shown = windows.stream().filter(w -> !w.hidden()).sorted((a, b) -> a.category.compareTo(b.category)).toList();
		for (Window w : shown) {
			int[] saved = Config.windows.get(w.category.title);
			w.placed = saved != null;
			if (saved != null) place(w, saved[0], saved[1]);
		}
		int n = shown.size(), wide = Theme.unitsWide(), high = Theme.unitsHigh();
		if (n == 0) return;
		int across = Math.clamp((wide + GAP) / (WIDTH + GAP), 1, n), tallest = shown.stream().mapToInt(w -> HEADER + w.modules().size() * Ui.ROW).max().orElse(0);
		// As far down as Lambda's, but higher if the longest list needs the room.
		int top = Math.clamp(high - tallest - 4, TOP, Math.max(TOP, Math.min(START, high / 5)));
		int left = (wide - across * (WIDTH + GAP) + GAP) / 2, lines = (n + across - 1) / across;
		int[] bottom = new int[across];
		Arrays.fill(bottom, top);
		List<int[]> all = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			int column = i;
			if (i >= across) {
				column = 0;
				for (int c = 1; c < across; c++) if (bottom[c] < bottom[column]) column = c;
			}
			int y = i < across ? top : Math.max(bottom[column], top + i / across * (high - top) / lines);
			all.add(new int[] {left + column * (WIDTH + GAP), y});
			bottom[column] = y + HEADER + shown.get(i).modules().size() * Ui.ROW + GAP;
		}
		List<int[]> free = new ArrayList<>(all);
		free.removeIf(at -> shown.stream().anyMatch(w -> w.placed && Math.abs(w.x - at[0]) < WIDTH && Math.abs(w.y - at[1]) < high / 3));
		for (int i = 0; i < n; i++) {
			Window w = shown.get(i);
			if (w.placed) continue;
			int[] own = all.get(i), at = free.contains(own) || free.isEmpty() ? own : free.getFirst();
			free.remove(at);
			place(w, at[0], at[1]);
		}
	}

	private static void place(Window w, int x, int y) {
		w.x = Math.clamp(x, 0, Math.max(0, Theme.unitsWide() - WIDTH));
		w.y = Math.clamp(y, TOP, Math.max(TOP, Theme.unitsHigh() - HEADER - Ui.ROW));
	}

	/** Moves a window, lining it up with others it comes close to. */
	private void drag(Window w, double toX, double toY) {
		int x = (int) Math.round(toX), y = (int) Math.round(toY), bestX = SNAP + 1, bestY = SNAP + 1, snapX = x, snapY = y;
		for (Window o : windows) {
			if (o == w || o.hidden()) continue;
			for (int at : new int[] {o.x, o.x + WIDTH + GAP, o.x - WIDTH - GAP}) if (Math.abs(at - x) < bestX) {
				bestX = Math.abs(at - x);
				snapX = at;
			}
			int height = HEADER + (int) Math.round(o.room(o.modules().size()) * o.unfolded);
			for (int at : new int[] {o.y, o.y + height + GAP}) if (Math.abs(at - y) < bestY) {
				bestY = Math.abs(at - y);
				snapY = at;
			}
		}
		place(w, snapX, snapY);
	}

	/** Every window back in its place, unfolded. */
	public static void resetWindows() {
		Config.windows.clear();
		FOLDED.clear();
		Config.markDirty();
		rearrange();
	}

	/** After the places of windows changed from elsewhere. */
	public static void rearrange() {
		if (Minecraft.getInstance().screen instanceof ClickGui gui) {
			gui.windows.sort((a, b) -> a.category.compareTo(b.category));
			gui.arrange();
		}
	}

	// Settings beside a module.

	private void openSide(Module m) {
		boolean same = side != null && side.module == m;
		closeSide();
		if (!same) side = new Side(m);
		ui.forget();
	}

	void closeSide() {
		if (side == null) return;
		closing = side;
		side = null;
		ui.forget();
	}

	/** Shows a module, and one of its settings if given, wherever it is. */
	void reveal(Module m, Setting s) {
		SettingsView view;
		Window w = windows.stream().filter(o -> o.category == m.category).findFirst().orElseThrow();
		if (m.hidden || w.hidden()) {
			view = new SettingsView(this, m);
			open(new Dialog.Settings(this, view, m.name));
		} else {
			FOLDED.remove(m.category);
			closeSide();
			side = new Side(m);
			view = side.view;
			int row = w.modules().indexOf(m) * Ui.ROW;
			w.scroll.show(row, row + Ui.ROW, w.room(w.modules().size()));
			front(w);
		}
		if (s != null) view.show(s);
	}

	void settings(Module m, String title) { open(new Dialog.Settings(this, new SettingsView(this, m), title)); }

	private void front(Window w) {
		windows.remove(w);
		windows.add(w);
	}

	// Drawing.

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		var how = Modules.INTERFACE.behind;
		// A dialog blurs what is behind it, windows and all, and there is only one blur a frame.
		if (how.is("Blur") && !dialogOpen()) {
			ui.g = g;
			ui.blur();
		}
		if (!how.is("Clear")) g.fill(0, 0, width, height, Theme.fade(0x80000000, Ui.grown(opened, OPEN_MS)));
	}

	@Override
	void base(Ui ui) {
		watermark(ui);
		draw(ui, Ui.grown(opened, OPEN_MS));
	}

	/** At the bottom, as minimaps and the like tend to be in the corners at the top. */
	private static void watermark(Ui ui) {
		int y = Theme.unitsHigh() - 12;
		ui.glyph(Ui.RIFT, 5, y, ui.t.hud());
		ui.text("Rift " + RiftClient.VERSION + ", " + Modules.ALL.stream().filter(m -> m.isActive() && !m.alwaysOn).count() + " modules on", 14, y, ui.t.muted());
	}

	private void draw(Ui ui, double grown) {
		ui.area(0, 0, Theme.unitsWide(), Theme.unitsHigh()).press((b, x, y) -> closeSide());
		if (side != null && (side.module.hidden || Config.hiddenWindows.contains(side.module.category.title))) closeSide();
		for (Window w : List.copyOf(windows)) if (!w.hidden()) window(ui, w, grown);
		if (closing != null) {
			closing.shown = ui.ease(closing.shown, 0);
			if (closing.shown < 2) closing = null;
			else side(ui, closing);
		}
		if (side != null) side(ui, side);
		bar.draw(ui);
	}

	private void window(Ui ui, Window w, double grown) {
		ui.layer();
		var t = ui.t;
		boolean open = !FOLDED.contains(w.category);
		w.unfolded = ui.toward(w.unfolded, open, 130);
		List<Module> modules = w.modules();
		int content = modules.size() * Ui.ROW, room = w.room(modules.size()), shown = (int) Math.round(room * w.unfolded * grown), h = HEADER + shown;
		boolean rows = shown > 0;
		ui.area(w.x, w.y, WIDTH, h);
		if (rows) ui.round(w.x, w.y + HEADER, WIDTH, shown, Ui.WINDOW, Theme.BOTTOM, t.surface());
		ui.round(w.x, w.y, WIDTH, HEADER, Ui.WINDOW, rows ? Theme.TOP : Theme.ALL, t.header());
		ui.text(w.category.title, w.x + PAD, w.y + 3, t.text());
		ui.area(w.x, w.y, WIDTH, HEADER).press((b, x, y) -> {
			front(w);
			closeSide();
			w.grabX = x - w.x;
			w.grabY = y - w.y;
			if (b == 1 && !FOLDED.remove(w.category)) FOLDED.add(w.category);
		}).drag((x, y) -> drag(w, x - w.grabX, y - w.grabY)).drop(() -> {
			if (w.placed || moved(w)) Config.windows.put(w.category.title, new int[] {w.x, w.y});
			w.placed = Config.windows.containsKey(w.category.title);
			Config.markDirty();
		});
		if (rows) {
			int offset = w.scroll.update(ui, content, room), y = w.y + HEADER - offset;
			ui.area(w.x, w.y + HEADER, WIDTH, shown).wheel(w.scroll::by);
			ui.clip(w.x, w.y + HEADER, WIDTH, shown);
			for (int i = 0; i < modules.size(); i++, y += Ui.ROW) {
				if (y + Ui.ROW <= w.y + HEADER || y >= w.y + h) continue;
				// The last row has the corners of the window.
				row(ui, w, modules.get(i), y, y + Ui.ROW >= w.y + h - 1 ? Theme.BOTTOM : 0);
			}
			ui.endClip();
			ui.bar(w.scroll, w.x + WIDTH - 1, w.y + HEADER, room, content);
		}
		ui.outline(w.x, w.y, WIDTH, h, Ui.WINDOW, t.border());
	}

	/** Whether it is somewhere other than where it would go by itself. */
	private boolean moved(Window w) {
		int x = w.x, y = w.y;
		arrange();
		boolean moved = Math.abs(x - w.x) + Math.abs(y - w.y) > 1;
		w.x = x;
		w.y = y;
		return moved;
	}

	private final java.util.Map<Module, Double> lit = new java.util.HashMap<>();

	private void row(Ui ui, Window w, Module m, int y, int corners) {
		var t = ui.t;
		boolean over = ui.over(w.x, y, WIDTH, Ui.ROW), open = side != null && side.module == m;
		double on = ui.toward(lit.getOrDefault(m, m.enabled ? 1.0 : 0.0), m.enabled, FADE_MS);
		lit.put(m, on);
		if (on > 0) ui.round(w.x, y, WIDTH, Ui.ROW, Ui.WINDOW, corners, Theme.fade(t.enabled(), on));
		if (open) ui.round(w.x, y, WIDTH, Ui.ROW, Ui.WINDOW, corners, 0x90000000);
		else if (over) ui.round(w.x, y, WIDTH, Ui.ROW, Ui.WINDOW, corners, t.hover());
		int right = w.x + WIDTH - PAD;
		if (m.favorite) {
			right -= ui.font.width("★");
			ui.text("★", right, y + 2, 0xFFFFCD60);
			right -= 2;
		}
		if (Theme.highContrast() && m.enabled) {
			right -= ui.font.width("ON");
			ui.text("ON", right, y + 2, t.text());
			right -= 2;
		}
		ui.label(m.name, w.x + PAD, y, right - w.x - PAD, m.enabled || over || open ? t.text() : t.muted(), over);
		Ui.Area area = ui.area(w.x, y, WIDTH, Ui.ROW).press((b, px, py) -> {
			front(w);
			if (b == 2) {
				m.favorite = !m.favorite;
				Config.markDirty();
				ui.forget();
			} else if (b == 1 || m.alwaysOn) {
				openSide(m);
			} else if (b == 0) {
				closeSideOf(m);
				m.toggle();
			}
		});
		// It would lie over the settings.
		if (!open) area.tip(m.description);
	}

	/** Switching another module puts away settings that are in the way. */
	private void closeSideOf(Module m) { if (side != null && side.module != m) closeSide(); }

	private void side(Ui ui, Side s) {
		Window w = windows.stream().filter(o -> o.category == s.module.category).findFirst().orElseThrow();
		List<Module> modules = w.modules();
		int room = w.room(modules.size()), index = Math.max(0, modules.indexOf(s.module));
		int row = w.y + HEADER + Math.clamp(index * Ui.ROW - (int) Math.round(w.scroll.at), 0, Math.max(0, room - Ui.ROW));
		int wide = s.view.width(ui) + 2 * PAD, high = Theme.unitsHigh(), h = Math.min(s.view.height() + 2 * PAD, high - TOP - FROM_EDGE);
		int x = w.x + WIDTH - 1;
		// On the left if there is no room on the right.
		if (x + wide > Theme.unitsWide() - 1) x = w.x - wide + 1 >= 0 ? w.x - wide + 1 : Math.max(0, Theme.unitsWide() - wide - 1);
		int y = Math.max(TOP, Math.min(row, high - h - FROM_EDGE));
		if (s == side) s.shown = Math.max(6, ui.ease(s.shown, h));
		int shown = (int) Math.round(Math.min(s.shown, h));
		ui.layer();
		ui.raised(x, y, wide, shown, Ui.PANEL);
		ui.area(x, y, wide, shown);
		ui.clip(x, y, wide, shown);
		s.view.draw(ui, x + PAD, y + PAD, wide - 2 * PAD, h - 2 * PAD);
		ui.endClip();
	}

	// Closing.

	@Override
	public void removed() {
		super.removed();
		closeAll();
		leaving = Ui.motion() ? this : null;
		leftAt = System.currentTimeMillis();
	}

	/** Folds up and fades over the game, for a moment after it closes. */
	static void drawLeaving(GuiGraphics g) {
		if (leaving == null) return;
		double left = 1 - (System.currentTimeMillis() - leftAt) / (double) CLOSE_MS;
		if (left <= 0 || Minecraft.getInstance().screen != null) {
			leaving = null;
			return;
		}
		Theme.push(g);
		leaving.ui.begin(g, -1, -1);
		leaving.ui.alpha = left;
		leaving.side = leaving.closing = null;
		leaving.draw(leaving.ui, left);
		Theme.pop(g);
	}

	// Keys.

	@Override
	boolean unusedKey(KeyEvent e) {
		if (!RiftClient.open.matches(e)) return false;
		onClose();
		return true;
	}

	/** Typing anywhere starts a search. A letter that opens the menu has closed it by now. */
	@Override
	void unusedCharacter(int character) { if (minecraft.screen == this && Character.isLetterOrDigit(character)) bar.search(character); }
}
