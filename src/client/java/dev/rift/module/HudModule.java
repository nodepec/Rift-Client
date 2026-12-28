package dev.rift.module;

import net.minecraft.client.gui.GuiGraphics;

/** A module that draws on the HUD. The HUD editor can move it. */
public abstract class HudModule extends Module {
	/** Anchor column and row (0 start, 1 middle, 2 end) and the offset from there. Null: stacked in its corner. */
	public int[] place;
	/** Which top corner it stacks in. */
	public boolean right;

	protected HudModule(String name, Category category, String description) { super(name, category, description); }

	/** Zero when there is nothing to show. */
	public abstract int width();
	public abstract int height();
	public abstract void draw(GuiGraphics g, int x, int y, boolean alignRight);
}
