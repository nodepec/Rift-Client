package dev.rift.gui;

import dev.rift.module.Setting;
import java.util.Locale;
import net.minecraft.util.Mth;

/** Picks a colour: strength across, brightness up, the hue in the bar below, or the code typed. */
final class ColorPopup implements UiScreen.Layer {
	private static final int WIDE = 120, HIGH = 78, BAR = 9, EDGE = 5;
	private final UiScreen screen;
	private final Setting.Color color;
	private final int right, row;
	private final long born = System.currentTimeMillis();
	private final Field code;
	/** Kept apart from the colour itself, as black and grey have no hue to read back. */
	private float hue, strength, light;
	private int known;

	/** Under a row, lined up with its right side. */
	ColorPopup(UiScreen screen, Setting.Color color, int right, int row) {
		this.screen = screen;
		this.color = color;
		this.right = right;
		this.row = row;
		read();
		code = new Field(text(), 7, c -> c == '#' || Character.digit(c, 16) >= 0, s -> {
			String hex = s.startsWith("#") ? s.substring(1) : s;
			if (hex.matches("[0-9a-fA-F]{6}")) color.set(Integer.parseInt(hex, 16));
		});
	}

	private String text() { return String.format(Locale.ROOT, "#%06X", color.argb() & 0xFFFFFF); }

	private void read() {
		known = color.argb();
		float[] hsb = java.awt.Color.RGBtoHSB(known >> 16 & 255, known >> 8 & 255, known & 255, null);
		if (hsb[1] > 0 && hsb[2] > 0) hue = hsb[0];
		if (hsb[2] > 0) strength = hsb[1];
		light = hsb[2];
	}

	private void write() {
		known = 0xFF000000 | Mth.hsvToRgb(Math.min(hue, 0.9999f), strength, light);
		color.set(known);
	}

	@Override public void draw(Ui ui) {
		if (color.argb() != known) read();
		if (!code.focused()) code.set(text());
		int w = WIDE + 2 * EDGE, h = HIGH + BAR + Ui.ROW + 2 * EDGE + 8, high = Theme.unitsHigh();
		int left = Math.clamp(right - w, 2, Math.max(2, Theme.unitsWide() - w - 2)), top = row + Ui.ROW + 2 + h > high - 2 ? Math.max(2, row - h - 2) : row + Ui.ROW + 2;
		int shown = Math.max(8, (int) (h * Ui.grown(born, 120)));
		ui.raised(left, top, w, shown, Ui.WINDOW);
		ui.area(left, top, w, shown);
		ui.clip(left, top, w, shown);
		int x = left + EDGE, y = top + EDGE;
		// Each column is right at the top, and fades to black.
		for (int i = 0; i < WIDE; i++) ui.g.fillGradient(x + i, y, x + i + 1, y + HIGH, 0xFF000000 | Mth.hsvToRgb(Math.min(hue, 0.9999f), i / (WIDE - 1f), 1), 0xFF000000);
		int px = x + Math.round(strength * (WIDE - 1)), py = y + Math.round((1 - light) * (HIGH - 1));
		ui.outline(px - 3, py - 3, 7, 7, 3, 0xFF000000);
		ui.outline(px - 2, py - 2, 5, 5, 2, 0xFFFFFFFF);
		ui.area(x, y, WIDE, HIGH).drag((mx, my) -> {
			strength = (float) Math.clamp((mx - x) / (WIDE - 1), 0.0, 1.0);
			light = 1 - (float) Math.clamp((my - y) / (HIGH - 1), 0.0, 1.0);
			write();
		});
		int by = y + HIGH + 4;
		for (int i = 0; i < WIDE; i++) ui.fill(x + i, by, 1, BAR, 0xFF000000 | Mth.hsvToRgb(i / (float) WIDE, 1, 1));
		int hx = x + Math.round(hue * (WIDE - 3));
		ui.fill(hx - 1, by - 1, 5, BAR + 2, 0xFF000000);
		ui.fill(hx, by, 3, BAR, 0xFFFFFFFF);
		ui.area(x, by, WIDE, BAR).drag((mx, my) -> {
			hue = (float) Math.clamp((mx - x) / (WIDE - 1), 0.0, 1.0);
			write();
		});
		int cy = by + BAR + 4, bw = ui.chipWidth("Reset", null);
		code.draw(ui, screen, x, cy, WIDE - bw - 3, "#RRGGBB");
		ui.button("Reset", x + WIDE - bw, cy, bw).press((b, mx, my) -> color.reset());
		ui.endClip();
	}
}
