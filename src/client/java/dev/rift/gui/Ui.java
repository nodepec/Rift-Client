package dev.rift.gui;

import dev.rift.module.Modules;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2f;

/** Draws the menu's controls in interface units, and remembers where each one was drawn so that the mouse finds it. */
final class Ui {
	static final int ROW = 12, GAP = 1, PAD = 4;
	/** Corner sizes. */
	static final int BOX = 1, CONTROL = 2, WINDOW = 3, PANEL = 5;

	static final String[] RIGHT = {"#..", "##.", "###", "##.", "#.."}, DOWN = {"#####", ".###.", "..#.."}, DOTS = {"#.#.#"},
		TICK = {".....#", "#...##", "##.##.", ".###..", "..#..."},
		LENS = {"..###...", ".#...#..", ".#...#..", ".#...#..", "..###...", ".....#..", "......#.", ".......#"},
		GEAR = {"...#...", ".#####.", ".##.##.", "##...##", ".##.##.", ".#####.", "...#..."},
		CROSS = {"#...#", ".#.#.", "..#..", ".#.#.", "#...#"},
		RIFT = {"...##", "..##.", ".##..", ".####", "...##", "..##.", ".##..", ".#..."};

	interface Press { void at(int button, double x, double y); }
	interface Move { void to(double x, double y); }
	interface Wheel { void by(double steps); }

	/** Part of the screen that does something. */
	static final class Area {
		final int layer, left, top, right, bottom;
		Press press;
		Move drag;
		Runnable drop;
		Wheel wheel;
		Supplier<List<String>> tip;

		private Area(int layer, int left, int top, int right, int bottom) {
			this.layer = layer;
			this.left = left;
			this.top = top;
			this.right = right;
			this.bottom = bottom;
		}

		boolean has(double x, double y) { return x >= left && x < right && y >= top && y < bottom; }
		boolean same(Area o) { return o != null && layer == o.layer && left == o.left && top == o.top && right == o.right && bottom == o.bottom; }
		Area press(Press p) { press = p; return this; }
		/** Follows the pointer while the left button is down, starting with the press itself. */
		Area drag(Move m) { drag = m; return this; }
		Area drop(Runnable r) { drop = r; return this; }
		Area wheel(Wheel w) { wheel = w; return this; }
		Area tip(Supplier<List<String>> t) { tip = t; return this; }
		Area tip(String... lines) { return tip(() -> List.of(lines)); }
	}

	/** How far a list is scrolled, easing to where it should be. */
	static final class Scroll {
		double at, to;
		private int most;

		void by(double steps) { to = Math.clamp(to - steps * 2.5 * ROW, 0.0, most); }
		void show(int top, int bottom, int room) {
			if (top < to) to = top;
			else if (bottom > to + room) to = bottom - room;
		}
		/** Call once a frame, before drawing. Gives the offset to draw at. */
		int update(Ui ui, int content, int room) {
			most = Math.max(0, content - room);
			to = Math.clamp(to, 0.0, most);
			at = Math.clamp(ui.ease(at, to), 0.0, most);
			return (int) Math.round(at);
		}
	}

	final Font font = Minecraft.getInstance().font;
	GuiGraphics g;
	Theme.Palette t = Theme.get();
	double mx, my;
	/** For fading everything in or out together. */
	double alpha = 1;
	private final List<Area> areas = new ArrayList<>();
	private final ArrayDeque<int[]> clips = new ArrayDeque<>();
	private int layer, hot = -1;
	private long last = System.nanoTime();
	private double step;
	boolean blurred;

	void begin(GuiGraphics g, double mx, double my) {
		this.g = g;
		this.mx = mx;
		this.my = my;
		t = Theme.get();
		// What is on top is only known once all is drawn, so go by the last frame.
		Area top = at(mx, my);
		hot = top == null ? -1 : top.layer;
		areas.clear();
		clips.clear();
		layer = 0;
		alpha = 1;
		long now = System.nanoTime();
		step = Math.min(100, (now - last) / 1e6);
		last = now;
	}

	/** After something moved: clicks do nothing until it is drawn again, rather than hit what was there before. */
	void forget() { areas.clear(); }

