package dev.rift.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import dev.rift.module.Setting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Finds modules and settings by name, best match first. */
final class Search implements UiScreen.Layer {
	/** A setting, or the module itself if that is null. */
	private record Result(Module module, Setting setting, int score) {
		String name() { return setting == null ? module.name : setting.name; }
		String from() { return setting == null ? module.category.title : module.name; }
	}

	private static final int WIDE = 150, LIST = 210, MOST_ROWS = 16, EDGE = 2;
	private final ClickGui gui;
	private final int x;
	private final Field field;
	private final Ui.Scroll scroll = new Ui.Scroll();
	private final long born = System.currentTimeMillis();
	private List<Result> results = List.of();
	private int marked;
	private double mouseX, mouseY;

	/** Grows out of the search button at x. */
	Search(ClickGui gui, int x, String first) {
		this.gui = gui;
		this.x = x;
		field = new Field(first, 40, c -> c >= ' ', this::find);
		field.keys = e -> {
			switch (e.key()) {
				case InputConstants.KEY_ESCAPE -> gui.close(this);
				case InputConstants.KEY_DOWN -> mark(marked + 1);
				case InputConstants.KEY_UP -> mark(marked - 1);
				case InputConstants.KEY_TAB -> mark(marked + (e.hasShiftDown() ? -1 : 1));
				case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> { if (!results.isEmpty()) choose(results.get(marked), e.hasShiftDown()); }
				default -> { return false; }
			}
			return true;
		};
		gui.type(field);
		find(first);
	}

	private void mark(int to) {
		if (results.isEmpty()) return;
		marked = Math.floorMod(to, results.size());
		scroll.show(marked * Ui.ROW, (marked + 1) * Ui.ROW, Math.min(results.size(), MOST_ROWS) * Ui.ROW);
	}

	private void choose(Result r, boolean toggle) {
		if (toggle && !r.module.alwaysOn) {
			r.module.toggle();
			UiScreen.say(r.module.name + (r.module.enabled ? " on" : " off"));
			return;
		}
		gui.close(this);
		gui.reveal(r.module, r.setting);
	}

	private void find(String typed) {
		String q = typed.strip().toLowerCase(Locale.ROOT);
		marked = 0;
		scroll.at = scroll.to = 0;
		results = q.isEmpty() ? List.of() : find(q, false);
		if (results.isEmpty() && q.length() > 1) results = find(q, true);
	}

	private static List<Result> find(String q, boolean loose) {
		List<Result> out = new ArrayList<>();
		for (Module m : Modules.ALL) {
			int score = Math.max(score(m.name, q, loose) * 2 + 1, score(m.category.title, q, false));
			if (score <= 1 && !loose && m.description.toLowerCase(Locale.ROOT).contains(q)) score = 2;
			if (score > 1) out.add(new Result(m, null, m.favorite ? score + 1 : score));
			for (Setting s : m.settings()) if (s.toJson() != null && score(s.name, q, loose) > 0) out.add(new Result(m, s, score(s.name, q, loose)));
		}
		out.sort(Comparator.comparingInt((Result r) -> -r.score));
		return out;
	}

	/** Higher for a better match, or 0. Loosely, the letters only have to come in order. */
	private static int score(String name, String q, boolean loose) {
		String n = name.toLowerCase(Locale.ROOT);
		if (n.equals(q)) return 40;
		if (n.startsWith(q)) return 30;
		if (n.replace(" ", "").contains(q.replace(" ", ""))) return 20;
		if (!loose) return 0;
		int at = 0;
		for (char c : q.toCharArray()) {
			at = n.indexOf(c, at) + 1;
			if (at == 0) return 0;
		}
		return 5;
	}

	@Override public void draw(Ui ui) {
		double grown = Ui.grown(born, 120);
		int left = Math.min(x, Theme.unitsWide() - WIDE - 20), w = MenuBar.HIGH + (int) (WIDE * grown);
		ui.raised(left, MenuBar.Y, w, MenuBar.HIGH, Ui.WINDOW);
		ui.area(left, MenuBar.Y, w, MenuBar.HIGH);
		ui.glyph(Ui.LENS, left + 4, MenuBar.Y + 4, ui.t.text());
		if (w > 60) field.draw(ui, gui, left + MenuBar.HIGH, MenuBar.Y + 2, w - MenuBar.HIGH - 2, "Modules and settings");
		if (field.text().isBlank()) return;
		boolean pointed = ui.mx != mouseX || ui.my != mouseY;
		mouseX = ui.mx;
		mouseY = ui.my;
		int rows = Math.clamp(results.size(), 1, MOST_ROWS), room = rows * Ui.ROW, lx = Math.min(left, Theme.unitsWide() - LIST - 2), ly = MenuBar.BOTTOM + 1;
		ui.raised(lx, ly, LIST, room + 2 * EDGE, Ui.WINDOW);
		ui.area(lx, ly, LIST, room + 2 * EDGE).wheel(scroll::by);
		if (results.isEmpty()) {
			ui.text("Nothing found", lx + 5, ly + EDGE + 2, ui.t.muted());
			return;
		}
		int y = ly + EDGE - scroll.update(ui, results.size() * Ui.ROW, room);
		ui.clip(lx, ly + EDGE, LIST, room);
		for (int i = 0; i < results.size(); i++, y += Ui.ROW) {
			if (y + Ui.ROW <= ly || y >= ly + EDGE + room) continue;
			Result r = results.get(i);
			if (pointed && ui.over(lx, y, LIST, Ui.ROW)) marked = i;
			if (i == marked) ui.fill(lx + 1, y, LIST - 2, Ui.ROW, Theme.chosen());
			int fw = ui.font.width(r.from());
			ui.text(ui.fit(r.name(), LIST - fw - 20), lx + 5, y + 2, r.setting == null && r.module.enabled ? Theme.second() : ui.t.text());
			ui.text(r.from(), lx + LIST - 6 - fw, y + 2, ui.t.muted());
			ui.area(lx, y, LIST, Ui.ROW).press((b, px, py) -> choose(r, false)).tip(r.setting == null ? r.module.description : r.setting.description);
		}
		ui.endClip();
		ui.bar(scroll, lx + LIST - 1, ly + EDGE, room, results.size() * Ui.ROW);
	}
}
