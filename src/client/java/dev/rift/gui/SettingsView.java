package dev.rift.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.Config;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.NumberSetting;
import dev.rift.module.Setting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What can be set about a module, on two pages: its own settings, and its key. */
final class SettingsView {
	private static final int LEAST = 130, MOST = 200, TABS = Ui.ROW + 4, INDENT = 5;
	/** Headings left open, for as long as the game runs. */
	private static final Set<Setting.Group> OPEN = new HashSet<>();

	private interface Paint { void at(Ui ui, int x, int y, int w); }
	private record Row(Setting of, int height, Paint paint) {}

	final Module module;
	private final UiScreen screen;
	private final Map<Setting.Text, Field> fields = new HashMap<>();
	private final Ui.Scroll scroll = new Ui.Scroll();
	/** Whether the page about the module itself is showing. */
	private boolean about;
	private Setting shown;
	private long shownAt;

	SettingsView(UiScreen screen, Module module) {
		this.screen = screen;
		this.module = module;
	}

	/** Brings one setting into view and marks it for a moment. */
	void show(Setting s) {
		about = false;
		Setting.Group in = null;
		for (Setting each : module.settings()) {
			if (each instanceof Setting.Group g) in = g;
			if (each == s && in != null && each != in) OPEN.add(in);
		}
		shown = s;
		shownAt = System.currentTimeMillis();
		int y = 0;
		for (Row r : rows()) {
			if (r.of == s) scroll.to = Math.max(0, y - 40);
			y += r.height + Ui.GAP;
		}
	}

	private static String key(int code) { return code < 0 ? "Unbound" : InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString(); }

	/** Wide enough for every setting, so it does not change as headings open. */
	int width(Ui ui) {
		var f = ui.font;
		int w = LEAST;
		for (Setting s : module.settings()) {
			int name = f.width(s.name) + 8;
			w = Math.max(w, INDENT + switch (s) {
				case NumberSetting n -> name + 12 + f.width("000.00");
				case Setting.Choice c -> name + c.options.stream().mapToInt(o -> ui.chipWidth(o, Ui.DOWN)).max().orElse(0);
				case Setting.Names n -> name + ui.chipWidth("000 selected", Ui.DOTS);
				case Setting.Place p -> name + ui.chipWidth("-0000 000 -0000", null);
				case Setting.Key k -> name + ui.chipWidth("Press a key", null);
				default -> name + 24;
			});
		}
		return Math.min(w, MOST);
	}

	int height() { return TABS + content(rows()); }
	private static int content(List<Row> rows) { return Math.max(0, rows.stream().mapToInt(r -> r.height + Ui.GAP).sum() - Ui.GAP); }

	private List<Row> rows() {
		List<Row> out = new ArrayList<>();
		if (about) {
			row(out, null, (ui, x, y, w) -> check(ui, x, y, w, "Favourite", module.favorite, () -> {
				module.favorite = !module.favorite;
				Config.markDirty();
			}).tip("Puts it first in its window. So does a middle click on its name"));
			if (!module.alwaysOn) {
				row(out, null, (ui, x, y, w) -> key(ui, x, y, w, "Keybind", module, module.key, k -> module.key = k, "Key that switches this module"));
				row(out, null, (ui, x, y, w) -> check(ui, x, y, w, "Only while held", module.hold, () -> {
					module.hold = !module.hold;
					Config.markDirty();
				}).tip("On while the key is down, off when you let go"));
			}
			if (module.settings().stream().anyMatch(s -> s.toJson() != null)) row(out, null, (ui, x, y, w) -> ui.button("Reset", x, y, w).press((b, px, py) -> {
				module.settings().forEach(Setting::reset);
				UiScreen.say(module.name + " is back to its usual settings");
			}).tip("Puts this module's settings back. Keeps its key"));
			return out;
		}
		Setting.Group in = null;
		for (Setting s : module.settings()) {
			if (s instanceof Setting.Group g) {
				in = g;
				row(out, g, (ui, x, y, w) -> group(ui, x, y, w, g));
			} else if (in == null || OPEN.contains(in)) {
				boolean inside = in != null;
				int height = s instanceof Setting.Text && !(s instanceof Setting.Names) ? 2 * Ui.ROW : Ui.ROW;
				Paint p = paint(s);
				out.add(new Row(s, height, !inside ? p : (ui, x, y, w) -> {
					ui.fill(x + 1, y - Ui.GAP, 1, height + Ui.GAP, ui.t.border());
					p.at(ui, x + INDENT, y, w - INDENT);
				}));
			}
		}
		if (out.isEmpty()) row(out, null, (ui, x, y, w) -> ui.text("No settings", x + (w - ui.font.width("No settings")) / 2, y + 2, ui.t.muted()));
		return out;
	}