	/** What is drawn next lies over everything so far. */
	void layer() {
		layer++;
		// Text is drawn over fills of the same layer, so each needs its own.
		g.nextStratum();
	}

	/** Blurs all that is drawn so far. The game allows one blur a frame, and another mod may have used it. */
	void blur() {
		if (blurred) return;
		blurred = true;
		try {
			g.blurBeforeThisStratum();
		} catch (IllegalStateException used) {
			// Dimmed is enough.
		}
	}

	Area area(int x, int y, int w, int h) {
		int[] c = clips.peek();
		Area a = c == null ? new Area(layer, x, y, x + w, y + h) : new Area(layer, Math.max(x, c[0]), Math.max(y, c[1]), Math.min(x + w, c[2]), Math.min(y + h, c[3]));
		if (a.left < a.right && a.top < a.bottom) areas.add(a);
		return a;
	}

	/** The topmost area at a point, or null. */
	Area at(double x, double y) {
		for (int i = areas.size() - 1; i >= 0; i--) if (areas.get(i).has(x, y)) return areas.get(i);
		return null;
	}

	/** Turns what the wheel is over, looking behind its rows but not behind its panel. */
	boolean wheel(double x, double y, double steps) {
		Area top = at(x, y);
		for (int i = areas.size() - 1; top != null && i >= 0; i--) {
			Area a = areas.get(i);
			if (a.layer != top.layer || a.wheel == null || !a.has(x, y)) continue;
			a.wheel.by(steps);
			return true;
		}
		return false;
	}

	/** Whether the pointer is here with nothing in between. */
	boolean over(int x, int y, int w, int h) {
		int[] c = clips.peek();
		return layer == hot && mx >= x && mx < x + w && my >= y && my < y + h && (c == null || mx >= c[0] && mx < c[2] && my >= c[1] && my < c[3]);
	}

	void clip(int x, int y, int w, int h) {
		int[] c = clips.peek();
		int l = x, u = y, r = x + w, b = y + h;
		if (c != null) {
			l = Math.max(l, c[0]);
			u = Math.max(u, c[1]);
			r = Math.min(r, c[2]);
			b = Math.min(b, c[3]);
		}
		clips.push(new int[] {l, u, Math.max(l, r), Math.max(u, b)});
		// The game cuts at whole units of its own scale, so keep any it would cut in half.
		Vector2f from = g.pose().transformPosition(new Vector2f(x, y)), to = g.pose().transformPosition(new Vector2f(x + w, y + h));
		int left = (int) Math.floor(from.x + 0.01), top = (int) Math.floor(from.y + 0.01);
		g.scissorStack.push(new ScreenRectangle(left, top, Math.max(0, (int) Math.ceil(to.x - 0.01) - left), Math.max(0, (int) Math.ceil(to.y - 0.01) - top)));
	}

	void endClip() {
		clips.pop();
		g.scissorStack.pop();
	}

	static boolean motion() { return Modules.INTERFACE.motion.on(); }

	/** A length on its way to another. */
	double ease(double at, double to) {
		double next = at + (to - at) * (1 - Math.exp(-step / 45));
		return !motion() || Math.abs(to - next) < 0.4 ? to : next;
	}

	/** A part from 0 to 1 on its way to 0 or 1, taking so many milliseconds in all. */
	double toward(double at, boolean on, double ms) {
		if (!motion()) return on ? 1 : 0;
		return Math.clamp(at + (on ? step : -step) / ms, 0.0, 1.0);
	}

	/** Fast at first, then settling, for something that began then. */
	static double grown(long since, double ms) {
		if (!motion()) return 1;
		double left = Math.clamp(1 - (System.currentTimeMillis() - since) / ms, 0.0, 1.0);
		return 1 - left * left * left;
	}

	int fade(int color) { return alpha >= 1 ? color : Theme.fade(color, alpha); }

	void fill(int x, int y, int w, int h, int color) { if (w > 0 && h > 0) g.fill(x, y, x + w, y + h, fade(color)); }
	void round(int x, int y, int w, int h, int radius, int corners, int color) { Theme.round(g, x, y, w, h, radius, corners, fade(color)); }
	void round(int x, int y, int w, int h, int radius, int color) { round(x, y, w, h, radius, Theme.ALL, color); }
	void outline(int x, int y, int w, int h, int radius, int color) { Theme.outline(g, x, y, w, h, radius, fade(color)); }

