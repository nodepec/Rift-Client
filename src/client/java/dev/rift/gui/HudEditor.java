package dev.rift.gui;

import dev.rift.Config;
import dev.rift.gui.Hud.Box;
import dev.rift.module.HudModule;
import dev.rift.module.Module;
import dev.rift.module.Modules;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag HUD parts anywhere. Right click puts one back in its corner. */
public final class HudEditor extends Screen {
	private static final int SNAP = 4, EDGE = 3;
	private HudModule dragging;
	private double dragX, dragY;

	public HudEditor() { super(Component.literal("Rift HUD editor")); }

	@Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) { g.fill(0, 0, width, height, 0x60000000); }

	@Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		double mx = mouseX * Theme.toUnits(), my = mouseY * Theme.toUnits();
		Theme.push(g);
		int wide = Theme.unitsWide(), high = Theme.unitsHigh();
		List<Box> boxes = Hud.layout(true);
		Box over = at(boxes, mx, my);
		for (Box b : boxes) {
			boolean hot = b.module() == dragging || dragging == null && b == over;
			g.fill(b.x() - 2, b.y() - 1, b.x() + b.w() + 2, b.y() + b.h(), hot ? 0x60FFFFFF : 0x30FFFFFF);
			if (b.module().width() == 0) g.drawString(font, b.module().name, b.x(), b.y(), Theme.get().muted());
			else Hud.draw(g, b);
		}
		if (dragging != null) {
			g.fill(wide / 2, 0, wide / 2 + 1, high, 0x40FFFFFF);
			g.fill(0, high / 2, wide, high / 2 + 1, 0x40FFFFFF);
		}
		String[] help = boxes.isEmpty() ? new String[] {"No HUD parts are on. Turn some on in the menu first"}
			: new String[] {over == null && dragging == null ? "Drag parts of the HUD to move them" : (dragging != null ? dragging : over.module()).name, "Mouse wheel resizes. Right click puts one back. R resets all"};
		int w = 12 + Math.max(font.width(help[0]), help.length > 1 ? font.width(help[1]) : 0), h = 6 + help.length * 11, x = (wide - w) / 2, y = high * 2 / 3;
		g.nextStratum();
		Theme.panel(g, x, y, w, h, Theme.get().panel());
		Theme.border(g, x, y, w, h);
		for (int i = 0; i < help.length; i++) g.drawString(font, help[i], x + (w - font.width(help[i])) / 2, y + 4 + i * 11, i == 0 ? Theme.get().text() : Theme.get().muted());
		Theme.pop(g);
	}

	private static Box at(List<Box> boxes, double x, double y) {
		Box found = null;
		for (Box b : boxes) if (x >= b.x() - 2 && x < b.x() + b.w() + 2 && y >= b.y() - 1 && y < b.y() + b.h()) found = b;
		return found;
	}

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
		double x = e.x() * Theme.toUnits(), y = e.y() * Theme.toUnits();
		Box b = at(Hud.layout(true), x, y);
		if (b == null) return super.mouseClicked(e, doubled);
		if (e.button() == 0) {
			dragging = b.module();
			dragX = x - b.x();
			dragY = y - b.y();
		} else if (e.button() == 1) {
			b.module().place = null;
			b.module().scale.reset();
			Config.markDirty();
		}
		return true;
	}

	@Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging == null) return super.mouseDragged(e, dx, dy);
		for (Box b : Hud.layout(true)) {
			if (b.module() != dragging) continue;
			int x = snap((int) (e.x() * Theme.toUnits() - dragX), b.w(), Theme.unitsWide()), y = snap((int) (e.y() * Theme.toUnits() - dragY), b.h(), Theme.unitsHigh());
			dragging.place = Hud.placeAt(x, y, b.w(), b.h());
		}
		return true;
	}

	@Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
		Box b = at(Hud.layout(true), x * Theme.toUnits(), y * Theme.toUnits());
		if (b == null || dy == 0) return super.mouseScrolled(x, y, dx, dy);
		var scale = b.module().scale;
		scale.set(scale.get() + Math.signum(dy) * scale.step);
		return true;
	}

	/** To an edge or the middle, if close. */
	private static int snap(int at, int size, int whole) {
		int far = whole - size - EDGE, middle = (whole - size) / 2;
		if (Math.abs(at - middle) <= SNAP) return middle;
		if (at <= EDGE + SNAP) return EDGE;
		return at >= far - SNAP ? far : at;
	}

	@Override public boolean mouseReleased(MouseButtonEvent e) {
		if (dragging != null) Config.markDirty();
		dragging = null;
		return super.mouseReleased(e);
	}

	@Override public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
		if (e.key() != com.mojang.blaze3d.platform.InputConstants.KEY_R) return super.keyPressed(e);
		for (Module m : Modules.ALL) if (m instanceof HudModule h) {
			h.place = null;
			h.scale.reset();
		}
		Config.markDirty();
		return true;
	}

	@Override public void onClose() { minecraft.setScreen(new ClickGui()); }
	@Override public void removed() { Config.flush(); }
	@Override public boolean isPauseScreen() { return false; }
}
