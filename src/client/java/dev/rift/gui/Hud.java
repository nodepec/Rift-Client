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
			double scale = h.scale.get() / 100;
			int bw = (int) Math.ceil(h.width() * scale), bh = (int) Math.ceil(h.height() * scale);
			if (bw == 0 || bh == 0) {
				if (!editing) continue;
				bw = mc.font.width(m.name);
				bh = 10;
			}
			int[] p = h.place != null ? h.place : h.home;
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
		float scale = (float) b.module.scale.get() / 100;
		g.pose().pushMatrix();
		g.pose().translate(b.x, b.y);
		g.pose().scale(scale, scale);
		b.module.guarded(() -> b.module.draw(g, 0, 0, b.right));
		g.pose().popMatrix();
	}

	/** Hidden behind F3 itself, but not by single debug options left on, such as hitboxes, which the game also counts as its debug screen. */
	public static boolean showing() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && !mc.options.hideGui && !(mc.screen instanceof ClickGui) && !(mc.screen instanceof HudEditor) && !mc.debugEntries.isOverlayVisible();
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		if (!showing()) return;
		ClickGui.drawLeaving(g);
		Theme.push(g);
		for (Box b : layout(false)) draw(g, b);
		drawNotices(g);
		Theme.pop(g);
	}

	private record Notice(String text, boolean on, long from) {}
	private static final int NOTICE_MS = 1800, SLIDE_MS = 160, MOST_NOTICES = 4;
	private static final List<Notice> notices = new ArrayList<>();

	/** Says that a key switched a module. A second press takes the place of the first. */
	public static void notice(String name, boolean on) {
		if (!Modules.INTERFACE.notices.on()) return;
		notices.removeIf(n -> n.text.equals(name));
		notices.add(new Notice(name, on, System.currentTimeMillis()));
		if (notices.size() > MOST_NOTICES) notices.removeFirst();
	}

	/** What the pop-ups say now. */
	public static List<String> notices() { return notices.stream().map(n -> n.text + (n.on ? " on" : " off")).toList(); }

	private static void drawNotices(GuiGraphics g) {
		var font = Minecraft.getInstance().font;
		long now = System.currentTimeMillis();
		notices.removeIf(n -> now - n.from > NOTICE_MS);
		int y = Theme.unitsHigh() - 24;
		for (Notice n : notices.reversed()) {
			String state = n.on ? "on" : "off";
			int w = font.width(n.text) + font.width(state) + 19, age = (int) (now - n.from);
			double shown = Math.clamp(Math.min(age, NOTICE_MS - age) / (double) SLIDE_MS, 0, 1);
			int x = Theme.unitsWide() - (int) ((w + 4) * (1 - (1 - shown) * (1 - shown)));
			Theme.panel(g, x, y, w, 15, Theme.get().panel());
			g.fill(x, y + 2, x + 2, y + 13, n.on ? Theme.get().hud() : Theme.get().muted());
			g.drawString(font, n.text, x + 7, y + 4, Theme.get().text());
			g.drawString(font, state, x + w - 6 - font.width(state), y + 4, n.on ? Theme.get().hud() : Theme.get().muted());
			y -= 18;
		}
	}
}
