package dev.rift.gui;

import dev.rift.module.Modules;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Colours and rounded panels, styled after the look of Lambda's click GUI. */
public final class Theme {
	/** hud is for highlighted text straight on the world. */
	public record Palette(int header, int enabled, int surface, int panel, int border, int text, int muted, int hover, int track, int accent, int hud) {}

	private static final Palette ROSE = new Palette(0xFFDE3565, 0xFFA12A4B, 0xA5453037, 0xC837262D, 0xEB805C68, 0xFFF6ECEF, 0xFFB89CA6, 0x1CF6ECEF, 0xE6261C20, 0xFFD64D71, 0xFFDE3565);
	private static final Map<String, Palette> ALL = Map.of("Rose", ROSE,
		"Ocean", new Palette(0xFF1F78C8, 0xFF1C4F86, 0xA52C3A4A, 0xC8222D3A, 0xEB4E7699, 0xFFEDF4FA, 0xFFA3B6C6, 0x1CEDF4FA, 0xE6161E28, 0xFF2F7FC4, 0xFF5FB4F5),
		"Forest", new Palette(0xFF2E7D4A, 0xFF27603A, 0xA52F4237, 0xC824332B, 0xEB5A8A6B, 0xFFEEF6F0, 0xFFA8BFB0, 0x1CEEF6F0, 0xE6172019, 0xFF35854F, 0xFF6FD391),
		"Amber", new Palette(0xFFB8640F, 0xFF8A4B10, 0xA548392A, 0xC8382C20, 0xEB9A7447, 0xFFFBF3E8, 0xFFC4B19A, 0x1CFBF3E8, 0xE6241B12, 0xFFB26518, 0xFFFFB454),
		"Violet", new Palette(0xFF7B3FC4, 0xFF56308A, 0xA53A3048, 0xC82D2438, 0xEB7D649B, 0xFFF3EEFA, 0xFFB3A6C6, 0x1CF3EEFA, 0xE61F1728, 0xFF8650C8, 0xFFC08BFF),
		"Slate", new Palette(0xFF4A5568, 0xFF3A4454, 0xA52B3038, 0xC8222730, 0xEB6B7686, 0xFFF0F2F5, 0xFFA5ADB8, 0x1CF0F2F5, 0xE6171A20, 0xFF5A6880, 0xFFB4C3DA),
		"High contrast", new Palette(0xFF003C96, 0xFF0057D8, 0xF0000000, 0xFF101010, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFD8D8D8, 0x40FFFFFF, 0xFF303030, 0xFF0057D8, 0xFFFFE14A));
	/** Distance from the edge at which each of the first rows of a rounded corner starts, in screen pixels. */
	private static final int[] CORNER = {3, 1, 1};
	private static final int[][] CORNER_DOTS = {{1, 1}, {2, 1}, {1, 2}};

	private Theme() {}

	private static int madeFrom;
	private static Palette made = ROSE;

	public static Palette get() {
		if (!Modules.INTERFACE.theme.is("Custom")) return ALL.getOrDefault(Modules.INTERFACE.theme.get(), ROSE);
		int c = Modules.INTERFACE.custom.argb();
		if (c != madeFrom) {
			made = from(c);
			madeFrom = c;
		}
		return made;
	}

	/** The same mix of shades as the other themes. Text stays light, so bars and headers are kept dark enough to read it on. */
	private static Palette from(int c) {
		int header = mix(c, 0xFF000000, Math.max(0, (light(c) - 0.45) / Math.max(0.01, light(c)))), hud = mix(c, 0xFFFFFFFF, Math.max(0, 0.55 - light(c)));
		return new Palette(header, mix(header, 0xFF000000, 0.3), 0xA5000000 | rgb(mix(c, 0xFF2B2B2B, 0.82)), 0xC8000000 | rgb(mix(c, 0xFF202020, 0.85)), 0xEB000000 | rgb(mix(c, 0xFF808080, 0.6)),
			0xFFF6F2F4, 0xFFB8B0B4, 0x1CF6F2F4, 0xE6000000 | rgb(mix(c, 0xFF141414, 0.92)), mix(header, 0xFFFFFFFF, 0.05), hud);
	}

	private static int rgb(int c) { return c & 0xFFFFFF; }
	private static double light(int c) { return ((c >> 16 & 255) * 0.3 + (c >> 8 & 255) * 0.59 + (c & 255) * 0.11) / 255; }
	static int mix(int a, int b, double part) {
		int out = 0xFF;
		for (int shift = 16; shift >= 0; shift -= 8) out = out << 8 | (int) Math.round((a >> shift & 255) * (1 - part) + (b >> shift & 255) * part);
		return out;
	}

	/** Colour alone is not enough for everyone, so this theme marks things with words too. */
	static boolean highContrast() { return Modules.INTERFACE.theme.is("High contrast"); }

	/** Screen pixels per interface unit: 2 at 1080p, whole numbers only so the font stays sharp. */
	static int scale() {
		int normal = Math.max(1, Math.round(Minecraft.getInstance().getWindow().getHeight() / 540f));
		return Math.max(1, normal + (Modules.INTERFACE.size.is("Large") ? 1 : Modules.INTERFACE.size.is("Small") ? -1 : 0));
	}

	static float toUnits() { return (float) Minecraft.getInstance().getWindow().getGuiScale() / scale(); }
	static int unitsWide() { return Minecraft.getInstance().getWindow().getWidth() / scale(); }
	static int unitsHigh() { return Minecraft.getInstance().getWindow().getHeight() / scale(); }

	/** Everything drawn until pop() is in interface units, whatever the game's GUI scale. */
	static void push(GuiGraphics g) {
		g.pose().pushMatrix();
		g.pose().scale(1 / toUnits(), 1 / toUnits());
	}

	static void pop(GuiGraphics g) { g.pose().popMatrix(); }

	public static void panel(GuiGraphics g, int x, int y, int w, int h, int color) {
		int s = scale(), n = CORNER.length;
		g.pose().pushMatrix();
		g.pose().scale(1f / s, 1f / s);
		x *= s; y *= s; w *= s; h *= s;
		for (int i = 0; i < n; i++) {
			g.fill(x + CORNER[i], y + i, x + w - CORNER[i], y + i + 1, color);
			g.fill(x + CORNER[i], y + h - i - 1, x + w - CORNER[i], y + h - i, color);
		}
		g.fill(x, y + n, x + w, y + h - n, color);
		g.pose().popMatrix();
	}

	public static void border(GuiGraphics g, int x, int y, int w, int h) {
		int s = scale(), n = CORNER.length, c = get().border();
		g.pose().pushMatrix();
		g.pose().scale(1f / s, 1f / s);
		x *= s; y *= s; w *= s; h *= s;
		g.fill(x + n, y, x + w - n, y + 1, c);
		g.fill(x + n, y + h - 1, x + w - n, y + h, c);
		g.fill(x, y + n, x + 1, y + h - n, c);
		g.fill(x + w - 1, y + n, x + w, y + h - n, c);
		for (int[] d : CORNER_DOTS) {
			dot(g, x + d[0], y + d[1], c);
			dot(g, x + w - 1 - d[0], y + d[1], c);
			dot(g, x + d[0], y + h - 1 - d[1], c);
			dot(g, x + w - 1 - d[0], y + h - 1 - d[1], c);
		}
		g.pose().popMatrix();
	}

	private static void dot(GuiGraphics g, int x, int y, int color) { g.fill(x, y, x + 1, y + 1, color); }
}
