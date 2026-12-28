package dev.rift.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.Config;
import dev.rift.RiftClient;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.NumberSetting;
import dev.rift.module.Setting;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Left click toggles, right click opens settings, middle click stars, headers drag. Typing searches. */
public final class ClickGui extends Screen {
	private static final int WIDTH = 118, HEADER = 13, ROW = 12, GAP = 4, PAD = 4, BAR_Y = 4, BAR_H = 16, TOP = BAR_Y + BAR_H + 2;
	private static final String[] CHANNELS = {"Red", "Green", "Blue"};
	private static final int[] CHANNEL_COLORS = {0xFFC03A3A, 0xFF2F8A3C, 0xFF3A5FC8};

	private static final Set<Module> OPEN = new HashSet<>();
	private static final Set<Setting.Color> OPEN_COLORS = new HashSet<>();
	private static final Set<Setting.Group> OPEN_GROUPS = new HashSet<>();
	private static final Set<Module.Category> FOLDED = new HashSet<>();
	private static String notice;
	private static long noticeUntil;

	private final List<Window> windows = new ArrayList<>();
	private String search = "";
	/** The row waiting for a key press: a Module, or a Setting.Key. */
	private Object binding;
	/** The setting being typed into. */
	private Setting.Text typing;
	private Window dragging;
	private double dragX, dragY;
	private Slider sliding;
	private Window slidingIn;
	private static final int OPEN_MS = 180, FADE_MS = 140;
	private final long opened = System.currentTimeMillis();
	/** How far each switch has faded in, from 0 to 1. */
	private final Map<Module, Float> lit = new HashMap<>();
	private long lastFrame = opened;
	private float fadeStep = 1;

	public ClickGui() { super(Component.literal("Rift")); }

	/** Shows a message in the bar for a few seconds. */
	public static void say(String text) {
		notice = text;
		noticeUntil = System.currentTimeMillis() + 4000;
	}