	/** A panel that opens over the rest. */
	void raised(int x, int y, int w, int h, int radius) {
		Theme.shadow(g, x, y, w, h, alpha);
		round(x, y, w, h, radius, Theme.over());
		outline(x, y, w, h, radius, t.border());
	}

	void text(String s, int x, int y, int color) { if (alpha > 0.05) g.drawString(font, s, x, y, fade(color)); }
	String fit(String s, int w) { return font.width(s) <= w ? s : font.plainSubstrByWidth(s, Math.max(0, w)); }

	/** Text in a row. If it is too long, it slides to its end and back while the pointer is on it. */
	void label(String s, int x, int y, int w, int color, boolean over) {
		int spare = font.width(s) - w;
		if (spare <= 0 || !over || !motion()) {
			text(fit(s, w), x, y + 2, color);
			return;
		}
		int turn = spare * 35 + 900;
		long at = System.currentTimeMillis() % (turn * 2L);
		double along = Math.clamp(((at < turn ? at : turn * 2L - at) - 450) / 35.0, 0.0, spare);
		clip(x, y, w, ROW);
		text(s, x - (int) Math.round(along), y + 2, color);
		endClip();
	}

	/** A small picture made of squares, one unit each. */
	void glyph(String[] rows, int x, int y, int color) {
		for (int r = 0; r < rows.length; r++) for (int c = 0; c < rows[r].length(); c++) {
			if (rows[r].charAt(c) != '#') continue;
			int from = c;
			while (c + 1 < rows[r].length() && rows[r].charAt(c + 1) == '#') c++;
			fill(x + from, y + r, c + 1 - from, 1, color);
		}
	}

	void check(int x, int y, boolean on) {
		round(x, y, 8, 8, BOX, on ? t.accent() : t.track());
		if (!on || Theme.highContrast()) outline(x, y, 8, 8, BOX, t.border());
		if (on) glyph(TICK, x + 1, y + 2, t.text());
	}

	int chipWidth(String s, String[] mark) { return font.width(s) + 7 + (mark == null ? 0 : mark[0].length() + 4); }

	/** A filled button. Words go left if there is a mark, and in the middle if not. */
	Area chip(String s, String[] mark, int x, int y, int w, int color) {
		round(x, y, w, ROW, CONTROL, color);
		if (over(x, y, w, ROW)) round(x, y, w, ROW, CONTROL, t.hover());
		int room = w - 7 - (mark == null ? 0 : mark[0].length() + 4);
		String shown = fit(s, room);
		text(shown, mark == null ? x + (w - font.width(shown) + 1) / 2 : x + 4, y + 2, t.text());
		if (mark != null) glyph(mark, x + w - 4 - mark[0].length(), y + (ROW - mark.length) / 2, t.text());
		return area(x, y, w, ROW);
	}

	Area button(String s, int x, int y, int w) { return chip(s, null, x, y, w, t.accent()); }

	void slider(int x, int y, int w, double part, String name, String value) {
		round(x, y, w, ROW, CONTROL, t.track());
		int full = (int) Math.round(Math.clamp(part, 0.0, 1.0) * w);
		if (full > 0) round(x, y, Math.max(full, 2 * CONTROL), ROW, CONTROL, t.accent());
		if (over(x, y, w, ROW)) round(x, y, w, ROW, CONTROL, t.hover());
		int vw = font.width(value);
		text(fit(name, w - vw - 12), x + 4, y + 2, t.text());
		text(value, x + w - 4 - vw, y + 2, t.text());
	}

	/** Shows how far down a list is, if it does not all fit. */
	void bar(Scroll s, int right, int y, int room, int content) {
		if (content <= room) return;
		int size = Math.max(10, room * room / content);
		round(right - 2, y + (int) Math.round((room - size) * s.at / (content - room)), 2, size, BOX, t.border());
	}

	/** An item drawn smaller than a slot. */
	void item(ItemStack stack, int x, int y, int size) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 16f, size / 16f);
		g.renderItem(stack, 0, 0);
		g.pose().popMatrix();
	}
}