	private static void row(List<Row> out, Setting of, Paint p) { out.add(new Row(of, Ui.ROW, p)); }

	void draw(Ui ui, int x, int y, int w, int h) {
		tabs(ui, x, y, w);
		List<Row> rows = rows();
		int room = h - TABS, content = content(rows), top = y + TABS, at = top - scroll.update(ui, content, room);
		if (room <= 0) return;
		ui.area(x, top, w, room).wheel(scroll::by);
		ui.clip(x - Ui.PAD, top, w + 2 * Ui.PAD, room);
		int rw = content > room ? w - 4 : w;
		for (Row r : rows) {
			if (at + r.height > top && at < top + room) {
				r.paint.at(ui, x, at, rw);
				long age = System.currentTimeMillis() - shownAt;
				if (r.of != null && r.of == shown && age < 1600) ui.outline(x - 1, at - 1, rw + 2, r.height + 2, Ui.CONTROL, Theme.fade(Theme.second(), 1 - age / 1600.0));
			}
			at += r.height + Ui.GAP;
		}
		ui.endClip();
		ui.bar(scroll, x + w + 1, top, room, content);
	}

	private void tabs(Ui ui, int x, int y, int w) {
		String[] names = {"Settings", "Module"};
		int first = w * (names[0].length() + 2) / (names[0].length() + names[1].length() + 4);
		for (int i = 0; i < 2; i++) {
			int tx = i == 0 ? x : x + first, tw = i == 0 ? first : w - first;
			boolean open = about == (i == 1), page = i == 1;
			if (ui.over(tx, y, tw, Ui.ROW + 1)) ui.fill(tx, y, tw, Ui.ROW, ui.t.hover());
			ui.text(names[i], tx + (tw - ui.font.width(names[i])) / 2, y + 2, open ? ui.t.text() : ui.t.muted());
			ui.fill(tx, y + Ui.ROW, tw, 1, open ? Theme.second() : Theme.fade(ui.t.muted(), 0.3));
			ui.area(tx, y, tw, Ui.ROW + 1).press((b, px, py) -> {
				about = page;
				scroll.at = scroll.to = 0;
				ui.forget();
			});
		}
	}

	private Paint paint(Setting s) {
		return switch (s) {
			case NumberSetting n -> (ui, x, y, w) -> {
				ui.slider(x, y, w, (n.get() - n.min) / (n.max - n.min), n.name, n.text());
				ui.area(x, y, w, Ui.ROW).press((b, px, py) -> { if (b == 1) n.reset(); })
					.drag((px, py) -> n.set(n.min + Math.clamp((px - x) / w, 0.0, 1.0) * (n.max - n.min))).tip(tip(n));
			};
			case Setting.Toggle t -> (ui, x, y, w) -> {
				Ui.Area a = check(ui, x, y, w, t.name, t.on(), () -> t.set(!t.on()));
				Ui.Press change = a.press;
				a.press((b, px, py) -> { if (b == 1) t.reset(); else change.at(b, px, py); }).tip(tip(t));
			};
			case Setting.Choice c -> (ui, x, y, w) -> {
				int cw = named(ui, x, y, w, c.name, ui.chipWidth(c.get(), Ui.DOWN)), cx = x + w - cw;
				ui.chip(c.get(), Ui.DOWN, cx, y, cw, ui.t.accent()).press((b, px, py) -> {
					if (b == 1) c.reset();
					else screen.open(Menu.options(screen, c, cx, y, cw));
				}).tip(tip(c));
			};
			case Setting.Color c -> (ui, x, y, w) -> {
				named(ui, x, y, w, c.name, 24);
				ui.round(x + w - 24, y + 1, 24, Ui.ROW - 2, Ui.CONTROL, c.argb());
				ui.outline(x + w - 24, y + 1, 24, Ui.ROW - 2, Ui.CONTROL, ui.t.border());
				ui.area(x, y, w, Ui.ROW).press((b, px, py) -> {
					if (b == 1) c.reset();
					else screen.open(new ColorPopup(screen, c, x + w, y));
				}).tip(tip(c));
			};
			case Setting.Names n -> (ui, x, y, w) -> {
				String count = n.ids().size() + " selected" + (n.unknown().isEmpty() ? "" : " !");
				int cw = named(ui, x, y, w, n.name, ui.chipWidth(count, Ui.DOTS));
				ui.chip(count, Ui.DOTS, x + w - cw, y, cw, ui.t.accent()).press((b, px, py) -> {
					if (b == 1) n.reset();
					else screen.open(new ListPicker(screen, module.name + ": " + n.name, n));
				}).tip(tip(n));
			};
			case Setting.Text t -> (ui, x, y, w) -> {
				ui.text(ui.fit(t.name, w), x, y + 2, ui.t.text());
				ui.area(x, y, w, Ui.ROW).press((b, px, py) -> { if (b == 1) t.reset(); }).tip(tip(t));
				Field f = fields.computeIfAbsent(t, k -> new Field(t.text(), t.most(), t::accepts, t::set));
				if (!f.focused()) f.set(t.text());
				f.draw(ui, screen, x, y + Ui.ROW, w, "Click to type");
			};
			case Setting.Key k -> (ui, x, y, w) -> key(ui, x, y, w, k.name, k, k.get(), k::set, k.description);
			case Setting.Place p -> (ui, x, y, w) -> {
				String at = p.here() ? p.x() + " " + p.y() + " " + p.z() : "Set here";
				int cw = named(ui, x, y, w, p.name, ui.chipWidth(at, null));
				ui.chip(at, null, x + w - cw, y, cw, ui.t.accent()).press((b, px, py) -> { if (b == 1) p.reset(); else p.setHere(); }).tip(tip(p));
			};
			case Setting.Button b -> (ui, x, y, w) -> ui.button(b.name, x, y, w).press((button, px, py) -> { if (button == 0) b.press(); }).tip(b.description);
			default -> throw new IllegalStateException(s.name);
		};
	}

