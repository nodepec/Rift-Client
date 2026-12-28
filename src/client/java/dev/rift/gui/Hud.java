package dev.rift.gui;

import dev.rift.module.HudModule;
import dev.rift.module.HudModules;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class Hud {
	private static final int EDGE = 3;
	/** Xaero's Minimap starts in the top left corner, where our text would lie on top of it. */
	private static final boolean MINIMAP = FabricLoader.getInstance().isModLoaded("xaerominimap") || FabricLoader.getInstance().isModLoaded("xaerominimapfair");

	record Box(HudModule module, int x, int y, int w, int h, boolean right) {}

	private Hud() {}

	/** Every line of text the running HUD modules show. */
	public static List<String> lines() {
		List<String> out = new ArrayList<>();
		for (Module m : Modules.ALL) if (m.isActive() && m instanceof HudModules.Text t) out.addAll(t.lines());
		return out;
	}

	/** Where each part goes. For the editor, parts with nothing to show get a space of their own. */
	static List<Box> layout(boolean editing) {
		Minecraft mc = Minecraft.getInstance();
		int wide = Theme.unitsWide(), high = Theme.unitsHigh(), left = EDGE;
		// Vanilla draws effect icons in the right corner, in the game's own scale.
		int right = mc.player == null || mc.player.getActiveEffects().isEmpty() ? EDGE : (int) (54 * Theme.toUnits());
		List<Box> out = new ArrayList<>();
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule h) || !m.isActive()) continue;
			int bw = h.width(), bh = h.height();
			if (bw == 0 || bh == 0) {
				if (!editing) continue;
				bw = mc.font.width(m.name);
				bh = 10;
			}
			int[] p = h.place;
			boolean alignRight = p == null ? h.right : p[0] == 2;
			int x, y;
			if (p != null) {
				x = Math.clamp(from(p[0], p[2], wide, bw), 0, Math.max(0, wide - bw));
				y = Math.clamp(from(p[1], p[3], high, bh), 0, Math.max(0, high - bh));
			} else if (h.right) {
				x = wide - EDGE - bw;
				y = right;
				right += bh;
			} else {
				x = MINIMAP ? wide * 4 / 25 : EDGE;
				y = left;
				left += bh;
			}
			out.add(new Box(h, x, y, bw, bh, alignRight));
		}
		return out;
	}

	private static int from(int anchor, int offset, int whole, int size) {
		return anchor == 0 ? offset : anchor == 1 ? (whole - size) / 2 + offset : whole - size - offset;
	}

	/** Keeps a part near the edge or middle it was put by, whatever the window size. */
	static int[] placeAt(int x, int y, int w, int h) {
		int ax = anchor(x, w, Theme.unitsWide()), ay = anchor(y, h, Theme.unitsHigh());
		return new int[] {ax, ay, offset(ax, x, w, Theme.unitsWide()), offset(ay, y, h, Theme.unitsHigh())};
	}

	private static int anchor(int at, int size, int whole) { return Math.clamp((at + size / 2) * 3L / Math.max(1, whole), 0, 2); }
	private static int offset(int anchor, int at, int size, int whole) {
		return anchor == 0 ? at : anchor == 1 ? at - (whole - size) / 2 : whole - size - at;
	}

	static void draw(GuiGraphics g, Box b) {
		if (Modules.INTERFACE.hudBackground.on()) g.fill(b.x - 2, b.y - 1, b.x + b.w + 2, b.y + b.h, 0x90000000);
		b.module.guarded(() -> b.module.draw(g, b.x, b.y, b.right));
	}

	/** Hidden behind F3 itself, but not by single debug options left on, such as hitboxes, which the game also counts as its debug screen. */
	public static boolean showing() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && !mc.options.hideGui && !(mc.screen instanceof ClickGui) && !(mc.screen instanceof HudEditor) && !mc.debugEntries.isOverlayVisible();
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		if (!showing()) return;
		Theme.push(g);
		for (Box b : layout(false)) draw(g, b);
		Theme.pop(g);
	}
}
