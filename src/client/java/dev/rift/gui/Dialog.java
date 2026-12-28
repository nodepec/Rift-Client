package dev.rift.gui;

import java.util.List;

/** A box in the middle of the screen, with all behind it blurred. */
abstract class Dialog implements UiScreen.Layer {
	static final int EDGE = 7, TITLE = 14;
	final UiScreen screen;
	final String title;
	private final long born = System.currentTimeMillis();

	Dialog(UiScreen screen, String title) {
		this.screen = screen;
		this.title = title;
	}

	/** The size inside the edges and under the title. */
	abstract int width(Ui ui);
	abstract int height(Ui ui);
	abstract void body(Ui ui, int x, int y, int w, int h);

	@Override public boolean blurs() { return true; }

	@Override public final void draw(Ui ui) {
		int wide = Theme.unitsWide(), high = Theme.unitsHigh();
		double grown = Ui.grown(born, 140);
		ui.fill(0, 0, wide, high, Theme.fade(0x70000000, grown));
		int w = Math.min(width(ui), wide - 2 * EDGE - 8), h = Math.min(height(ui), high - TITLE - 2 * EDGE - 8), x = (wide - w) / 2, y = (high - h - TITLE) / 2 + TITLE;
		ui.alpha = grown;
		ui.raised(x - EDGE, y - EDGE - TITLE, w + 2 * EDGE, h + 2 * EDGE + TITLE, Ui.PANEL);
		ui.area(x - EDGE, y - EDGE - TITLE, w + 2 * EDGE, h + 2 * EDGE + TITLE);
		ui.text(ui.fit(title, w), x, y - TITLE, ui.t.text());
		body(ui, x, y, w, h);
	}

	/** The settings of one module. */
	static final class Settings extends Dialog {
		private final SettingsView view;
		Settings(UiScreen screen, SettingsView view, String title) {
			super(screen, title);
			this.view = view;
		}
		@Override int width(Ui ui) { return Math.max(220, view.width(ui)); }
		@Override int height(Ui ui) { return Math.min(view.height(), Theme.unitsHigh() * 7 / 10) + Ui.ROW + 5; }
		@Override void body(Ui ui, int x, int y, int w, int h) {
			view.draw(ui, x, y, w, h - Ui.ROW - 5);
			int bw = ui.chipWidth("Done", null) + 14;
			ui.button("Done", x + w - bw, y + h - Ui.ROW, bw).press((button, px, py) -> screen.close(this));
		}
	}

	/** Two columns of words. */
	static final class Facts extends Dialog {
		private final List<String[]> rows;
		private final String action;
		private final Runnable act;
		Facts(UiScreen screen, String title, List<String[]> rows, String action, Runnable act) {
			super(screen, title);
			this.rows = rows;
			this.action = action;
			this.act = act;
		}
		private int first(Ui ui) { return rows.stream().filter(r -> r.length > 1).mapToInt(r -> ui.font.width(r[0])).max().orElse(0) + 12; }
		@Override int width(Ui ui) { return rows.stream().mapToInt(r -> r.length > 1 ? first(ui) + ui.font.width(r[1]) : ui.font.width(r[0])).max().orElse(0); }
		@Override int height(Ui ui) { return rows.size() * 11 + Ui.ROW + 5; }
		@Override void body(Ui ui, int x, int y, int w, int h) {
			int column = first(ui), at = y;
			for (String[] r : rows) {
				ui.text(r[0], x, at, r.length > 1 ? ui.t.text() : ui.t.muted());
				if (r.length > 1) ui.text(r[1], x + column, at, ui.t.muted());
				at += 11;
			}
			int cw = ui.chipWidth("Close", null) + 14, aw = ui.chipWidth(action, null) + 8, by = y + h - Ui.ROW;
			ui.button("Close", x + w - cw, by, cw).press((button, px, py) -> screen.close(this));
			ui.button(action, x, by, aw).press((button, px, py) -> act.run());
		}
	}
}