	private static String[] tip(Setting s) { return new String[] {s.description, "Right click resets it"}; }

	/** Writes a name and gives the width left for the control on its right. */
	private static int named(Ui ui, int x, int y, int w, String name, int control) {
		int most = Math.max(30, w - Math.min(ui.font.width(name), w / 2) - 6), cw = Math.min(control, most);
		ui.label(name, x, y, w - cw - 4, ui.t.text(), ui.over(x, y, w, Ui.ROW));
		return cw;
	}

	private static Ui.Area check(Ui ui, int x, int y, int w, String name, boolean on, Runnable change) {
		boolean over = ui.over(x, y, w, Ui.ROW);
		if (over) ui.round(x - 1, y, w + 1, Ui.ROW, Ui.CONTROL, ui.t.hover());
		ui.check(x + 1, y + 2, on);
		ui.label(name, x + 13, y, w - 13, ui.t.text(), over);
		return ui.area(x, y, w, Ui.ROW).press((b, px, py) -> { if (b == 0) change.run(); });
	}

	private void group(Ui ui, int x, int y, int w, Setting.Group g) {
		boolean open = OPEN.contains(g);
		ui.round(x, y, w, Ui.ROW, Ui.CONTROL, ui.t.hover());
		if (ui.over(x, y, w, Ui.ROW)) ui.round(x, y, w, Ui.ROW, Ui.CONTROL, ui.t.hover());
		if (open) ui.glyph(Ui.DOWN, x + 4, y + 5, ui.t.text());
		else ui.glyph(Ui.RIGHT, x + 5, y + 3, ui.t.text());
		ui.text(ui.fit(g.name, w - 16), x + 13, y + 2, ui.t.text());
		ui.area(x, y, w, Ui.ROW).press((b, px, py) -> {
			if (!OPEN.remove(g)) OPEN.add(g);
			ui.forget();
		}).tip(g.description);
	}

	/** A row to set a key in, for a module or for one of its settings. */
	private void key(Ui ui, int x, int y, int w, String name, Object of, int code, java.util.function.IntConsumer set, String description) {
		boolean waiting = screen.isBinding(of);
		List<String> others = Modules.usersOf(code, of);
		String value = waiting ? "Press a key" : key(code) + (others.isEmpty() ? "" : " !");
		int cw = named(ui, x, y, w, name, ui.chipWidth(value, null));
		ui.chip(value, null, x + w - cw, y, cw, waiting ? ui.t.track() : ui.t.accent()).press((b, px, py) -> {
			java.util.function.IntConsumer save = k -> {
				set.accept(k);
				Config.markDirty();
			};
			if (b == 1) save.accept(-1);
			else if (b == 0) screen.bind(of, save);
		}).tip(() -> {
			List<String> out = new ArrayList<>(List.of(description));
			if (!others.isEmpty()) out.add("Also used by " + String.join(", ", others));
			out.add("Click, then press a key. Right click clears it");
			return out;
		});
	}
}