	private final class Window {
		final Module.Category category;
		int x, y, scroll;
		/** You put it where it is. */
		boolean placed;
		List<Row> rows = List.of();
		Window(Module.Category category) { this.category = category; }
		/** Rows that fit on screen below the header. */
		int visible() { return Math.min(rows.size(), Math.max(1, (Theme.unitsHigh() - y - HEADER - 2) / ROW)); }
		int height() { return HEADER + visible() * ROW; }
		boolean contains(double px, double py) { return px >= x && px < x + WIDTH && py >= y && py < y + height(); }
		void clampScroll() { scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - visible())); }
	}

	private abstract class Row {
		final Module module;
		Row(Module module) { this.module = module; }
		abstract void draw(GuiGraphics g, int left, int right, int y, boolean over);
		void click(int button) {}
		List<String> tip() { return List.of(); }
	}

	private final class ModuleRow extends Row {
		ModuleRow(Module m) { super(m); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			var t = Theme.get();
			float shown = lit.merge(module, module.enabled ? 1f : 0f, (was, want) -> want > was ? Math.min(want, was + fadeStep) : Math.max(want, was - fadeStep));
			if (shown > 0) g.fill(left - PAD + 1, y, right + PAD - 1, y + ROW, (int) ((t.enabled() >>> 24) * shown) << 24 | t.enabled() & 0xFFFFFF);
			if (over) g.fill(left - PAD + 1, y, right + PAD - 1, y + ROW, t.hover());
			String mark = module.alwaysOn ? OPEN.contains(module) ? "-" : "+" : Theme.highContrast() && module.enabled ? "ON" : "";
			if (module.favorite) mark = mark.isEmpty() ? "★" : mark + " ★";
			text(g, module.name, left, right - font.width(mark) - 2, y, module.enabled || over || module.alwaysOn ? t.text() : t.muted());
			g.drawString(font, mark, right - font.width(mark), y + 2, t.muted());
		}
		@Override void click(int button) {
			if (button == 2) {
				module.favorite = !module.favorite;
				Config.markDirty();
			} else if (button == 1 || module.alwaysOn) {
				if (!OPEN.remove(module)) OPEN.add(module);
			} else if (button == 0) {
				module.toggle();
			}
		}
		@Override List<String> tip() { return List.of(module.description); }
	}

	private final class GroupRow extends Row {
		final Setting.Group group;
		GroupRow(Module m, Setting.Group g) { super(m); group = g; }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			g.fill(left, y + ROW - 1, right, y + ROW, Theme.get().border());
			text(g, group.name, left + 2, right - 10, y, over ? Theme.get().text() : Theme.get().muted());
			g.drawString(font, OPEN_GROUPS.contains(group) ? "-" : "+", right - 8, y + 2, Theme.get().text());
		}
		@Override void click(int button) { if (!OPEN_GROUPS.remove(group)) OPEN_GROUPS.add(group); }
		@Override List<String> tip() { return List.of(group.description); }
	}

	private abstract class SettingRow<S extends Setting> extends Row {
		final S setting;
		SettingRow(Module m, S s) { super(m); setting = s; }
		@Override void click(int button) {
			if (button == 1) setting.reset();
			else if (button == 0) change();
		}
		void change() {}
		@Override List<String> tip() { return setting instanceof Setting.Button ? List.of(setting.description) : List.of(setting.description, "Right click resets it"); }
		void label(GuiGraphics g, int left, int right, int y, String value, int color) {
			text(g, setting.name, left + 2, right - font.width(value) - 6, y, Theme.get().text());
			g.drawString(font, value, right - 2 - font.width(value), y + 2, color);
		}
	}

	private abstract class Slider extends SettingRow<Setting> {
		Slider(Module m, Setting s) { super(m, s); }
		abstract double fraction();
		abstract void slide(double fraction);
		void bar(GuiGraphics g, int left, int right, int y, int color) {
			g.fill(left, y + 1, right, y + ROW - 1, Theme.get().track());
			g.fill(left, y + 1, left + (int) Math.round(fraction() * (right - left)), y + ROW - 1, color);
		}
	}

	private final class NumberRow extends Slider {
		final NumberSetting number;
		NumberRow(Module m, NumberSetting s) { super(m, s); number = s; }
		@Override double fraction() { return (number.get() - number.min) / (number.max - number.min); }
		@Override void slide(double f) { number.set(number.min + f * (number.max - number.min)); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			bar(g, left, right, y, Theme.get().accent());
			label(g, left, right, y, number.text(), Theme.get().text());
		}
	}

	private final class ChannelRow extends Slider {
		final Setting.Color color;
		final int channel;
		ChannelRow(Module m, Setting.Color s, int channel) { super(m, s); color = s; this.channel = channel; }
		@Override double fraction() { return color.channel(channel) / 255.0; }
		@Override void slide(double f) { color.setChannel(channel, (int) Math.round(f * 255)); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			bar(g, left + 4, right, y, CHANNEL_COLORS[channel]);
			String v = "" + color.channel(channel);
			g.drawString(font, CHANNELS[channel], left + 6, y + 2, Theme.get().text());
			g.drawString(font, v, right - 2 - font.width(v), y + 2, Theme.get().text());
		}
	}

	private final class ColorRow extends SettingRow<Setting.Color> {
		ColorRow(Module m, Setting.Color s) { super(m, s); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			label(g, left, right - 12, y, OPEN_COLORS.contains(setting) ? setting.toJson().getAsString() : "", Theme.get().muted());
			g.fill(right - 12, y + 2, right - 2, y + ROW - 2, Theme.get().border());
			g.fill(right - 11, y + 3, right - 3, y + ROW - 3, setting.argb());
		}
		@Override void change() { if (!OPEN_COLORS.remove(setting)) OPEN_COLORS.add(setting); }
	}

	private final class ToggleRow extends SettingRow<Setting.Toggle> {
		ToggleRow(Module m, Setting.Toggle s) { super(m, s); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			label(g, left, right - 10, y, "", 0);
			g.fill(right - 10, y + 2, right - 2, y + 10, Theme.get().border());
			g.fill(right - 9, y + 3, right - 3, y + 9, Theme.get().track());
			if (setting.on()) g.fill(right - 8, y + 4, right - 4, y + 8, Theme.get().text());
		}
		@Override void change() { setting.set(!setting.on()); }
	}

	private final class ChoiceRow extends SettingRow<Setting.Choice> {
		ChoiceRow(Module m, Setting.Choice s) { super(m, s); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) { label(g, left, right, y, setting.get(), Theme.get().hud()); }
		@Override void change() { setting.step(1); }
		@Override List<String> tip() { return List.of(setting.description, String.join(", ", setting.options)); }
	}

	private final class TextRow extends SettingRow<Setting.Text> {
		TextRow(Module m, Setting.Text s) { super(m, s); }
		private List<String> unknown() { return setting instanceof Setting.Names n ? n.unknown() : List.of(); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			boolean active = typing == setting;
			int start = left + font.width(setting.name) + 8, room = right - 4 - start;
			if (active) g.fill(start - 2, y + 1, right, y + ROW - 1, Theme.get().track());
			text(g, setting.name, left + 2, start, y, Theme.get().text());
			String s = active ? setting.text() + "_" : setting.text().isBlank() ? "none" : setting.text();
			// The end is what you are typing, so keep that in view.
			s = active ? font.plainSubstrByWidth(s, room, true) : font.plainSubstrByWidth(s, room);
			g.drawString(font, s, active ? start : right - 2 - font.width(s), y + 2, unknown().isEmpty() || active ? Theme.get().hud() : 0xFFFF5555);
		}
		@Override void change() { typing = setting; }
		@Override List<String> tip() {
			List<String> out = new ArrayList<>();
			out.add(setting.description);
			for (int i = 0; i < setting.text().length(); i += 50) out.add(setting.text().substring(i, Math.min(setting.text().length(), i + 50)));
			if (!unknown().isEmpty()) out.add("Not known: " + String.join(", ", unknown()));
			out.add(typing == setting ? "Type, then press Enter" : "Click to type. Right click resets it");
			return out;
		}
	}

	private final class PlaceRow extends SettingRow<Setting.Place> {
		PlaceRow(Module m, Setting.Place s) { super(m, s); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			label(g, left, right, y, setting.here() ? setting.x() + " " + setting.y() + " " + setting.z() : "not set", Theme.get().hud());
		}
		@Override void change() { setting.setHere(); }
	}

	private final class ButtonRow extends SettingRow<Setting.Button> {
		ButtonRow(Module m, Setting.Button s) { super(m, s); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			g.fill(left, y + 1, right, y + ROW - 1, over ? Theme.get().accent() : Theme.get().track());
			String s = font.plainSubstrByWidth(setting.name, right - left - 4);
			g.drawString(font, s, (left + right - font.width(s)) / 2, y + 2, Theme.get().text());
		}
		@Override void change() { setting.press(); }
	}

	/** A module's own key, or a Setting.Key. */
	private final class KeyRow extends Row {
		final Setting.Key setting;
		KeyRow(Module m, Setting.Key s) { super(m); setting = s; }
		private Object target() { return setting == null ? module : setting; }
		private int key() { return setting == null ? module.key : setting.get(); }
		private List<String> clashes() { return Modules.usersOf(key(), target()); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			boolean waiting = binding == target();
			String v = waiting ? "press key" : key() < 0 ? "none" : InputConstants.Type.KEYSYM.getOrCreate(key()).getDisplayName().getString();
			if (!waiting && key() >= 0 && !clashes().isEmpty()) v += " !";
			text(g, setting == null ? "Key" : setting.name, left + 2, right - font.width(v) - 6, y, Theme.get().muted());
			g.drawString(font, v, right - 2 - font.width(v), y + 2, waiting ? Theme.get().hud() : Theme.get().text());
		}
		@Override void click(int button) {
			if (button == 0) binding = target();
			else if (button == 1) assign(target(), -1);
		}
		@Override List<String> tip() {
			List<String> out = new ArrayList<>();
			out.add(setting == null ? "Key that switches this module" : setting.description);
			if (!clashes().isEmpty()) out.add("Also used by " + String.join(", ", clashes()));
			out.add("Click, then press a key. Right click clears it");
			return out;
		}
	}

	private final class ModeRow extends Row {
		ModeRow(Module m) { super(m); }
		@Override void draw(GuiGraphics g, int left, int right, int y, boolean over) {
			String v = module.hold ? "Hold" : "Toggle";
			g.drawString(font, "Key mode", left + 2, y + 2, Theme.get().muted());
			g.drawString(font, v, right - 2 - font.width(v), y + 2, Theme.get().text());
		}
		@Override void click(int button) {
			module.hold = !module.hold;
			Config.markDirty();
		}
		@Override List<String> tip() { return List.of("Toggle: each press switches it", "Hold: on only while the key is down"); }
	}

	/** Cut to fit. */
	private void text(GuiGraphics g, String s, int x, int right, int y, int color) {
		g.drawString(font, font.width(s) <= right - x ? s : font.plainSubstrByWidth(s, right - x), x, y + 2, color);
	}

	@Override
	protected void init() {
		windows.clear();
		for (Module.Category c : Module.Category.values()) windows.add(new Window(c));
		for (Window w : windows) {
			int[] saved = Config.windows.get(w.category.title);
			w.placed = saved != null;
			if (saved != null) place(w, saved[0], saved[1]);
		}
		// Windows you have not moved go in a row, stepping round any you have. Those that do not fit go under the shortest, lower down if there is room.
		int n = windows.size(), across = Math.clamp((Theme.unitsWide() + GAP) / (WIDTH + GAP), 1, n), top = Math.max(TOP, Theme.unitsHigh() / 10);
		List<int[]> free = new ArrayList<>();
		int left = (Theme.unitsWide() - across * (WIDTH + GAP) + GAP) / 2, lines = (n + across - 1) / across;
		int[] bottom = new int[across];
		Arrays.fill(bottom, top);
		for (int i = 0; i < n; i++) {
			int column = i;
			if (i >= across) {
				column = 0;
				for (int c = 1; c < across; c++) if (bottom[c] < bottom[column]) column = c;
			}
			int y = i < across ? top : Math.max(bottom[column], top + i / across * (Theme.unitsHigh() - top) / lines);
			free.add(new int[] {left + column * (WIDTH + GAP), y});
			Module.Category category = windows.get(i).category;
			bottom[column] = y + HEADER + (int) Modules.ALL.stream().filter(m -> m.category == category).count() * ROW + GAP;
		}
		List<int[]> all = List.copyOf(free);
		free.removeIf(at -> windows.stream().anyMatch(w -> w.placed && Math.abs(w.x - at[0]) < WIDTH && Math.abs(w.y - at[1]) < Theme.unitsHigh() / 3));
		for (int i = 0; i < n; i++) {
			Window w = windows.get(i);
			if (w.placed) continue;
			int[] own = all.get(i), at = free.contains(own) || free.isEmpty() ? own : free.getFirst();
			free.remove(at);
			place(w, at[0], at[1]);
		}
		refresh();
	}

	private void place(Window w, int x, int y) {
		w.x = Math.clamp(x, 0, Math.max(0, Theme.unitsWide() - WIDTH));
		w.y = Math.clamp(y, TOP, Math.max(TOP, Theme.unitsHigh() - HEADER - ROW));
	}

	private boolean matches(Module m, String q) {
		if (q.isEmpty() || m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q)) return true;
		for (Setting s : m.settings()) if (s.name.toLowerCase(Locale.ROOT).contains(q)) return true;
		return false;
	}

	/** Once a frame, and again after a click changes something. */
	private void refresh() {
		String q = search.toLowerCase(Locale.ROOT);
		for (Window w : windows) {
			List<Row> rows = new ArrayList<>();
			if (!FOLDED.contains(w.category) || !q.isEmpty()) {
				for (boolean starred : new boolean[] {true, false})
					for (Module m : Modules.ALL) if (m.category == w.category && m.favorite == starred && matches(m, q)) addRows(m, rows);
			}
			w.rows = rows;
			w.clampScroll();
		}
	}

	private void addRows(Module m, List<Row> rows) {
		rows.add(new ModuleRow(m));
		if (!OPEN.contains(m)) return;
		boolean open = true;
		for (Setting s : m.settings()) {
			if (s instanceof Setting.Group g) open = OPEN_GROUPS.contains(g);
			else if (!open) continue;
			rows.add(switch (s) {
				case Setting.Group g -> new GroupRow(m, g);
				case Setting.Text n -> new TextRow(m, n);
				case NumberSetting n -> new NumberRow(m, n);
				case Setting.Toggle t -> new ToggleRow(m, t);
				case Setting.Choice c -> new ChoiceRow(m, c);
				case Setting.Color c -> new ColorRow(m, c);
				case Setting.Key k -> new KeyRow(m, k);
				case Setting.Place p -> new PlaceRow(m, p);
				case Setting.Button b -> new ButtonRow(m, b);
				default -> throw new IllegalStateException(s.name);
			});
			if (s instanceof Setting.Color c && OPEN_COLORS.contains(c)) for (int i = 0; i < 3; i++) rows.add(new ChannelRow(m, c, i));
		}
		if (m.alwaysOn) return;
		rows.add(new KeyRow(m, null));
		rows.add(new ModeRow(m));
		if (m.settings().stream().anyMatch(s -> s.toJson() != null)) rows.add(new ButtonRow(m, new Setting.Button("Reset settings", "Puts this module's settings back. Keeps its key", () -> {
			m.settings().forEach(Setting::reset);
			say(m.name + " is back to its usual settings");
		})));
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		refresh();
		int mx = (int) (mouseX * Theme.toUnits()), my = (int) (mouseY * Theme.toUnits());
		long now = System.currentTimeMillis();
		boolean motion = Modules.INTERFACE.motion.on();
		fadeStep = motion ? (now - lastFrame) / (float) FADE_MS : 1;
		lastFrame = now;
		double left = motion ? Math.clamp(1 - (now - opened) / (double) OPEN_MS, 0, 1) : 0;
		Theme.push(g);
		// Settles from a little above. Clicks go by where windows end up.
		g.pose().translate(0, (float) (-14 * left * left));
		Window top = null;
		for (Window w : windows) if (w.contains(mx, my)) top = w;
		Row hovered = null;
		for (Window w : windows) {
			Row r = drawWindow(g, w, mx, my, w == top);
			if (r != null) hovered = r;
		}
		drawBar(g);
		if (hovered != null && dragging == null && sliding == null && left == 0) drawTip(g, top, hovered.tip(), my);
		Theme.pop(g);
	}

	/** Beside the window, so it never covers the row it is about. */
	private void drawTip(GuiGraphics g, Window beside, List<String> tip, int my) {
		if (tip.isEmpty()) return;
		int tw = 8 + tip.stream().mapToInt(font::width).max().orElse(0), th = 4 + tip.size() * 10;
		int tx = beside.x + WIDTH + 3, ty = Math.clamp(my - 7, 0, Math.max(0, Theme.unitsHigh() - th));
		if (tx + tw > Theme.unitsWide()) tx = Math.max(0, beside.x - tw - 3);
		// Text is drawn over fills of the same layer, so tooltips need their own.
		g.nextStratum();
		Theme.panel(g, tx, ty, tw, th, 0xFF000000 | Theme.get().panel());
		Theme.border(g, tx, ty, tw, th);
		for (int i = 0; i < tip.size(); i++) g.drawString(font, tip.get(i), tx + 4, ty + 3 + i * 10, i == 0 ? Theme.get().text() : Theme.get().muted());
	}

	/** A light dim at first, so the world stays readable behind the windows. */
	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		var how = Modules.INTERFACE.behind;
		if (how.is("Blur")) g.blurBeforeThisStratum();
		if (!how.is("Clear")) g.fill(0, 0, width, height, 0x60000000);
	}

	private Row drawWindow(GuiGraphics g, Window w, int mx, int my, boolean hot) {
		g.nextStratum();
		var t = Theme.get();
		int h = w.height(), shown = w.visible();
		Row hovered = null;
		Theme.panel(g, w.x, w.y, WIDTH, h, t.surface());
		Theme.panel(g, w.x, w.y, WIDTH, HEADER, t.header());
		g.drawString(font, w.category.title, w.x + PAD, w.y + 3, t.text());
		long on = Modules.ALL.stream().filter(m -> m.category == w.category && m.enabled && !m.alwaysOn).count();
		if (on > 0) g.drawString(font, on + " on", w.x + WIDTH - PAD - font.width(on + " on"), w.y + 3, 0xB0000000 | t.text() & 0xFFFFFF);
		for (int i = 0; i < shown; i++) {
			Row r = w.rows.get(i + w.scroll);
			int y = w.y + HEADER + i * ROW;
			boolean over = hot && my >= y && my < y + ROW;
			if (over) hovered = r;
			if (!(r instanceof ModuleRow)) g.fill(w.x + 1, y, w.x + WIDTH - 1, y + ROW, t.panel());
			r.draw(g, w.x + PAD, w.x + WIDTH - PAD, y, over);
		}
		if (shown < w.rows.size()) {
			int track = shown * ROW, bar = Math.max(8, track * shown / w.rows.size()), y = w.y + HEADER + (track - bar) * w.scroll / (w.rows.size() - shown);
			g.fill(w.x + WIDTH - 3, y, w.x + WIDTH - 1, y + bar, t.border());
		}
		Theme.border(g, w.x, w.y, WIDTH, h);
		return hovered;
	}

	private void drawBar(GuiGraphics g) {
		g.nextStratum();
		var t = Theme.get();
		boolean told = notice != null && System.currentTimeMillis() < noticeUntil;
		String status = told ? notice : Config.problem != null ? Config.problem : Modules.ALL.stream().filter(m -> m.isActive() && !m.alwaysOn).count() + " modules on";
		String query = search.isEmpty() ? "Type to search" : search + "_", name = "Rift " + RiftClient.VERSION;
		int a = font.width(name), b = font.width(status), c = Math.max(70, font.width(query));
		int w = a + b + 26, x = Math.max(0, (Theme.unitsWide() - w - c - 16) / 2);
		Theme.panel(g, x, BAR_Y, w, BAR_H, t.panel());
		Theme.border(g, x, BAR_Y, w, BAR_H);
		g.drawString(font, name, x + 6, BAR_Y + 4, t.hud());
		g.drawString(font, status, x + a + 20, BAR_Y + 4, told || Config.problem == null ? t.text() : t.hud());
		x += w + 4;
		Theme.panel(g, x, BAR_Y, c + 12, BAR_H, t.panel());
		Theme.border(g, x, BAR_Y, c + 12, BAR_H);
		g.drawString(font, query, x + 6, BAR_Y + 4, search.isEmpty() ? t.muted() : t.text());
	}

	private Window at(double x, double y) {
		for (int i = windows.size() - 1; i >= 0; i--) if (windows.get(i).contains(x, y)) return windows.get(i);
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
		double x = e.x() * Theme.toUnits(), y = e.y() * Theme.toUnits();
		binding = null;
		typing = null;
		refresh();
		Window w = at(x, y);
		if (w == null) return super.mouseClicked(e, doubled);
		windows.remove(w);
		windows.add(w);
		if (y < w.y + HEADER) {
			if (e.button() == 0) {
				dragging = w;
				dragX = x - w.x;
				dragY = y - w.y;
			} else if (e.button() == 1 && !FOLDED.remove(w.category)) {
				FOLDED.add(w.category);
			}
			return true;
		}
		Row r = w.rows.get(Math.min(w.rows.size() - 1, (int) (y - w.y - HEADER) / ROW + w.scroll));
		if (e.button() == 0 && r instanceof Slider s) {
			sliding = s;
			slidingIn = w;
			slide(x);
		} else {
			r.click(e.button());
			refresh();
		}
		return true;
	}

	private void slide(double x) { sliding.slide(Math.clamp((x - slidingIn.x - PAD) / (WIDTH - 2.0 * PAD), 0, 1)); }

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		double x = e.x() * Theme.toUnits(), y = e.y() * Theme.toUnits();
		if (dragging != null) place(dragging, (int) (x - dragX), (int) (y - dragY));
		else if (sliding != null) slide(x);
		else return super.mouseDragged(e, dx, dy);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (dragging != null) {
			Config.windows.put(dragging.category.title, new int[] {dragging.x, dragging.y});
			Config.markDirty();
		}
		dragging = null;
		sliding = null;
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		Window w = at(x * Theme.toUnits(), y * Theme.toUnits());
		if (w == null) return super.mouseScrolled(x, y, dx, dy);
		w.scroll -= (int) Math.signum(dy) * 2;
		w.clampScroll();
		return true;
	}

	private static void assign(Object target, int key) {
		if (target instanceof Module m) m.key = key;
		else if (target instanceof Setting.Key k) k.set(key);
		Config.markDirty();
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (binding != null) {
			boolean clear = e.key() == InputConstants.KEY_ESCAPE || e.key() == InputConstants.KEY_DELETE || e.key() == InputConstants.KEY_BACKSPACE;
			assign(binding, clear ? -1 : e.key());
			binding = null;
			return true;
		}
		if (typing != null) {
			String s = typing.text();
			if (e.isEscape() || e.isConfirmation()) typing = null;
			else if (e.isPaste()) {
				String joined = typing instanceof Setting.Names ? "," : " ";
				typing.set(s + minecraft.keyboardHandler.getClipboard().replaceAll("[\\r\\n]+", joined).codePoints().filter(typing::accepts)
					.collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append));
			}
			else if (e.key() == InputConstants.KEY_BACKSPACE && !s.isEmpty()) typing.set(s.substring(0, s.length() - 1));
			return true;
		}
		if (e.key() == InputConstants.KEY_BACKSPACE && !search.isEmpty()) {
			search = search.substring(0, search.length() - 1);
			return true;
		}
		if (e.key() == InputConstants.KEY_ESCAPE && !search.isEmpty()) {
			search = "";
			return true;
		}
		// A letter as the menu key would close it while you search.
		if (RiftClient.open.matches(e) && (search.isEmpty() || e.key() >= InputConstants.KEY_ESCAPE)) {
			onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (typing != null) {
			if (typing.accepts(e.codepoint())) typing.set(typing.text() + e.codepointAsString());
			return true;
		}
		boolean space = e.codepoint() == ' ' && !search.isEmpty();
		if (binding == null && (space || Character.isLetterOrDigit(e.codepoint())) && search.length() < 24) search += e.codepointAsString();
		return true;
	}

	@Override public void removed() { Config.flush(); }
	@Override public boolean isPauseScreen() { return false; }
}
